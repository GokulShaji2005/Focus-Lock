package com.example.focuslock2o.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.focuslock2o.domain.Bonus
import com.example.focuslock2o.domain.LimitRule
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "settings")

data class LimitState(
    val rules: Map<String, LimitRule> = emptyMap(),
    val bonus: Bonus = Bonus()
)

class PreferenceManager(private val context: Context) {

    private val rulesKey = stringSetPreferencesKey("limit_rules")
    private val bonusDayKey = longPreferencesKey("bonus_day")
    private val bonusPackagesKey = stringSetPreferencesKey("bonus_packages")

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

    private fun read(preferences: Preferences) = LimitState(
        rules = preferences[rulesKey].orEmpty().associate(::decode),
        bonus = Bonus(
            day = preferences[bonusDayKey] ?: -1,
            packages = preferences[bonusPackagesKey].orEmpty()
        )
    )

    private fun encode(packageName: String, rule: LimitRule): String =
        "$packageName|${rule.limitMinutes}|${rule.pendingMinutes ?: ""}|${rule.pendingFromDay}"

    private fun decode(value: String): Pair<String, LimitRule> {
        val (packageName, limit, pending, fromDay) = value.split('|')
        return packageName to LimitRule(limit.toInt(), pending.toIntOrNull(), fromDay.toLong())
    }
}
