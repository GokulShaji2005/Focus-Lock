package com.example.focuslock2o.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.focuslock2o.data.preferences.LimitState
import com.example.focuslock2o.data.preferences.PreferenceManager
import com.example.focuslock2o.data.usage.UsageRepository
import com.example.focuslock2o.domain.LimitPolicy
import com.example.focuslock2o.ui.activities.BlockedActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Checks once a second whether the app on screen has used up its time for today. */
class MonitorService : Service() {

    private val scope = CoroutineScope(Dispatchers.Default + SupervisorJob())
    @Volatile
    private var limits = LimitState()
    private var lastBlockedAt = 0L

    override fun onCreate() {
        super.onCreate()
        showNotification()

        scope.launch {
            PreferenceManager(applicationContext).state.collect { limits = it }
        }
        scope.launch {
            val usage = UsageRepository(applicationContext)
            val power = getSystemService(PowerManager::class.java)
            while (isActive) {
                if (power.isInteractive && limits.rules.isNotEmpty()) check(usage)
                delay(CHECK_INTERVAL_MILLIS)
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_STICKY

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onDestroy() {
        scope.cancel()
        super.onDestroy()
    }

    private fun check(usage: UsageRepository) {
        val current = limits
        val snapshot = usage.snapshot()
        val blocked = snapshot.foreground.firstOrNull { name ->
            LimitPolicy.isBlocked(
                name, current.rules[name], snapshot.usedMillis[name] ?: 0, current.bonus, snapshot.day
            )
        } ?: return

        // Give the block screen time to appear before trying again.
        val now = SystemClock.elapsedRealtime()
        if (now - lastBlockedAt < RELAUNCH_DELAY_MILLIS) return
        lastBlockedAt = now

        startActivity(BlockedActivity.intent(this, blocked))
    }

    private fun showNotification() {
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Daily limits", NotificationManager.IMPORTANCE_LOW)
        )
        val notification: Notification = NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Focus Lock is on")
            .setContentText("Watching your daily app limits.")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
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
        private const val CHECK_INTERVAL_MILLIS = 1000L
        private const val RELAUNCH_DELAY_MILLIS = 2000L

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, MonitorService::class.java))
        }
    }
}
