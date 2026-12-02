package app.maximus.dnd.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CharacterVitalsTest {
    @Test
    fun damageConsumesTemporaryBeforeCurrentHitPoints() {
        val hero = CharacterBuild(currentHp = 25, tempHp = 6)
        assertEquals(hero.copy(tempHp = 2), hero.adjustHitPoints(30, -4))
        assertEquals(hero.copy(currentHp = 21, tempHp = 0), hero.adjustHitPoints(30, -10))
        assertEquals(hero.copy(currentHp = 0, tempHp = 0), hero.adjustHitPoints(30, Int.MIN_VALUE))
    }

    @Test
    fun healingCapsCurrentPointsWhileLeavingTemporaryPoints() {
        val hero = CharacterBuild(currentHp = 25, tempHp = 6)
        assertEquals(hero.copy(currentHp = 30), hero.adjustHitPoints(30, Int.MAX_VALUE))
        assertEquals(hero.copy(currentHp = 27), hero.adjustHitPoints(30, 2))
        val olderCharacter = hero.copy(currentHp = null, tempHp = 0)
        assertEquals(26, olderCharacter.adjustHitPoints(30, -4).currentHp)
    }
}
