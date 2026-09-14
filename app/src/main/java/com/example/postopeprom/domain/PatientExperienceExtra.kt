package com.example.postopeprom.domain

enum class PatientExperienceCompletionStatus(val code: String) {
    Completed("completed"),
    NotCompleted("not_completed");

    companion object {
        fun fromCode(code: String?): PatientExperienceCompletionStatus? =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
    }
}

enum class PatientExperienceAdminContext(val code: String) {
    PlannedCompletion("planned_completion"),
    Discontinuation("discontinuation");

    companion object {
        fun fromCode(code: String?): PatientExperienceAdminContext? =
            entries.firstOrNull { it.code.equals(code?.trim(), ignoreCase = true) }
    }
}

object PatientExperienceExtra {
    const val COMMENT_COLUMN = "patient_experience_comment"
    const val INSTRUMENT_VERSION = StudyProtocol.PATIENT_EXPERIENCE_INSTRUMENT_VERSION
}
