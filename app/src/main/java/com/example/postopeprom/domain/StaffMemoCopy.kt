package com.example.postopeprom.domain

/** 연구진 메모와 환자 구두의견. 환자에게 자유기술 질문을 추가로 묻지 않습니다. */
object StaffMemoCopy {
    const val STAFF_NOTE_TITLE = "연구진 특이사항"
    const val STAFF_NOTE_FIELD = "시행상황·운영 메모"
    const val STAFF_NOTE_HINT = "성명, 등록번호, 병실은 적지 않습니다."

    const val PATIENT_COMMENT_TITLE = "환자 구두의견"
    const val PATIENT_COMMENT_FIELD = "환자 구두의견(선택, 연구진 대리입력)"
    const val PATIENT_COMMENT_HINT =
        "환자가 말한 앱 사용 경험만 옮깁니다. 성명, 등록번호, 병실은 적지 않습니다. 사용성 점수에 포함하지 않습니다."
    const val PATIENT_COMMENT_SAVE = "환자 구두의견 저장"
}
