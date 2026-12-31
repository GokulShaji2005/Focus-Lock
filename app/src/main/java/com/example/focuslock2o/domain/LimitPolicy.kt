package com.example.focuslock2o.domain

/** A daily limit for one app. A looser setting waits in [pendingMinutes] until [pendingFromDay]. */
data class LimitRule(
    val limitMinutes: Int,
    val pendingMinutes: Int? = null,
    val pendingFromDay: Long = 0
) {
    val turnsOffLater: Boolean get() = pendingMinutes == LimitPolicy.OFF
}

/** The one reboot bonus of a day, and the apps it was given to. */
data class Bonus(val day: Long = -1, val packages: Set<String> = emptySet())

object LimitPolicy {
    const val OFF = 0
    const val BONUS_MINUTES = 10

    /** The rule in force on [today], or null if the app has no limit. */
    fun effective(rule: LimitRule?, today: Long): LimitRule? {
        val pending = rule?.pendingMinutes ?: return rule
        if (today < rule.pendingFromDay) return rule
        return if (pending == OFF) null else LimitRule(pending)
    }

    /** True once today's limit is used up. The settings stay frozen from then until midnight. */
    fun isLocked(rule: LimitRule?, usedMillis: Long, today: Long): Boolean {
        val current = effective(rule, today) ?: return false
        return usedMillis >= minutes(current.limitMinutes)
    }

    fun isBlocked(
        packageName: String,
        rule: LimitRule?,
        usedMillis: Long,
        bonus: Bonus,
        today: Long
    ): Boolean {
        val current = effective(rule, today) ?: return false
        val extra = if (bonus.day == today && packageName in bonus.packages) BONUS_MINUTES else 0
        return usedMillis >= minutes(current.limitMinutes + extra)
    }

    /**
     * The rule after the user asks for [requestedMinutes] ([OFF] to remove the limit).
     * Stricter changes apply now, looser ones tomorrow, and nothing changes while locked.
     */
    fun change(rule: LimitRule?, requestedMinutes: Int, usedMillis: Long, today: Long): LimitRule? {
        val current = effective(rule, today)
            ?: return if (requestedMinutes > OFF) LimitRule(requestedMinutes) else null
        if (isLocked(current, usedMillis, today)) return current
        return if (requestedMinutes != OFF && requestedMinutes <= current.limitMinutes) {
            LimitRule(requestedMinutes)
        } else {
            LimitRule(current.limitMinutes, requestedMinutes, today + 1)
        }
    }

    /** Gives the daily bonus to the apps blocked right now. It is not spent if none are. */
    fun bonusAfterReboot(bonus: Bonus, lockedPackages: Set<String>, today: Long): Bonus =
        if (bonus.day == today || lockedPackages.isEmpty()) bonus else Bonus(today, lockedPackages)

    fun minutes(count: Int): Long = count * 60_000L
}
