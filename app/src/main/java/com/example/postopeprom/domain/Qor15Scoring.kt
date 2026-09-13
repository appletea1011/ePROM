package com.example.postopeprom.domain

import com.example.postopeprom.data.local.entity.PromResponseEntity

/**
 * QoR-15K 채점.
 * 앱은 2부(11–15)를 UI에서 이미 뒤집어 저장합니다(높을수록 좋음, 0–10).
 * 총점은 15문항 단순 합(0–150)이며, 분석 시 2부를 다시 뒤집으면 안 됩니다.
 */
object Qor15Scoring {
    const val PART2_STORED_AS = "already_reversed_higher_better"

    fun items(response: PromResponseEntity): List<Int?> = listOf(
        response.qor15Breathing,
        response.qor15Eating,
        response.qor15Resting,
        response.qor15Sleeping,
        response.qor15Hygiene,
        response.qor15Communication,
        response.qor15Support,
        response.qor15Work,
        response.qor15EmotionControl,
        response.qor15Happiness,
        response.qor15ModeratePain,
        response.qor15SeverePain,
        response.qor15NauseaVomiting,
        response.qor15Anxiety,
        response.qor15Sadness
    )

    fun total(response: PromResponseEntity): Int? = total(items(response))

    fun total(scores: List<Int?>): Int? {
        if (scores.size != 15 || scores.any { it == null }) return null
        return scores.sumOf { it!!.coerceIn(0, 10) }
    }
}
