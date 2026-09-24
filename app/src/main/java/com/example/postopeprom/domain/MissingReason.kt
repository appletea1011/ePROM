package com.example.postopeprom.domain

/**
 * 창이 지났는데 설문을 받지 못한 이유. 종이 팔의 「못 받음」과 같은 분모로 씁니다.
 *
 * - [REFUSED]: 환자가 「이번 설문만 거부」로 자동 기록
 * - [QUIET_HOURS]: 예전 50% 겹침 코드. 신규 부여·내보내기 없음. 읽기만 함
 * - [DISCHARGED] / [OTHER]: 연구진이 관리자 화면에서 사후 입력
 */
enum class MissingReason(val code: String, val labelKo: String) {
    REFUSED("refused", "거절"),
    QUIET_HOURS("quiet_hours", "방해금지"),
    DISCHARGED("discharged", "퇴원"),
    OTHER("other", "기타");

    companion object {
        /** 관리자가 고를 수 있는 사후 입력. 거절은 환자 버튼, 방해금지는 예전 코드라 목록에 넣지 않습니다. */
        val staffEntered: List<MissingReason> = listOf(DISCHARGED, OTHER)

        fun fromCode(code: String?): MissingReason? {
            if (code.isNullOrBlank()) return null
            entries.firstOrNull { it.code == code }?.let { return it }
            return when (code) {
                "asleep", "dnd" -> QUIET_HOURS
                "procedure", "too_unwell" -> OTHER
                else -> null
            }
        }

        fun canonicalCode(code: String?): String? = fromCode(code)?.code
    }
}
