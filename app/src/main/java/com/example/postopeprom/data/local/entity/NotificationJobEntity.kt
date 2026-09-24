package com.example.postopeprom.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * 알람 이벤트 로그(append-only).
 * - `scheduled_at_epoch_ms`: 예약(의도)된 트리거 시각. 슬롯 선택 이벤트는 선택한 알람 시각.
 * - `fired_at_epoch_ms`: 이벤트가 실제 발생한 시각(발화·선택 시각).
 */
@Entity(tableName = "notification_jobs")
data class NotificationJobEntity(
    @PrimaryKey
    @ColumnInfo(name = "job_id")
    val jobId: String,
    @ColumnInfo(name = "assessment_id")
    val assessmentId: String,
    @ColumnInfo(name = "scheduled_at_epoch_ms")
    val scheduledAtEpochMs: Long,
    @ColumnInfo(name = "fired_at_epoch_ms")
    val firedAtEpochMs: Long? = null,
    @ColumnInfo(name = "status")
    val status: String,
    @ColumnInfo(name = "study_id")
    val studyId: String? = null,
    @ColumnInfo(name = "target_hour")
    val targetHour: Int? = null,
    @ColumnInfo(name = "event_type")
    val eventType: String? = null,
    @ColumnInfo(name = "intended_timestamp_epoch_ms")
    val intendedTimestampEpochMs: Long? = null,
    @ColumnInfo(name = "os_scheduled_timestamp_epoch_ms")
    val osScheduledTimestampEpochMs: Long? = null,
    @ColumnInfo(name = "actual_posted_timestamp_epoch_ms")
    val actualPostedTimestampEpochMs: Long? = null,
    @ColumnInfo(name = "event_recorded_timestamp_epoch_ms")
    val eventRecordedTimestampEpochMs: Long? = null,
    @ColumnInfo(name = "suppressed")
    val suppressed: Boolean? = null,
    @ColumnInfo(name = "suppression_reason")
    val suppressionReason: String? = null,
    @ColumnInfo(name = "rescheduled_destination_epoch_ms")
    val rescheduledDestinationEpochMs: Long? = null,
    @ColumnInfo(name = "source_event_id")
    val sourceEventId: String? = null,
    @ColumnInfo(name = "dnd_policy_event_id")
    val dndPolicyEventId: String? = null,
    @ColumnInfo(name = "dnd_enabled_snapshot")
    val dndEnabledSnapshot: Boolean? = null,
    @ColumnInfo(name = "dnd_start_snapshot")
    val dndStartSnapshot: Int? = null,
    @ColumnInfo(name = "dnd_end_snapshot")
    val dndEndSnapshot: Int? = null,
    @ColumnInfo(name = "window_start_epoch_ms")
    val windowStartEpochMs: Long? = null,
    @ColumnInfo(name = "window_end_epoch_ms")
    val windowEndEpochMs: Long? = null,
    @ColumnInfo(name = "app_version")
    val appVersion: String? = null,
    @ColumnInfo(name = "reminder_configuration_ref")
    val reminderConfigurationRef: String? = null
) {
    companion object {
        /** 환자가 대기 화면에서 첫 알림 시각(슬롯)을 선택 */
        const val STATUS_SLOT_SELECTED = "slot_selected"
        /** 알람이 실제로 울림(알림+사운드 표시) */
        const val STATUS_SHOWN = "shown"
        /** 방해금지 시간으로 억제, 종료 시각으로 재예약됨 */
        const val STATUS_SUPPRESSED_BY_DND = "suppressed_by_dnd"
        /** 방해금지 시간으로 억제됐고 종료가 입력 창 밖이라 종료 */
        const val STATUS_SUPPRESSED_DROPPED = "suppressed_dropped"
        /** 입력 창 종료 후 발화해 무시됨 */
        const val STATUS_DROPPED_EXPIRED = "dropped_expired"
        const val STATUS_DELIVERY_FAILED = "delivery_failed"
    }
}
