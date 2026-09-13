package com.example.postopeprom.data.local

import androidx.room.TypeConverter
import com.example.postopeprom.data.model.AssessmentStatus

class Converters {
    @TypeConverter
    fun toStatus(value: String): AssessmentStatus = AssessmentStatus.valueOf(value)

    @TypeConverter
    fun fromStatus(status: AssessmentStatus): String = status.name
}
