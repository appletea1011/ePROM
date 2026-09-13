package com.example.postopeprom.ui.layout

/**
 * 설문 작성 중에는 바깥 `verticalScroll`을 끕니다.
 * 환자 문항은 페이지로 나눠 안쪽 스크롤 없이 배치합니다.
 */
object PromFormLayout {
    fun lockOuterScroll(hostIsSurveyStep: Boolean, fillingSurvey: Boolean): Boolean =
        hostIsSurveyStep && fillingSurvey
}
