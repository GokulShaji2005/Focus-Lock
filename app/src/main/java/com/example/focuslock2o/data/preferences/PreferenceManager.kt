package com.example.focuslock2o.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.focuslock2o.domain.Bonus
import com.example.focuslock2o.domain.Cooldown
import com.example.focuslock2o.domain.LimitPolicy
import com.example.focuslock2o.domain.LimitRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

data class LimitState(
    val rules: Map<String, LimitRule> = emptyMap(),
    val bonus: Bonus = Bonus(),
    val cooldowns: Map<String, Cooldown> = emptyMap()
)

class PreferenceManager(private val context: Context) {

    private val rulesKey = stringSetPreferencesKey("limit_rules")
    private val bonusDayKey = longPreferencesKey("bonus_day")
    private val bonusPackagesKey = stringSetPreferencesKey("bonus_packages")

    private val cooldownsKey = stringSetPreferencesKey("cooldowns")

    val state: Flow<LimitState> = context.dataStore.data.map(::read)

    suspend fun updateRule(packageName: String, change: (LimitRule?) -> LimitRule?) {
        context.dataStore.edit { preferences ->
            val rules = read(preferences).rules.toMutableMap()
            val updated = change(rules[packageName])
            if (updated == null) rules.remove(packageName) else rules[packageName] = updated
            preferences[rulesKey] = rules.map { (name, rule) -> encode(name, rule) }.toSet()
        }
    }

    suspend fun updateBonus(change: (LimitState) -> Bonus) {
        context.dataStore.edit { preferences ->
            val bonus = change(read(preferences))
            preferences[bonusDayKey] = bonus.day
            preferences[bonusPackagesKey] = bonus.packages
        }
    }

    /** Applies [change] to the saved blocks and returns the state afterwards. */
    suspend fun updateCooldowns(change: (LimitState) -> Map<String, Cooldown>): LimitState {
        val saved = context.dataStore.edit { preferences ->
            preferences[cooldownsKey] = change(read(preferences)).map { (name, cooldown) ->
                "$name|${cooldown.until}|${cooldown.day}|${cooldown.baselineMillis}"
            }.toSet()
        }
        return read(saved)
    }

    private fun read(preferences: Preferences) = LimitState(
        rules = preferences[rulesKey].orEmpty().associate(::decode),
        bonus = Bonus(
            day = preferences[bonusDayKey] ?: -1,
            packages = preferences[bonusPackagesKey].orEmpty()
        ),
        cooldowns = preferences[cooldownsKey].orEmpty().associate { value ->
            val (name, until, day, baseline) = value.split('|')
            name to Cooldown(until.toLong(), day.toLong(), baseline.toLong())
        }
    )

    private fun encode(packageName: String, rule: LimitRule): String = listOf(
        packageName, rule.limitMinutes, rule.pendingMinutes ?: "", rule.pendingFromDay,
        rule.blockMinutes, rule.pendingBlockMinutes
    ).joinToString("|")

    private fun decode(value: String): Pair<String, LimitRule> {
        val fields = value.split('|')
        // Rules saved by the first version have no block fields.
        return fields[0] to LimitRule(
            limitMinutes = fields[1].toInt(),
            pendingMinutes = fields[2].toIntOrNull(),
            pendingFromDay = fields[3].toLong(),
            blockMinutes = fields.getOrNull(4)?.toInt() ?: LimitPolicy.UNTIL_MIDNIGHT,
            pendingBlockMinutes = fields.getOrNull(5)?.toInt() ?: LimitPolicy.UNTIL_MIDNIGHT
        )
    }
}
