package com.example.postopeprom.domain

import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.data.model.AppConstants

/** 최종 제출 직전에 persistence 계층에서 다시 보는 필수 문항. */
object PromFinalization {
    fun isComplete(
        response: PromResponseEntity,
        targetHour: Int,
        askBowelGas: Boolean,
        includeQor15: Boolean = AppConstants.includesQor15(targetHour)
    ): Boolean {
        val missing = PromFormIncomplete.all(
            painRest = response.painRestNrs,
            painMovement = response.painMovementNrs,
            nausea = response.nauseaScore,
            drowsiness = response.sedationScore,
            dizziness = response.dizzinessScore,
            hadVomit = if (response.vomitingAnswered) response.vomitingCount != null else null,
            showBowelGasQuestion = askBowelGas,
            bowelGasPassed = if (response.bowelGasAnswered) response.bowelGasPassed else null,
            includeQor15 = includeQor15,
            qor15Scores = Qor15Scoring.items(response)
        )
        return missing.isEmpty()
    }
}
