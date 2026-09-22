package com.example.postopeprom.domain

/**
 * 최초 DND 설정 이후의 실제 변경을 30분 rolling gap으로 묶은 episode 수.
 * 최초 설정과, 직전 유효값과 같은 재저장은 세지 않습니다.
 */
object DndChangeEpisodes {
    const val GAP_MS: Long = 30L * 60L * 1000L

    data class Snapshot(
        val enabled: Boolean,
        val startMinuteOfDay: Int,
        val endMinuteOfDay: Int
    )

    data class Event(
        val atEpochMs: Long,
        val enabled: Boolean?,
        val startMinuteOfDay: Int?,
        val endMinuteOfDay: Int?,
        val initial: Boolean
    )

    fun count(initial: Snapshot?, events: List<Event>): Int {
        var effective = initial
        var episodes = 0
        var lastRealChangeAt: Long? = null
        for (event in events.sortedBy { it.atEpochMs }) {
            val enabled = event.enabled ?: effective?.enabled
            val start = event.startMinuteOfDay ?: effective?.startMinuteOfDay
            val end = event.endMinuteOfDay ?: effective?.endMinuteOfDay
            if (enabled == null || start == null || end == null) continue
            val next = Snapshot(enabled, start, end)
            if (event.initial) {
                effective = next
                continue
            }
            if (effective == next) continue
            val previous = lastRealChangeAt
            if (previous == null || event.atEpochMs - previous > GAP_MS) {
                episodes += 1
            }
            lastRealChangeAt = event.atEpochMs
            effective = next
        }
        return episodes
    }
}
