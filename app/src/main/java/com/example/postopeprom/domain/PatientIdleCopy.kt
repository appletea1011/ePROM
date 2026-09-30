package com.example.postopeprom.domain

/** 연결된 환자가 없을 때 환자 화면 안내. */
object PatientIdleCopy {
    data class Copy(val title: String, val body: String)

    /**
     * @param sessionJustFinished 마지막 설문 제출·마지막 창 종료로 방금 연결이 풀림(직원이 PIN으로 돌려받기 전).
     *   이때는 직원용 안내 대신 종료 인사만 보입니다(2026-09-29 WP-3 문구 확정).
     */
    fun forUnlocked(sessionJustFinished: Boolean, waitingHandoffCount: Int): Copy = when {
        sessionJustFinished -> Copy(
            title = "설문이 모두 끝났습니다",
            body = "참여해 주셔서 감사합니다."
        )
        waitingHandoffCount > 0 -> Copy(
            title = "의료진 보관 중",
            body = "수술전 설문을 마친 환자가 ${waitingHandoffCount}명 있습니다. " +
                "직원 홈 → 수술 종료 · 전달에서 종료 시각을 넣은 뒤 해당 환자에게 넘기세요."
        )
        else -> Copy(
            title = "아직 준비 중이에요",
            body = "의료진이 이 기기에서 먼저 환자 정보를 등록하면 이어서 작성할 수 있어요."
        )
    }
}
