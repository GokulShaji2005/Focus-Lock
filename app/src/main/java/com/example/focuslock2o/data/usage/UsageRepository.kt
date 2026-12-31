package com.example.focuslock2o.data.usage

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import com.example.focuslock2o.domain.UsageEvent
import com.example.focuslock2o.domain.UsageEventType
import com.example.focuslock2o.domain.UsageTracker
import java.time.LocalDate
import java.time.ZoneId

data class UsageSnapshot(
    val day: Long,
    val usedMillis: Map<String, Long>,
    val foreground: Set<String>
)

/** Reads today's usage from Android, fetching only the events that are new since the last call. */
class UsageRepository(context: Context) {

    private val usageStats = context.getSystemService(UsageStatsManager::class.java)
    private var tracker = UsageTracker(0)
    private var trackedDayStart = -1L
    private var nextQueryStart = 0L

    @Synchronized
    fun snapshot(): UsageSnapshot {
        val now = System.currentTimeMillis()
        val today = LocalDate.now()
        val dayStart = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()

        // A new day, or the clock was moved back: start counting again.
        if (dayStart != trackedDayStart || now < nextQueryStart) {
            tracker = UsageTracker(dayStart)
            trackedDayStart = dayStart
            nextQueryStart = dayStart - LOOK_BACK_MILLIS
        }

        // Null while the phone has not been unlocked, empty without usage access.
        val events: UsageEvents? = usageStats.queryEvents(nextQueryStart, now)
        val event = UsageEvents.Event()
        while (events != null && events.getNextEvent(event)) {
            nextQueryStart = event.timeStamp + 1
            val type = when (event.eventType) {
                UsageEvents.Event.ACTIVITY_RESUMED -> UsageEventType.RESUMED
                UsageEvents.Event.ACTIVITY_PAUSED,
                UsageEvents.Event.ACTIVITY_STOPPED -> UsageEventType.PAUSED
                UsageEvents.Event.SCREEN_NON_INTERACTIVE -> UsageEventType.SCREEN_OFF
                UsageEvents.Event.DEVICE_SHUTDOWN -> UsageEventType.SHUTDOWN
                UsageEvents.Event.DEVICE_STARTUP -> UsageEventType.STARTUP
                else -> continue
            }
            tracker.add(
                UsageEvent(event.timeStamp, type, event.packageName.orEmpty(), event.className.orEmpty())
            )
        }

        return UsageSnapshot(today.toEpochDay(), tracker.usedMillis(now), tracker.foreground)
    }

    private companion object {
        // Far enough back to see an app that was opened before midnight and is still open.
        const val LOOK_BACK_MILLIS = 24 * 60 * 60 * 1000L
    }
}
