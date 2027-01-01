package com.example.focuslock2o.service

import android.app.KeyguardManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.focuslock2o.R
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
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/**
 * Blocks the app on screen once it has used up its time for today. It checks only while the phone
 * is unlocked, and waits as long as [CheckSchedule] says is safe between checks.
 */
class MonitorService : Service() {

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    @Volatile
    private var limits = LimitState()
    private var lastBlockedAt = 0L

    /** Cuts the current wait short when something that affects it has changed. */
    private val wake = Channel<Unit>(Channel.CONFLATED)

    private val screenReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            wake.trySend(Unit)
        }
    }

    override fun onCreate() {
        super.onCreate()
        showNotification()

        val screenEvents = IntentFilter().apply {
            addAction(Intent.ACTION_SCREEN_OFF)
            addAction(Intent.ACTION_SCREEN_ON)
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
            val power = getSystemService(PowerManager::class.java)
            val keyguard = getSystemService(KeyguardManager::class.java)
            while (isActive) {
                when {
                    // Nothing to watch until the screen comes on or a limit is set.
                    !power.isInteractive || limits.rules.isEmpty() -> wake.receive()
                    // Look again shortly, in case the unlock broadcast is missed.
                    keyguard.isKeyguardLocked -> waitFor(CheckSchedule.BLOCKED_MILLIS)
                    else -> waitFor(check(usage, preferences))
                }
            }
        }
    }

    private suspend fun waitFor(millis: Long) {
        withTimeoutOrNull(millis) { wake.receive() }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        // Sent when the app is opened, which is also when a permission may have just been granted.
        wake.trySend(Unit)
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        unregisterReceiver(screenReceiver)
        scope.cancel()
        super.onDestroy()
    }

    /** Blocks the app on screen if needed and returns how long to wait before the next check. */
    private suspend fun check(usage: UsageRepository, preferences: PreferenceManager): Long {
        var current = limits
        val snapshot = usage.snapshot()
        val time = System.currentTimeMillis()
        // Every limited app is checked, so a block starts when the time runs out, not at next open.
        if (current.dueCooldowns(snapshot, time) != current.cooldowns) {
            current = preferences.updateCooldowns { it.dueCooldowns(snapshot, time) }
        }
        val next = CheckSchedule.delayMillis(
            current.rules, snapshot.usedMillis, current.bonus, current.cooldowns, snapshot.day, time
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

    private fun showNotification() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Daily limits", NotificationManager.IMPORTANCE_LOW)
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Focus Lock is on")
            .setContentText("Watching your daily app limits.")
            .setSmallIcon(R.drawable.ic_lock)
            .setOngoing(true)
            .build()

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    companion object {
        private const val CHANNEL_ID = "FocusLockChannel"
        private const val NOTIFICATION_ID = 1
        private const val RELAUNCH_DELAY_MILLIS = 2000L

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, MonitorService::class.java))
        }
    }
}
