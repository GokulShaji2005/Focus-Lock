package com.example.focuslock2o.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CheckScheduleTest {

    private val today = 100L
    private val now = 1_000_000L
    private val rules = mapOf("a" to LimitRule(10), "b" to LimitRule(60))

    private fun minutes(count: Int) = LimitPolicy.minutes(count)

    private fun delay(foreground: Set<String>, used: Map<String, Long> = emptyMap()) =
        CheckSchedule.delayMillis(foreground, rules, used, Bonus(), emptyMap(), today, now)

    @Test
    fun setsNoTimerWhenNoLimitedAppIsOpen() {
        assertNull(delay(emptySet()))
        assertNull(delay(setOf("other")))
    }

    @Test
    fun waitsForTheTimeLeftOfTheOpenApp() {
        assertEquals(minutes(6), delay(setOf("a"), mapOf("a" to minutes(4))))
    }

    @Test
    fun staysWithinTheMinimumAndMaximum() {
        assertEquals(CheckSchedule.MAX_MILLIS, delay(setOf("b")))
        assertEquals(CheckSchedule.MIN_MILLIS, delay(setOf("a"), mapOf("a" to minutes(10) - 1)))
    }

    @Test
    fun retriesWhileABlockedAppIsStillOpen() {
        assertEquals(CheckSchedule.BLOCKED_MILLIS, delay(setOf("a"), mapOf("a" to minutes(10))))
    }
}
