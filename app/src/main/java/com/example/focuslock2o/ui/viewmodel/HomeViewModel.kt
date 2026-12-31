package com.example.focuslock2o.ui.viewmodel

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.focuslock2o.data.model.AppInfo
import com.example.focuslock2o.data.preferences.PreferenceManager
import com.example.focuslock2o.data.repository.AppRepository
import com.example.focuslock2o.data.usage.UsageRepository
import com.example.focuslock2o.data.usage.UsageSnapshot
import com.example.focuslock2o.domain.LimitPolicy
import com.example.focuslock2o.domain.LimitRule
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class AppRow(
    val app: AppInfo,
    /** The limit in force today, or null if there is none. */
    val rule: LimitRule?,
    /** Usage counting against the current allowance. */
    val usedMillis: Long,
    /** When the running timed block ends, or null. */
    val blockedUntil: Long?,
    val locked: Boolean,
    val blocked: Boolean
)

class HomeViewModel(
    private val appRepository: AppRepository,
    private val usageRepository: UsageRepository,
    private val preferenceManager: PreferenceManager
) : ViewModel() {

    private val apps = MutableStateFlow<List<AppInfo>?>(null)
    private val usage = MutableStateFlow<UsageSnapshot?>(null)

    /** Null while loading. */
    val rows: StateFlow<List<AppRow>?> =
        combine(apps, usage, preferenceManager.state) { apps, usage, limits ->
            if (apps == null || usage == null) return@combine null
            apps.map { app ->
                val name = app.packageName
                val rule = LimitPolicy.effective(limits.rules[name], usage.day)
                val used = usage.usedMillis[name] ?: 0
                val cooldown = limits.cooldowns[name]
                val now = System.currentTimeMillis()
                AppRow(
                    app = app,
                    rule = rule,
                    usedMillis = LimitPolicy.spentMillis(used, cooldown, usage.day),
                    blockedUntil = cooldown?.until?.takeIf {
                        LimitPolicy.isCoolingDown(rule, cooldown, now, usage.day)
                    },
                    locked = LimitPolicy.isLocked(rule, used, usage.day, cooldown, now),
                    blocked = LimitPolicy.isBlocked(
                        name, rule, used, limits.bonus, usage.day, cooldown, now
                    )
                )
            }.sortedBy { it.rule == null }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    init {
        viewModelScope.launch { apps.value = appRepository.installedApps() }
    }

    suspend fun refreshUsage() {
        usage.value = readUsage()
    }

    suspend fun hasLimits(): Boolean = preferenceManager.state.first().rules.isNotEmpty()

    fun setLimit(packageName: String, minutes: Int, blockMinutes: Int, onSaved: () -> Unit) {
        viewModelScope.launch {
            val snapshot = readUsage()
            val cooldown = preferenceManager.state.first().cooldowns[packageName]
            preferenceManager.updateRule(packageName) { rule ->
                LimitPolicy.change(
                    rule, minutes, snapshot.usedMillis[packageName] ?: 0, snapshot.day,
                    blockMinutes, cooldown, System.currentTimeMillis()
                )
            }
            usage.value = snapshot
            onSaved()
        }
    }

    private suspend fun readUsage() = withContext(Dispatchers.IO) { usageRepository.snapshot() }
}
