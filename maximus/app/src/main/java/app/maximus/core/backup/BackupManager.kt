package app.maximus.core.backup

import android.content.Context
import android.net.Uri
import androidx.sqlite.db.SupportSQLiteDatabase
import app.maximus.data.db.MaximusDatabase
import app.maximus.vault.data.VaultSession
import dagger.Lazy
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import net.zetetic.database.sqlcipher.SQLiteNotADatabaseException

sealed interface BackupResult {
    data class Exported(val bytes: Long, val includesVaultKey: Boolean, val omittedVault: Boolean) : BackupResult
    data class Restored(val vaultNeedsRelink: Boolean, val vaultPreserved: Boolean) : BackupResult
    data object WrongPassphrase : BackupResult
    data class IncompatibleVersion(val found: Int, val expected: Int) : BackupResult
    data class Failed(val reason: String) : BackupResult
}

/**
 * Encrypted full backup = a SQLCipher database written by sqlcipher_export(), keyed with a user passphrase
 * (SQLCipher 4 defaults: PBKDF2-HMAC-SHA512, 256 000 iterations, AES-256-CBC per page + HMAC-SHA512).
 * The file never exists unencrypted, not even temporarily. Written/read only through the Storage Access
 * Framework, so no storage permission and no network is involved.
 *
 * The device-bound wrapped vault key is excluded. If the vault was unlocked at export time, the raw VDK is
 * stored inside the encrypted backup (app_meta["backup.vault.vdk"]) so the vault survives a device change;
 * the backup passphrase then protects the vault as well.
 */
