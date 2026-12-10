package app.maximus.ui.dnd

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * The D&D module's own look: black table, graphite cards, bone-white type and crimson accents, with an
 * ember orange for warnings and fire. Everything inside the module reads its colours from
 * MaterialTheme, so wrapping a screen in [DndTheme] restyles it completely.
 */
object DndPalette {
    val Crimson = Color(0xFFE0313F)
    val CrimsonBright = Color(0xFFFF4D5A)
    val Blood = Color(0xFF7A0F1C)
    val Ember = Color(0xFFFF7A3D)
    val Gold = Color(0xFFE8B04B)
    val Ink = Color(0xFF09090A)
    val Coal = Color(0xFF111113)
    val Graphite = Color(0xFF18191C)
    val Iron = Color(0xFF212327)
    val Steel = Color(0xFF2C2E33)
    val Ash = Color(0xFFA9ADB4)
    val Fog = Color(0xFFCDD0D5)
    val Bone = Color(0xFFF7F4F1)
    val Hairline = Color(0xFF34363C)
}

private val Scheme = darkColorScheme(
    primary = DndPalette.Crimson,
    onPrimary = Color.White,
    primaryContainer = Color(0xFF3D1117),
    onPrimaryContainer = Color(0xFFFFD9DC),
    inversePrimary = DndPalette.Blood,
    secondary = DndPalette.Fog,
    onSecondary = DndPalette.Ink,
    secondaryContainer = DndPalette.Steel,
    onSecondaryContainer = DndPalette.Bone,
    tertiary = DndPalette.Ember,
    onTertiary = Color(0xFF2B1004),
    tertiaryContainer = Color(0xFF4A2211),
    onTertiaryContainer = Color(0xFFFFDBCB),
    background = DndPalette.Ink,
    onBackground = DndPalette.Bone,
    surface = DndPalette.Ink,
    onSurface = DndPalette.Bone,
    surfaceVariant = DndPalette.Steel,
    onSurfaceVariant = DndPalette.Ash,
    surfaceTint = DndPalette.Crimson,
    inverseSurface = DndPalette.Bone,
    inverseOnSurface = DndPalette.Ink,
    error = Color(0xFFFF8A80),
    onError = Color(0xFF410002),
    errorContainer = Color(0xFF5C1A1A),
    onErrorContainer = Color(0xFFFFDAD6),
    outline = Color(0xFF8C9097),
    outlineVariant = DndPalette.Hairline,
    scrim = Color.Black,
    surfaceBright = Color(0xFF38393E),
    surfaceDim = DndPalette.Ink,
    surfaceContainerLowest = Color(0xFF050505),
    surfaceContainerLow = DndPalette.Coal,
    surfaceContainer = DndPalette.Graphite,
    surfaceContainerHigh = DndPalette.Iron,
    surfaceContainerHighest = DndPalette.Steel
)

@Composable
fun DndTheme(content: @Composable () -> Unit) {
    val t = MaterialTheme.typography
    val bone = DndPalette.Bone
    val typography = t.copy(
        displayLarge = t.displayLarge.copy(color = bone),
        displayMedium = t.displayMedium.copy(color = bone),
        displaySmall = t.displaySmall.copy(color = bone),
        headlineLarge = t.headlineLarge.copy(color = bone),
        headlineMedium = t.headlineMedium.copy(color = bone),
        headlineSmall = t.headlineSmall.copy(color = bone),
        titleLarge = t.titleLarge.copy(color = bone),
        titleMedium = t.titleMedium.copy(color = bone),
        titleSmall = t.titleSmall.copy(color = bone)
    )
    MaterialTheme(colorScheme = Scheme, typography = typography, shapes = MaterialTheme.shapes, content = content)
}
