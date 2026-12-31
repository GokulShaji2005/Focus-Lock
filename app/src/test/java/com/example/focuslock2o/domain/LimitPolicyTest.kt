package com.example.focuslock2o.domain

import com.example.focuslock2o.domain.LimitPolicy.OFF
import com.example.focuslock2o.domain.LimitPolicy.minutes
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LimitPolicyTest {
    private val today = 100L
    private val app = "com.instagram.android"
    private val thirty = LimitRule(30)

    @Test
    fun newLimitAppliesAtOnce() {
        assertEquals(thirty, LimitPolicy.change(null, 30, 0, today))
    }

    @Test
    fun lowerLimitAppliesAtOnce() {
        assertEquals(LimitRule(20), LimitPolicy.change(thirty, 20, 0, today))
    }

    @Test
    fun higherLimitWaitsUntilTomorrow() {
        val changed = LimitPolicy.change(thirty, 60, 0, today)
        assertEquals(30, LimitPolicy.effective(changed, today)?.limitMinutes)
        assertEquals(60, LimitPolicy.effective(changed, today + 1)?.limitMinutes)
    }

    @Test
    fun turningOffWaitsUntilTomorrow() {
        val changed = LimitPolicy.change(thirty, OFF, minutes(29), today)
        assertTrue(LimitPolicy.isBlocked(app, changed, minutes(30), Bonus(), today))
        assertNull(LimitPolicy.effective(changed, today + 1))
    }

    @Test
    fun askingForTheCurrentLimitCancelsAPendingChange() {
        val pending = LimitPolicy.change(thirty, OFF, 0, today)
        assertEquals(thirty, LimitPolicy.change(pending, 30, 0, today))
    }

    @Test
    fun nothingChangesOnceTheLimitIsUsedUp() {
        for (requested in listOf(OFF, 10, 60)) {
            assertEquals(thirty, LimitPolicy.change(thirty, requested, minutes(30), today))
        }
    }

    @Test
    fun blocksExactlyAtTheLimit() {
        assertFalse(LimitPolicy.isBlocked(app, thirty, minutes(30) - 1, Bonus(), today))
        assertTrue(LimitPolicy.isBlocked(app, thirty, minutes(30), Bonus(), today))
    }

    @Test
    fun bonusGivesTenMinutesButKeepsSettingsLocked() {
        val bonus = LimitPolicy.bonusAfterReboot(Bonus(), setOf(app), today)
        assertFalse(LimitPolicy.isBlocked(app, thirty, minutes(39), bonus, today))
        assertTrue(LimitPolicy.isBlocked(app, thirty, minutes(40), bonus, today))
        assertTrue(LimitPolicy.isLocked(thirty, minutes(35), today))
    }

    @Test
    fun bonusIsGivenOncePerDay() {
        val first = LimitPolicy.bonusAfterReboot(Bonus(), setOf(app), today)
        assertEquals(first, LimitPolicy.bonusAfterReboot(first, setOf(app, "other"), today))
        assertEquals(today + 1, LimitPolicy.bonusAfterReboot(first, setOf(app), today + 1).day)
    }

    @Test
    fun rebootWithNothingBlockedKeepsTheBonus() {
        assertEquals(Bonus(), LimitPolicy.bonusAfterReboot(Bonus(), emptySet(), today))
    }

    private val hourBlock = LimitRule(30, blockMinutes = 60)

    private fun blocked(used: Long, cooldown: Cooldown?, now: Long) =
        LimitPolicy.isBlocked(app, hourBlock, used, Bonus(), today, cooldown, now)

    @Test
    fun timedBlockEndsAndGivesAFreshAllowance() {
        val cooldown = LimitPolicy.startCooldown(hourBlock, null, minutes(30), 0, today)!!
        assertEquals(minutes(60), cooldown.until)
        assertTrue(blocked(minutes(30), cooldown, minutes(59)))
        assertFalse(blocked(minutes(30), cooldown, minutes(60)))
        assertFalse(blocked(minutes(59), cooldown, minutes(90)))
        assertTrue(blocked(minutes(60), cooldown, minutes(90)))
    }

    @Test
    fun runningBlockIsNotRestartedAndSurvivesMidnight() {
        val cooldown = LimitPolicy.startCooldown(hourBlock, null, minutes(30), 0, today)!!
        assertEquals(cooldown, LimitPolicy.startCooldown(hourBlock, cooldown, minutes(30), 5, today))
        assertTrue(LimitPolicy.isBlocked(app, hourBlock, 0, Bonus(), today + 1, cooldown, minutes(10)))
    }

    @Test
    fun rebootBonusDuringATimedBlockLeavesTheNextAllowanceWhole() {
        val cooldown = LimitPolicy.startCooldown(hourBlock, null, minutes(30), 0, today)!!
        val extended = LimitPolicy.extend(cooldown, minutes(30), today)
        assertFalse(blocked(minutes(39), extended, minutes(5)))
        assertTrue(blocked(minutes(40), extended, minutes(5)))
        assertFalse(blocked(minutes(69), extended, minutes(61)))
        assertTrue(blocked(minutes(70), extended, minutes(61)))
    }

    @Test
    fun shorterBlockWaitsUntilTomorrowAndLongerAppliesNow() {
        val shorter = LimitPolicy.change(hourBlock, 30, 0, today, requestedBlockMinutes = 30)
        assertEquals(60, LimitPolicy.effective(shorter, today)?.blockMinutes)
        assertEquals(30, LimitPolicy.effective(shorter, today + 1)?.blockMinutes)

        val longer = LimitPolicy.change(hourBlock, 30, 0, today, requestedBlockMinutes = 120)
        assertEquals(120, LimitPolicy.effective(longer, today)?.blockMinutes)
    }

    @Test
    fun settingsStayFrozenDuringATimedBlock() {
        val cooldown = LimitPolicy.startCooldown(hourBlock, null, minutes(30), 0, today)!!
        assertEquals(
            hourBlock,
            LimitPolicy.change(hourBlock, OFF, minutes(30), today, 0, cooldown, minutes(5))
        )
    }
}
