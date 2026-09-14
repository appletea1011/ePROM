package com.example.postopeprom.domain

enum class NotificationLifecycleType(val code: String) {
    Intended("intended"),
    Scheduled("scheduled"),
    Fired("fired"),
    PostedShown("posted_shown"),
    DndPreShift("dnd_pre_shift"),
    DndPreDrop("dnd_pre_drop"),
    ReceiverDndSuppression("receiver_dnd_suppression"),
    ReceiverDndReschedule("receiver_dnd_reschedule"),
    WindowExpiredDrop("window_expired_drop"),
    PermissionUnavailable("notification_permission_unavailable"),
    ExactAlarmUnavailable("exact_alarm_unavailable"),
    CancelledAfterCompletion("cancelled_after_completion"),
    Other("other");

    companion object {
        fun fromCode(code: String?): NotificationLifecycleType? =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }

        fun fromLegacyStatus(status: String?): NotificationLifecycleType? = when (status) {
            "shown" -> PostedShown
            "suppressed_by_dnd" -> ReceiverDndReschedule
            "suppressed_dropped" -> ReceiverDndSuppression
            "dropped_expired" -> WindowExpiredDrop
            "slot_selected" -> Other
            else -> fromCode(status)
        }

        fun isPostedOrShown(code: String?): Boolean {
            val type = fromCode(code) ?: fromLegacyStatus(code)
            return type == PostedShown
        }
    }
}

data class NotificationLifecycleRecord(
    val eventId: String,
    val studyId: String,
    val assessmentId: String,
    val targetHour: Int?,
    val eventType: String,
    val intendedTimestampEpochMs: Long?,
    val osScheduledTimestampEpochMs: Long?,
    val actualFiredOrPostedEpochMs: Long?,
    val eventRecordedEpochMs: Long,
    val suppressed: Boolean,
    val suppressionReason: String?,
    val rescheduledDestinationEpochMs: Long?,
    val sourceEventId: String?,
    val dndPolicyEventId: String?,
    val appVersion: String?,
    val reminderConfigurationRef: String?
)

object NotificationEventCounts {
    fun scheduled(events: List<NotificationLifecycleRecord>): Int =
        events.count { it.eventType == NotificationLifecycleType.Scheduled.code }

    fun postedOrShown(events: List<NotificationLifecycleRecord>): Int =
        events.count { NotificationLifecycleType.isPostedOrShown(it.eventType) }

    fun suppressed(events: List<NotificationLifecycleRecord>): Int =
        events.count { it.suppressed }
}
