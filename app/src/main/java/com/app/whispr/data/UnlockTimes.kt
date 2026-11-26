package com.app.whispr.data

/** Storage format for timed unlocks: each entry is "key|untilMillis" in a string set. */
object UnlockTimes {
    private const val SEPARATOR = '|'

    fun decode(entries: Set<String>): Map<String, Long> = entries.mapNotNull { entry ->
        val cut = entry.lastIndexOf(SEPARATOR)
        if (cut < 0) return@mapNotNull null
        val key = entry.substring(0, cut)
        val until = entry.substring(cut + 1).toLongOrNull() ?: return@mapNotNull null
        key.takeIf { it.isNotBlank() }?.let { it to until }
    }.toMap()

    fun encode(times: Map<String, Long>): Set<String> = times.map { (key, until) -> "$key$SEPARATOR$until" }.toSet()

    fun active(times: Map<String, Long>, now: Long): Set<String> = times.filterValues { it > now }.keys

    /** Hours from Remote Config -> milliseconds; null (not set) means 1 hour, 0 or less means no limit. */
    fun durationMs(hours: Int?): Long = when {
        hours == null -> 60 * 60 * 1000L
        hours <= 0 -> 0L
        else -> hours * 60 * 60 * 1000L
    }
}
