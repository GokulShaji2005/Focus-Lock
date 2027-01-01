package com.example.focuslock2o.domain

/** Decides how long the monitor can wait before it has to look at the usage again. */
object CheckSchedule {
    const val BLOCKED_MILLIS = 3_000L
    const val MIN_MILLIS = 10_000L
    const val MAX_MILLIS = 15 * 60_000L

    /**
     * An app can't use up its time faster than the clock runs, so it is safe to wait for the
     * smallest time left. While any app is blocked, checks stay frequent so reopening it fails.
     */
    fun delayMillis(
        rules: Map<String, LimitRule>,
        usedMillis: Map<String, Long>,
        bonus: Bonus,
        cooldowns: Map<String, Cooldown>,
        today: Long,
        now: Long
    ): Long = rules.minOfOrNull { (name, rule) ->
        val left = LimitPolicy.millisLeft(
            name, rule, usedMillis[name] ?: 0, bonus, today, cooldowns[name], now
        )
        when {
            left == null -> MAX_MILLIS
            left <= 0 -> BLOCKED_MILLIS
            else -> left.coerceIn(MIN_MILLIS, MAX_MILLIS)
        }
    } ?: MAX_MILLIS
}
