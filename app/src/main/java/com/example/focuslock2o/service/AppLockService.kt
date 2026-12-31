package com.example.focuslock2o.service

import android.accessibilityservice.AccessibilityService
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import android.view.accessibility.AccessibilityEvent
import androidx.core.app.NotificationCompat
import com.example.focuslock2o.data.preferences.PreferenceManager
import com.example.focuslock2o.ui.activities.BlockedActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class AppLockService : AccessibilityService() {

    private val serviceJob = SupervisorJob()
    private val serviceScope = CoroutineScope(Dispatchers.Main + serviceJob)
    private lateinit var preferenceManager: PreferenceManager
    private var lockedApps = setOf<String>()

    companion object {
        private const val CHANNEL_ID = "FocusLockChannel"
        private const val NOTIFICATION_ID = 1
    }

    override fun onServiceConnected() {
        super.onServiceConnected()
        Log.d("AppLockService", "Service Connected")
        
        createNotificationChannel()
        startForeground(NOTIFICATION_ID, createNotification())
        
        preferenceManager = PreferenceManager(applicationContext)
        
        serviceScope.launch {
            preferenceManager.lockedApps.collectLatest {
                lockedApps = it
                Log.d("AppLockService", "Updated locked apps: $lockedApps")
            }
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Focus Lock Service",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Running in the background to monitor app locks"
            }
            val notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("Focus Lock Active")
            .setContentText("Monitoring locked apps to help you stay focused.")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setOngoing(true)
            .build()
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        val packageName = event.packageName?.toString() ?: return
        
        // Skip if it's our own app
        if (packageName == applicationContext.packageName) return

        if (lockedApps.contains(packageName)) {
            // Check for window state changes or content changes to catch apps trying to resume
            if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED || 
                event.eventType == AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED) {
                
                Log.d("AppLockService", "Locking app: $packageName")
                val intent = Intent(this, BlockedActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or 
                             Intent.FLAG_ACTIVITY_CLEAR_TASK or 
                             Intent.FLAG_ACTIVITY_NO_ANIMATION)
                }
                startActivity(intent)
            }
        }
    }

    override fun onInterrupt() {}

    override fun onDestroy() {
        super.onDestroy()
        serviceScope.cancel()
    }
}
