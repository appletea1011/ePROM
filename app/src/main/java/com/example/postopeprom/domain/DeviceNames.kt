package com.example.postopeprom.domain

/**
 * 기기 이름은 직접 입력하지 않고 목록에서 고릅니다(2026-11-09).
 * 직접 입력하던 때 태블릿마다 이름이 제각각(빈 칸·UGIS2·UGI3)이라 보낸 파일을 모으기 어려웠습니다.
 * 한 번 고르면 잠기고, 바꿀 때만 관리자 PIN을 다시 받습니다. 보내기 폴더·파일 이름과 파일 안 device_label 칸에 들어갑니다.
 */
object DeviceNames {
    val CHOICES: List<String> = (1..6).map { "패드$it" }

    /** 목록에서 고른 이름인지. 빈 칸이나 예전에 직접 입력한 이름이면 false. */
    fun isChosen(label: String): Boolean = label.trim() in CHOICES

    /** 이미 고른 이름을 다른 이름으로 바꾸는 경우에만 PIN이 필요합니다. 처음 고를 때(빈 칸·예전 이름)는 필요 없습니다. */
    fun needsPinToChange(current: String, next: String): Boolean =
        isChosen(current) && current.trim() != next.trim()
}
