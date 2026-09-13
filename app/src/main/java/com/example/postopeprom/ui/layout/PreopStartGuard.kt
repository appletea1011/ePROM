package com.example.postopeprom.ui.layout

/**
 * 「수술전 설문 시작」을 병동에서 연속으로 누를 때
 * 준비 코루틴을 두 번 띄우지 않기 위한 가드입니다.
 */
object PreopStartGuard {
    fun shouldIgnoreStart(
        requestedRegistration: String,
        preparing: Boolean,
        prepareJobActive: Boolean,
        assessmentId: String?,
        submitted: Boolean,
        declined: Boolean,
        currentRegistration: String
    ): Boolean {
        val requested = requestedRegistration.trim()
        if (requested.isEmpty()) return true
        if (preparing && prepareJobActive) return true
        return !assessmentId.isNullOrBlank() &&
            !submitted &&
            !declined &&
            currentRegistration.trim() == requested
    }
}
