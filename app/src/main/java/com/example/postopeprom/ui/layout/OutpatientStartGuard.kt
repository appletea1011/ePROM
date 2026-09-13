package com.example.postopeprom.ui.layout

/**
 * 외래 설문 시작을 연속으로 누를 때 방문을 두 번 만들지 않기 위한 가드입니다.
 */
object OutpatientStartGuard {
    fun shouldIgnoreStart(
        requestedRegistration: String,
        preparing: Boolean,
        prepareJobActive: Boolean,
        visitId: String?,
        submitted: Boolean,
        currentRegistration: String
    ): Boolean {
        val requested = requestedRegistration.trim()
        if (requested.isEmpty()) return true
        if (preparing) return true
        if (prepareJobActive) return true
        return !visitId.isNullOrBlank() &&
            !submitted &&
            currentRegistration.trim() == requested
    }
}
