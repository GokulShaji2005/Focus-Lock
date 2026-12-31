package com.example.focuslock2o.domain

enum class UsageEventType { RESUMED, PAUSED, SCREEN_OFF, SHUTDOWN, STARTUP }

data class UsageEvent(
    val time: Long,
    val type: UsageEventType,
    val packageName: String = "",
    val className: String = ""
)

/**
 * Adds up how long each app has been on screen since [dayStart].
 * Feed it events in time order; events before [dayStart] only tell it what was already open.
 */
class UsageTracker(private val dayStart: Long) {

    private class Session(val start: Long) {
        val screens = mutableSetOf<String>()
    }

    private val open = mutableMapOf<String, Session>()
    private val finished = mutableMapOf<String, Long>()

    val foreground: Set<String> get() = open.keys.toSet()

    fun add(event: UsageEvent) {
        when (event.type) {
            UsageEventType.RESUMED ->
                open.getOrPut(event.packageName) { Session(event.time) }.screens.add(event.className)

            UsageEventType.PAUSED -> {
                val session = open[event.packageName] ?: return
                session.screens.remove(event.className)
                if (session.screens.isEmpty()) close(event.packageName, event.time)
            }

            UsageEventType.SCREEN_OFF, UsageEventType.SHUTDOWN ->
                open.keys.toList().forEach { close(it, event.time) }

            // Anything still open here was cut off without a shutdown event: its end is unknown.
            UsageEventType.STARTUP -> open.clear()
        }
    }

    fun usedMillis(now: Long): Map<String, Long> {
        val totals = finished.toMutableMap()
        open.forEach { (name, session) ->
            totals[name] = (totals[name] ?: 0) + span(session.start, now)
        }
        return totals
    }

    private fun close(packageName: String, time: Long) {
        val session = open.remove(packageName) ?: return
        finished[packageName] = (finished[packageName] ?: 0) + span(session.start, time)
    }

    private fun span(start: Long, end: Long): Long = (end - maxOf(start, dayStart)).coerceAtLeast(0)
}
