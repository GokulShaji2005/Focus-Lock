package com.example.focuslock2o.data.preferences

import com.example.focuslock2o.data.usage.UsageSnapshot
import com.example.focuslock2o.domain.Cooldown
import com.example.focuslock2o.domain.LimitPolicy

/** The saved blocks plus any that have just become due. */
fun LimitState.dueCooldowns(snapshot: UsageSnapshot, now: Long): Map<String, Cooldown> {
    val result = cooldowns.toMutableMap()
    rules.forEach { (name, rule) ->
        LimitPolicy.startCooldown(
            rule, cooldowns[name], snapshot.usedMillis[name] ?: 0, now, snapshot.day
        )?.let { result[name] = it }
    }
    return result
}
