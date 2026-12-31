package com.example.focuslock2o.domain

import com.example.focuslock2o.domain.UsageEventType.PAUSED
import com.example.focuslock2o.domain.UsageEventType.RESUMED
import com.example.focuslock2o.domain.UsageEventType.SCREEN_OFF
import com.example.focuslock2o.domain.UsageEventType.STARTUP
import org.junit.Assert.assertEquals
import org.junit.Test

class UsageTrackerTest {
    private fun tracker(vararg events: UsageEvent) =
        UsageTracker(dayStart = 1000).apply { events.forEach(::add) }

    private fun event(time: Long, type: UsageEventType, screen: String = "Main") =
        UsageEvent(time, type, "app", screen)

    @Test
    fun addsUpSeparateSessions() {
        val tracker = tracker(
            event(1100, RESUMED), event(1200, PAUSED),
            event(1500, RESUMED), event(1550, PAUSED)
        )
        assertEquals(150L, tracker.usedMillis(2000)["app"])
    }

    @Test
    fun countsAnAppThatIsStillOpen() {
        val tracker = tracker(event(1100, RESUMED))
        assertEquals(400L, tracker.usedMillis(1500)["app"])
        assertEquals(setOf("app"), tracker.foreground)
    }

    @Test
    fun countsOnlyTheTimeAfterMidnight() {
        val tracker = tracker(event(800, RESUMED), event(1300, PAUSED))
        assertEquals(300L, tracker.usedMillis(2000)["app"])
    }

    @Test
    fun movingBetweenScreensKeepsOneSession() {
        val tracker = tracker(
            event(1100, RESUMED, "A"), event(1200, RESUMED, "B"),
            event(1200, PAUSED, "A"), event(1400, PAUSED, "B")
        )
        assertEquals(300L, tracker.usedMillis(2000)["app"])
    }

    @Test
    fun screenOffStopsTheClock() {
        val tracker = tracker(event(1100, RESUMED), UsageEvent(1300, SCREEN_OFF))
        assertEquals(200L, tracker.usedMillis(5000)["app"])
        assertEquals(emptySet<String>(), tracker.foreground)
    }

    @Test
    fun aForcedRestartDropsTheUnfinishedSession() {
        val tracker = tracker(event(1100, RESUMED), UsageEvent(1900, STARTUP))
        assertEquals(null, tracker.usedMillis(5000)["app"])
    }
}
