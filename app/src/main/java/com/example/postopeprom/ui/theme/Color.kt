package com.example.postopeprom.ui.theme

import androidx.compose.ui.graphics.Color

/**
 * 2026-10-06 디자인 개편 색. 서울대학교병원 공식 색상(SNUH Blue, Pantone 2748C) 계열 남색을 주색으로 쓰고,
 * 바탕·카드·글자·상태 색은 디자인 시안(직원 홈·등록·전달·연결된 환자·환자 대기·설문·알람·상태 정의)에서 옮겼습니다.
 * 워드마크·방패 심벌은 사용하지 않습니다.
 */
object HospitalBrand {
    /** 주 버튼·선택·제목 남색. 시안 #13235A (SNUH Blue 계열). */
    val Blue = Color(0xFF13235A)
    val BlueDeep = Blue

    /** 누르고 있는 동안의 주 버튼. */
    val BluePressed = Color(0xFF0B1640)

    /** 「지금」 시점·작성 중 점·진행 강조 파랑. */
    val Sky = Color(0xFF3B6FE0)
    val Teal = Sky
    val CyanBright = Sky

    /** 선택된 칸 바탕. */
    val SkyPale = Color(0xFFEEF2FB)

    val SurfaceCanvas = Color(0xFFF4F6FA)
    val SurfaceCard = Color(0xFFFFFFFF)

    /** 카드 테두리. */
    val OutlineSoft = Color(0xFFE4E7EE)

    /** 누를 수 있는 칸·입력칸 테두리(숫자 칸, 선택지, 보조 버튼). */
    val OutlineControl = Color(0xFFD6DBE6)

    /** 제목 글자. */
    val TextStrong = Color(0xFF191D2B)

    /** 본문 글자. */
    val TextBody = Color(0xFF3A4256)

    /** 입력칸 이름표. */
    val TextLabel = Color(0xFF535C70)

    /** 보조 글자(설명·단위). */
    val TextMuted = Color(0xFF6B7385)

    /** 비활성 단계·흐린 글자. */
    val TextFaint = Color(0xFFB9C0CF)

    /** 남색 알약(직원 홈 등) 바탕과 글자. */
    val ChipBg = Color(0xFFE6EBF7)
    val ChipText = Color(0xFF24387C)

    /** 회색 알약(문항 번호 등). */
    val NeutralChip = Color(0xFFEEF0F4)

    /** 진행 막대 빈 칸, 아직 오지 않은 시점. */
    val Track = Color(0xFFE4E7EE)

    /** 안내 상자(QoR 2부 안내 등). */
    val InfoBg = Color(0xFFEEF3FD)
    val InfoBorder = Color(0xFFD0DCF7)

    val Danger = Color(0xFFB42318)
    val DangerPressed = Color(0xFF8F1A12)
    val DangerDot = Color(0xFFD92D20)
    val DangerBg = Color(0xFFFDECEB)

    /** 응답하지 않은 문항 칸 바탕. */
    val ErrorFrameBg = Color(0xFFFFF6F5)

    val SuccessContainer = Color(0xFFE7F6EE)
    val SuccessOnContainer = Color(0xFF067647)
    val SuccessDot = Color(0xFF12B76A)
    val SuccessBorder = Color(0xFFABEFC6)

    /** 화면 점검 막대. */
    val InspectBar = Color(0xFF1C2130)
    val InspectChip = Color(0xFFF5C04A)

    /** 설문 문항 사이 구분선. 병동·외래 설문이 같은 값을 씁니다. */
    val QuestionDivider = Color(0xFFE4E7EE)
}
