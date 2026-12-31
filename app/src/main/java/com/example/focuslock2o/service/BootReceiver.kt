package com.example.focuslock2o.service

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.example.focuslock2o.data.preferences.PreferenceManager
import com.example.focuslock2o.data.preferences.dueCooldowns
import com.example.focuslock2o.data.usage.UsageRepository
import com.example.focuslock2o.domain.LimitPolicy
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val rebooted = intent.action == Intent.ACTION_BOOT_COMPLETED
        if (!rebooted && intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return

        val appContext = context.applicationContext
        val result = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                // The bonus is saved before the service starts, so it is not blocked first.
                if (rebooted) giveBonus(appContext)
                MonitorService.start(appContext)
            } finally {
                result.finish()
            }
        }
    }

    private suspend fun giveBonus(context: Context) {
        val snapshot = UsageRepository(context).snapshot()
        val preferences = PreferenceManager(context)
        val now = System.currentTimeMillis()
        val state = preferences.updateCooldowns { it.dueCooldowns(snapshot, now) }

        fun used(name: String) = snapshot.usedMillis[name] ?: 0
        val locked = state.rules.filter { (name, rule) ->
            LimitPolicy.isLocked(rule, used(name), snapshot.day, state.cooldowns[name], now)
        }.keys
        val bonus = LimitPolicy.bonusAfterReboot(state.bonus, locked, snapshot.day)
        if (bonus == state.bonus) return

        preferences.updateBonus { bonus }
        preferences.updateCooldowns { latest ->
            latest.cooldowns.mapValues { (name, cooldown) ->
                val running = name in locked &&
                    LimitPolicy.isCoolingDown(latest.rules[name], cooldown, now, snapshot.day)
                if (running) LimitPolicy.extend(cooldown, used(name), snapshot.day) else cooldown
            }
        }
    }
}
