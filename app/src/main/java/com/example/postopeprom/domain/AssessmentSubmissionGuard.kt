package com.example.postopeprom.domain

import com.example.postopeprom.data.local.entity.AssessmentEntity

/** 제출·응답이 있는 평가는 일정 동기화·삭제 대상에서 보호합니다. */
object AssessmentSubmissionGuard {
    fun isProtected(
        assessment: AssessmentEntity,
        @Suppress("UNUSED_PARAMETER") hasPromResponse: Boolean
    ): Boolean =
        assessment.patientFinalized ||
            assessment.actualTimeEpochMs != null ||
            assessment.firstSubmittedAtEpochMs != null
            // 초안(hasPromResponse)만으로는 일정 재계산을 막지 않습니다.
}
