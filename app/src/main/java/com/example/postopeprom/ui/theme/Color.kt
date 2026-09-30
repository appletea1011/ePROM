package com.example.postopeprom.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * 서울대학교병원 공식 색상 활용 가이드(https://www.snuh.org/content/M005005002.do)의
 * SNUH Blue(Pantone 2748C), SNUH Sky Blue(Pantone 284C)를 UI 토큰으로 옮긴 값입니다.
 * 워드마크·방패 심벌은 사용하지 않습니다.
 */
object HospitalBrand {
    /** SNUH Blue · Pantone 2748C */
    val Blue = Color(0xFF001871)
    val BlueDeep = Blue

    /** SNUH Sky Blue · Pantone 284C */
    val Sky = Color(0xFF6CACE4)
    val Teal = Sky
    val CyanBright = Sky

    /** Gradient Color Ver. 왼쪽 앵커(C50 M10)에 가까운 옅은 하늘색 */
    val SkyPale = Color(0xFFB3D9F2)

    val SurfaceCanvas = Color(0xFFE8F3FB)
    val SurfaceCard = Color(0xFFFFFFFF)
    val OutlineSoft = Color(0xFF9EC4E4)

    /** 누를 수 있는 칸·입력칸 테두리. 흰 카드 3.58:1, 바탕 3.18:1 (WCAG 1.4.11 3:1). */
    val OutlineControl = Color(0xFF5E8BB8)
    val TextMuted = Color(0xFF2C3E5A)
    val SuccessContainer = Color(0xFFE7F3EC)
    val SuccessOnContainer = Color(0xFF0F3D24)

    /** 설문 문항 사이 구분선. 병동·외래 설문이 같은 값을 씁니다. */
    val QuestionDivider = Blue.copy(alpha = 0.38f)
}
