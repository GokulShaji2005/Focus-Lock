package com.example.focuslock2o.domain

/** Decides how long the open app can be left before its limit has to be looked at again. */
object CheckSchedule {
    const val BLOCKED_MILLIS = 3_000L
    const val MIN_MILLIS = 1_000L
    const val MAX_MILLIS = 15 * 60_000L

    /**
     * The smallest time left among the apps in [foreground], or null if none of them has a limit.
     * A blocked app that is still on screen is retried shortly, in case the block screen failed.
     */
    fun delayMillis(
        foreground: Set<String>,
        rules: Map<String, LimitRule>,
        usedMillis: Map<String, Long>,
        bonus: Bonus,
        cooldowns: Map<String, Cooldown>,
        today: Long,
        now: Long
    ): Long? = foreground.mapNotNull { name ->
        LimitPolicy.millisLeft(
            name, rules[name], usedMillis[name] ?: 0, bonus, today, cooldowns[name], now
        )
    }.minOfOrNull { left ->
        if (left <= 0) BLOCKED_MILLIS else left.coerceIn(MIN_MILLIS, MAX_MILLIS)
    }
}