@Singleton
class BackupManager @Inject constructor(
    @ApplicationContext private val context: Context,
    private val database: Lazy<MaximusDatabase>,
    private val vault: VaultSession
) {
    private val transfer = Mutex()

    private fun tmpFile() = File(context.noBackupFilesDir, "backup.tmp.db")

    private fun cleanTmp() {
        val t = tmpFile()
        listOf(t, File(t.path + "-journal"), File(t.path + "-wal"), File(t.path + "-shm")).forEach { it.delete() }
    }

    suspend fun export(uri: Uri, passphrase: CharArray): BackupResult =
        withContext(Dispatchers.IO) { transfer.withLock { exportFile(uri, passphrase) } }

    private fun exportFile(uri: Uri, passphrase: CharArray): BackupResult {
        cleanTmp()
        val tmp = tmpFile()
        val grant = vault.takeExportGrant()
        var omittedVault = false
        return try {
            if (passphrase.isEmpty()) return BackupResult.Failed("passphrase")
            val db = database.get().openHelper.writableDatabase
            db.execSQL("ATTACH DATABASE ? AS bk KEY ?", arrayOf<Any?>(tmp.absolutePath, String(passphrase)))
            try {
                db.query("SELECT sqlcipher_export('bk')").use { it.moveToFirst() }
                db.execSQL("PRAGMA bk.user_version = ${MaximusDatabase.VERSION}")
                db.execSQL("DELETE FROM bk.app_meta WHERE `key` = ?", arrayOf<Any?>(VaultSession.META_WRAPPED))
                if (grant != null) {
                    db.execSQL("INSERT OR REPLACE INTO bk.app_meta(`key`, `value`) VALUES(?, ?)", arrayOf<Any?>(KEY_VDK, hex(grant)))
                } else {
                    omittedVault = db.hasVaultEntries("bk")
                    db.execSQL("DELETE FROM bk.vault_entry")
                }
            } finally {
                db.execSQL("DETACH DATABASE bk")
            }
            val out = context.contentResolver.openOutputStream(uri, "wt") ?: return BackupResult.Failed("output")
            out.use { o -> tmp.inputStream().use { it.copyTo(o) } }
            BackupResult.Exported(tmp.length(), grant != null, omittedVault)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            BackupResult.Failed(e.javaClass.simpleName)
        } finally {
            grant?.fill(0)
            cleanTmp()
        }
    }

    suspend fun restore(uri: Uri, passphrase: CharArray): BackupResult =
        withContext(Dispatchers.IO) { transfer.withLock { restoreFile(uri, passphrase) } }

    private suspend fun restoreFile(uri: Uri, passphrase: CharArray): BackupResult {
        cleanTmp()
        val tmp = tmpFile()
        var restoredKey: ByteArray? = null
        return try {
            if (passphrase.isEmpty()) return BackupResult.WrongPassphrase
            val room = database.get()
            val db = room.openHelper.writableDatabase
            val input = context.contentResolver.openInputStream(uri) ?: return BackupResult.Failed("input")
            input.use { i -> tmp.outputStream().use { i.copyTo(it) } }
            try {
                db.execSQL("ATTACH DATABASE ? AS bk KEY ?", arrayOf<Any?>(tmp.absolutePath, String(passphrase)))
            } catch (_: SQLiteNotADatabaseException) {
                return BackupResult.WrongPassphrase
            }
            var vaultPreserved = false
            try {
                val readable = runCatching { db.query("SELECT count(*) FROM bk.sqlite_master").use { it.moveToFirst() } }.isSuccess
                if (!readable) return BackupResult.WrongPassphrase
                val version = db.query("PRAGMA bk.user_version").use { if (it.moveToFirst()) it.getInt(0) else 0 }
                if (version != MaximusDatabase.VERSION) return BackupResult.IncompatibleVersion(version, MaximusDatabase.VERSION)
                val keyHex = db.query("SELECT `value` FROM bk.app_meta WHERE `key` = ?", arrayOf<Any?>(KEY_VDK)).use {
                    if (it.moveToFirst()) it.getString(0) else null
                }
                if (keyHex != null) {
                    if (keyHex.length != 64 || keyHex.any { it.digitToIntOrNull(16) == null }) {
                        return BackupResult.Failed("vault key")
                    }
                    restoredKey = unhex(keyHex)
                }
                val replaceVault = restoredKey != null
                val tables = if (replaceVault) TABLES else TABLES.filterNot { it == "vault_entry" }
                room.runInTransaction(Runnable {
                    vaultPreserved = !replaceVault && (db.hasVaultEntries("main") || db.hasVaultEntries("bk"))
                    db.execSQL("PRAGMA defer_foreign_keys = ON")
                    for (t in tables.asReversed()) db.execSQL("DELETE FROM main.`$t`")
                    for (t in tables) db.execSQL("INSERT INTO main.`$t` SELECT * FROM bk.`$t`")
                    if (replaceVault) db.execSQL("DELETE FROM main.app_meta")
                    else db.execSQL("DELETE FROM main.app_meta WHERE `key` <> ?", arrayOf<Any?>(VaultSession.META_WRAPPED))
                    db.execSQL(
                        "INSERT OR REPLACE INTO main.app_meta SELECT * FROM bk.app_meta WHERE `key` NOT IN (?, ?)",
                        arrayOf<Any?>(KEY_VDK, VaultSession.META_WRAPPED)
                    )
                })
            } finally {
                runCatching { db.execSQL("DETACH DATABASE bk") }
            }
            room.invalidationTracker.refreshVersionsAsync()
            val key = restoredKey
            if (key != null) vault.adoptRestoredKey(key) else {
                vault.lock()
                vault.refresh()
            }
            BackupResult.Restored(key != null, vaultPreserved)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            BackupResult.Failed(e.javaClass.simpleName)
        } finally {
            restoredKey?.fill(0)
            cleanTmp()
        }
    }

    private fun SupportSQLiteDatabase.hasVaultEntries(schema: String): Boolean =
        query("SELECT 1 FROM $schema.vault_entry LIMIT 1").use { it.moveToFirst() }

    companion object {
        const val KEY_VDK = "backup.vault.vdk"
        /** Parents before children. app_meta is handled separately. */
        val TABLES = listOf(
            "exercise", "program", "program_day", "program_exercise", "set_prescription",
            "workout_session", "set_log", "f_table_override",
            "vault_entry", "calendar_event", "calendar_exdate", "note", "nutrition_log", "dnd_character", "dnd_monster", "dnd_roll"
        )

        private fun hex(b: ByteArray) = b.joinToString("") { "%02x".format(it) }
        private fun unhex(s: String) = ByteArray(s.length / 2) { s.substring(2 * it, 2 * it + 2).toInt(16).toByte() }
    }
}
