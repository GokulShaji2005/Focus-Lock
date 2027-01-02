package com.example.focuslock2o.service

import android.accessibilityservice.AccessibilityService
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.SystemClock
import android.view.accessibility.AccessibilityEvent
import androidx.core.content.ContextCompat
import com.example.focuslock2o.data.preferences.LimitState
import com.example.focuslock2o.data.preferences.PreferenceManager
import com.example.focuslock2o.data.preferences.dueCooldowns
import com.example.focuslock2o.data.usage.UsageRepository
import com.example.focuslock2o.domain.CheckSchedule
import com.example.focuslock2o.domain.LimitPolicy
import com.example.focuslock2o.ui.activities.BlockedActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Blocks an app once it has used up its time for today. Android reports when the window on screen
 * changes, so nothing is polled: between changes it only waits for the open app's time to run out.
 * The events are used as a signal only; screen content is never read.
 */
class FocusAccessibilityService : AccessibilityService() {

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    @Volatile
    private var limits = LimitState()
    private var lastBlockedAt = 0L

    /** Asks for a new check. */
    private val wake = Channel<Unit>(Channel.CONFLATED)

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            wake.trySend(Unit)
        }
    }

    override fun onCreate() {
        super.onCreate()

        val screenEvents = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_USER_PRESENT)
        }
        ContextCompat.registerReceiver(
            this, screenReceiver, screenEvents, ContextCompat.RECEIVER_NOT_EXPORTED
        )

        val preferences = PreferenceManager(applicationContext)
        scope.launch {
            preferences.state.collect {
                limits = it
                wake.trySend(Unit)
            }
        }
        scope.launch {
            val usage = UsageRepository(applicationContext)
            while (isActive) {
                var next: Long? = null
                if (limits.rules.isNotEmpty()) {
                    check(usage, preferences)
                    // Usage records can trail the event, so look once more shortly after.
                    if (withTimeoutOrNull(SETTLE_MILLIS) { wake.receive() } != null) {
                        delay(EVENT_DELAY_MILLIS)
                        continue
                    }
                    next = check(usage, preferences)
                }
                if (next == null) wake.receive()
                else withTimeoutOrNull(next) { wake.receive() }
                delay(EVENT_DELAY_MILLIS)
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        wake.trySend(Unit)
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        unregisterReceiver(screenReceiver)
        scope.cancel()
        super.onDestroy()
    }

    /**
     * Blocks the app on screen if needed. Returns how long until it has to be looked at again,
     * or null if only a change on screen can matter.
     */
    private suspend fun check(usage: UsageRepository, preferences: PreferenceManager): Long? {
        var current = limits
        val snapshot = usage.snapshot()
        val time = System.currentTimeMillis()
        // Every limited app is checked, so a block starts when the time runs out, not at next open.
        if (current.dueCooldowns(snapshot, time) != current.cooldowns) {
            current = preferences.updateCooldowns { it.dueCooldowns(snapshot, time) }
        }
        val next = CheckSchedule.delayMillis(
            snapshot.foreground, current.rules, snapshot.usedMillis, current.bonus,
            current.cooldowns, snapshot.day, time
        )
        val blocked = snapshot.foreground.firstOrNull { name ->
            LimitPolicy.isBlocked(
                name, current.rules[name], snapshot.usedMillis[name] ?: 0, current.bonus,
                snapshot.day, current.cooldowns[name], time
            )
        } ?: return next

        // Give the block screen time to appear before trying again.
        val now = SystemClock.elapsedRealtime()
        if (now - lastBlockedAt < RELAUNCH_DELAY_MILLIS) return next
        lastBlockedAt = now

        val until = current.cooldowns[blocked]?.takeIf {
            LimitPolicy.isCoolingDown(current.rules[blocked], it, time, snapshot.day)
        }?.until ?: 0
        startActivity(BlockedActivity.intent(this, blocked, until))
        return next
    }

    private companion object {
        const val EVENT_DELAY_MILLIS = 300L
        const val SETTLE_MILLIS = 1500L
        const val RELAUNCH_DELAY_MILLIS = 2000L
    }
}
