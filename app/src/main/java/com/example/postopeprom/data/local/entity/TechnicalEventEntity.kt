package com.example.postopeprom.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "technical_events",
    indices = [Index(value = ["study_id"])]
)
data class TechnicalEventEntity(
    @PrimaryKey
    @ColumnInfo(name = "event_id")
    val eventId: String,
    @ColumnInfo(name = "study_id")
    val studyId: String?,
    @ColumnInfo(name = "device_id")
    val deviceId: String?,
    @ColumnInfo(name = "event_datetime_epoch_ms")
    val eventDatetimeEpochMs: Long,
    @ColumnInfo(name = "affected_function")
    val affectedFunction: String? = null,
    @ColumnInfo(name = "affected_assessment_id")
    val affectedAssessmentId: String? = null,
    @ColumnInfo(name = "type")
    val type: String,
    @ColumnInfo(name = "resolved")
    val resolved: Boolean? = null,
    @ColumnInfo(name = "restoration_or_replacement")
    val restorationOrReplacement: String? = null,
    @ColumnInfo(name = "permanent_data_loss")
    val permanentDataLoss: Boolean = false,
    @ColumnInfo(name = "primary_outcome_impact")
    val primaryOutcomeImpact: Boolean? = null,
    @ColumnInfo(name = "app_version")
    val appVersion: String? = null,
    @ColumnInfo(name = "configuration_ref")
    val configurationRef: String? = null,
    @ColumnInfo(name = "material_change")
    val materialChange: Boolean = false
)
