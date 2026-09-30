package com.example.postopeprom.domain

/**
 * 방해금지 시간 입력용 24시각 압축 표기 (시·분 순서, 네 자리 권장).
 * 예: 1530 → 15시 30분, 0600 → 6시 0분.
 */
object DndTimeFormat {

    /**
     * 압축 문자열을 하루 기준 분(0~1439)으로 변환.
     * - 4자리 이상: 앞 네 자리만 HHmm
     * - 3자리: H + mm (예: 930 → 09:30)
     * - 1~2자리: 시만, 분은 0 (예: 22 → 22:00)
     */
    fun parseCompactToMinuteOfDay(input: String): Int? {
        val d = input.filter { it.isDigit() }
        if (d.isEmpty()) return null
        val (h, m) = when {
            d.length <= 2 -> {
                val hours = d.toInt()
                if (hours !in 0..23) return null
                hours to 0
            }
            d.length == 3 -> {
                val hours = d[0].digitToInt()
                val mins = d.substring(1).toInt()
                if (hours !in 0..23 || mins !in 0..59) return null
                hours to mins
            }
            else -> {
                val chunk = d.take(4)
                val hours = chunk.substring(0, 2).toInt()
                val mins = chunk.substring(2, 4).toInt()
                if (hours !in 0..23 || mins !in 0..59) return null
                hours to mins
            }
        }
        return h * 60 + m
    }

    fun minuteOfDayToCompact(minuteOfDay: Int): String {
        val clamped = minuteOfDay.coerceIn(0, 1439)
        val h = clamped / 60
        val m = clamped % 60
        return "%02d%02d".format(h, m)
    }

    /** 10분 단위 시각 선택기에 넣을 HHmm. 예전에 숫자로 넣은 값은 가장 가까운 10분 칸으로 맞춥니다(WP-5). */
    fun minuteOfDayToPickerHhmm(minuteOfDay: Int): String =
        SurgeryEndDateTime.snapHhmmToTenMinuteStep(minuteOfDayToCompact(minuteOfDay))

    /** 화면 표시용 "HH:mm" (예: 1380 → "23:00") */
    fun minuteOfDayToDisplay(minuteOfDay: Int): String {
        val clamped = minuteOfDay.coerceIn(0, 1439)
        val h = clamped / 60
        val m = clamped % 60
        return "%02d:%02d".format(h, m)
    }
}
