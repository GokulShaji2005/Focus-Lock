package com.example.focuslock2o.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class CheckScheduleTest {

    private val today = 100L
    private val now = 1_000_000L

    private fun minutes(count: Int) = LimitPolicy.minutes(count)

    private fun delay(
        rules: Map<String, LimitRule>,
        used: Map<String, Long> = emptyMap(),
        cooldowns: Map<String, Cooldown> = emptyMap(),
        bonus: Bonus = Bonus()
    ) = CheckSchedule.delayMillis(rules, used, bonus, cooldowns, today, now)

    @Test
    fun waitsForTheSmallestTimeLeft() {
        val rules = mapOf("a" to LimitRule(10), "b" to LimitRule(12))
        assertEquals(minutes(6), delay(rules, mapOf("a" to minutes(4))))
    }

    @Test
    fun neverWaitsLongerThanTheMaximum() {
        assertEquals(CheckSchedule.MAX_MILLIS, delay(mapOf("a" to LimitRule(60))))
        assertEquals(CheckSchedule.MAX_MILLIS, delay(emptyMap()))
    }

    @Test
    fun waitsAtLeastTheMinimumNearTheLimit() {
        val used = mapOf("a" to minutes(10) - 2_000)
        assertEquals(CheckSchedule.MIN_MILLIS, delay(mapOf("a" to LimitRule(10)), used))
    }

    @Test
    fun checksOftenWhileAnAppIsUsedUp() {
        val rules = mapOf("a" to LimitRule(10), "b" to LimitRule(60))
        assertEquals(CheckSchedule.BLOCKED_MILLIS, delay(rules, mapOf("a" to minutes(10))))
    }

    @Test
    fun checksOftenOnlyWhileATimedBlockLasts() {
        val rules = mapOf("a" to LimitRule(10, blockMinutes = 30))
        val used = mapOf("a" to minutes(10))
        val running = Cooldown(now + minutes(30), today, minutes(10))
        val over = Cooldown(now - 1, today, minutes(10))

        assertEquals(CheckSchedule.BLOCKED_MILLIS, delay(rules, used, mapOf("a" to running)))
        assertEquals(minutes(10), delay(rules, used, mapOf("a" to over)))
    }

    @Test
    fun countsTheBonusAsTimeLeft() {
        val bonus = Bonus(today, setOf("a"))
        val used = mapOf("a" to minutes(10))
        assertEquals(minutes(10), delay(mapOf("a" to LimitRule(10)), used, bonus = bonus))
    }
}
