package com.example.focuslock2o.domain

/**
 * A limit for one app: [limitMinutes] of use, then a block of [blockMinutes]
 * ([LimitPolicy.UNTIL_MIDNIGHT] blocks for the rest of the day).
 * A looser setting waits in the pending fields until [pendingFromDay].
 */
data class LimitRule(
    val limitMinutes: Int,
    val pendingMinutes: Int? = null,
    val pendingFromDay: Long = 0,
    val blockMinutes: Int = LimitPolicy.UNTIL_MIDNIGHT,
    val pendingBlockMinutes: Int = LimitPolicy.UNTIL_MIDNIGHT
) {
    val turnsOffLater: Boolean get() = pendingMinutes == LimitPolicy.OFF
}

/**
 * The latest timed block of an app. It lasts until [until]. [baselineMillis] is the usage on [day]
 * from which the next allowance is counted; during the block the app opens only below it.
 */
data class Cooldown(val until: Long, val day: Long, val baselineMillis: Long)

/** The one reboot bonus of a day, and the apps it was given to. */
data class Bonus(val day: Long = -1, val packages: Set<String> = emptySet())

object LimitPolicy {
    const val OFF = 0
    const val UNTIL_MIDNIGHT = 0
    const val BONUS_MINUTES = 10

    /** The rule in force on [today], or null if the app has no limit. */
    fun effective(rule: LimitRule?, today: Long): LimitRule? {
        val pending = rule?.pendingMinutes ?: return rule
        if (today < rule.pendingFromDay) return rule
        return if (pending == OFF) null else LimitRule(pending, blockMinutes = rule.pendingBlockMinutes)
    }

    /** The usage that counts against the current allowance. */
    fun spentMillis(usedMillis: Long, cooldown: Cooldown?, today: Long): Long =
        (usedMillis - baseline(cooldown, today)).coerceAtLeast(0)

    /** True while a timed block is running. */
    fun isCoolingDown(rule: LimitRule?, cooldown: Cooldown?, now: Long, today: Long): Boolean {
        val current = effective(rule, today) ?: return false
        return current.blockMinutes != UNTIL_MIDNIGHT && cooldown != null && now < cooldown.until
    }

    /** True once the allowance is used up. The settings stay frozen until the block is over. */
    fun isLocked(
        rule: LimitRule?,
        usedMillis: Long,
        today: Long,
        cooldown: Cooldown? = null,
        now: Long = 0
    ): Boolean {
        val current = effective(rule, today) ?: return false
        return isCoolingDown(current, cooldown, now, today) ||
            spentMillis(usedMillis, cooldown, today) >= minutes(current.limitMinutes)
    }

    fun isBlocked(
        packageName: String,
        rule: LimitRule?,
        usedMillis: Long,
        bonus: Bonus,
        today: Long,
        cooldown: Cooldown? = null,
        now: Long = 0
    ): Boolean {
        val left = millisLeft(packageName, rule, usedMillis, bonus, today, cooldown, now)
        return left != null && left <= 0
    }

    /** How much more the app can be used before it is blocked, or null if it has no limit. */
    fun millisLeft(
        packageName: String,
        rule: LimitRule?,
        usedMillis: Long,
        bonus: Bonus,
        today: Long,
        cooldown: Cooldown? = null,
        now: Long = 0
    ): Long? {
        val current = effective(rule, today) ?: return null
        if (isCoolingDown(current, cooldown, now, today)) {
            return baseline(cooldown, today) - usedMillis
        }
        // A timed block gets its bonus through the baseline, not as a longer allowance.
        val extra = if (current.blockMinutes == UNTIL_MIDNIGHT &&
            bonus.day == today && packageName in bonus.packages
        ) BONUS_MINUTES else 0
        return minutes(current.limitMinutes + extra) - spentMillis(usedMillis, cooldown, today)
    }

    /** Starts the timed block if the allowance has just run out, otherwise returns [cooldown]. */
    fun startCooldown(
        rule: LimitRule?,
        cooldown: Cooldown?,
        usedMillis: Long,
        now: Long,
        today: Long
    ): Cooldown? {
        val current = effective(rule, today) ?: return cooldown
        if (current.blockMinutes == UNTIL_MIDNIGHT ||
            isCoolingDown(current, cooldown, now, today) ||
            spentMillis(usedMillis, cooldown, today) < minutes(current.limitMinutes)
        ) return cooldown
        return Cooldown(now + minutes(current.blockMinutes), today, usedMillis)
    }

    /** Lets a blocked app run for the bonus minutes; they don't come out of the next allowance. */
    fun extend(cooldown: Cooldown, usedMillis: Long, today: Long): Cooldown = Cooldown(
        cooldown.until,
        today,
        maxOf(usedMillis, baseline(cooldown, today)) + minutes(BONUS_MINUTES)
    )

    /**
     * The rule after the user asks for [requestedMinutes] ([OFF] to remove the limit).
     * Stricter changes apply now, looser ones tomorrow, and nothing changes while locked.
     */
    fun change(
        rule: LimitRule?,
        requestedMinutes: Int,
        usedMillis: Long,
        today: Long,
        requestedBlockMinutes: Int = UNTIL_MIDNIGHT,
        cooldown: Cooldown? = null,
        now: Long = 0
    ): LimitRule? {
        val requested = LimitRule(requestedMinutes, blockMinutes = requestedBlockMinutes)
        val current = effective(rule, today)
            ?: return if (requestedMinutes > OFF) requested else null
        if (isLocked(current, usedMillis, today, cooldown, now)) return current

        val stricter = requestedMinutes != OFF &&
            requestedMinutes <= current.limitMinutes &&
            strictness(requestedBlockMinutes) >= strictness(current.blockMinutes)
        return if (stricter) {
            requested
        } else {
            LimitRule(
                current.limitMinutes, requestedMinutes, today + 1,
                current.blockMinutes, requestedBlockMinutes
            )
        }
    }

    /** Gives the daily bonus to the apps blocked right now. It is not spent if none are. */
    fun bonusAfterReboot(bonus: Bonus, lockedPackages: Set<String>, today: Long): Bonus =
        if (bonus.day == today || lockedPackages.isEmpty()) bonus else Bonus(today, lockedPackages)

    fun minutes(count: Int): Long = count * 60_000L

    private fun baseline(cooldown: Cooldown?, today: Long): Long =
        if (cooldown?.day == today) cooldown.baselineMillis else 0

    private fun strictness(blockMinutes: Int): Int =
        if (blockMinutes == UNTIL_MIDNIGHT) Int.MAX_VALUE else blockMinutes
}
