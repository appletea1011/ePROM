package com.example.postopeprom.domain

import com.example.postopeprom.data.local.entity.PromResponseEntity
import com.example.postopeprom.data.model.AppConstants

data class SubmittedPromReviewLine(
    val label: String,
    val value: String
)

/** 직원「연결된 환자」에서 제출된 시점 응답을 읽기 전용으로 보여 주기 위한 요약. */
data class SubmittedPromReview(
    val title: String,
    val submittedAtLabel: String,
    val lines: List<SubmittedPromReviewLine>,
    val qorTotal: String? = null,
    val qorLines: List<SubmittedPromReviewLine> = emptyList()
)

object SubmittedPromReviewFormatter {
    fun build(
        targetHour: Int,
        submittedAtEpochMs: Long?,
        response: PromResponseEntity,
        nowEpochMs: Long
    ): SubmittedPromReview {
        val submittedAtLabel =
            if (submittedAtEpochMs != null && submittedAtEpochMs > 0L) {
                KoreanRelativeDateTime.formatDateTime(submittedAtEpochMs, nowEpochMs)
            } else {
                "제출 시각 없음"
            }
        val lines = buildList {
            if (targetHour == AppConstants.PREOP_BASELINE_TARGET_HOUR) {
                add(
                    SubmittedPromReviewLine(
                        DeviceUseFrequency.REVIEW_LABEL,
                        DeviceUseFrequency.fromCode(response.deviceUseFrequency)?.labelKo ?: "없음"
                    )
                )
            }
            add(SubmittedPromReviewLine("안정 시 통증", nrs(response.painRestNrs)))
            add(SubmittedPromReviewLine("활동 시 통증", nrs(response.painMovementNrs)))
            add(SubmittedPromReviewLine("메스꺼움", nrs(response.nauseaScore)))
            add(SubmittedPromReviewLine("졸림", nrs(response.sedationScore)))
            add(SubmittedPromReviewLine("어지러움", nrs(response.dizzinessScore)))
            add(SubmittedPromReviewLine("구토", vomitLabel(response)))
            if (response.bowelGasAnswered) {
                add(
                    SubmittedPromReviewLine(
                        "장내 가스 배출",
                        if (response.bowelGasPassed) "되었어요" else "아직 안 됐어요"
                    )
                )
            }
            val note = response.freeText?.trim().orEmpty()
            if (note.isNotEmpty()) {
                add(SubmittedPromReviewLine("메모", note))
            }
        }
        val qorItems = Qor15Scoring.items(response)
        // 32h·56h에 24h·48h QoR-15K를 보충했으면 답이 있으므로 보여 줍니다.
        val includeQor = AppConstants.includesQor15(targetHour) ||
            (AppConstants.qorMakeupSourceHour(targetHour) != null && qorItems.any { it != null })
        val qorLines = if (includeQor) {
            Qor15Prompts.ALL.mapIndexed { index, prompt ->
                SubmittedPromReviewLine(
                    label = "${prompt.number}. ${prompt.text}",
                    value = nrs(qorItems.getOrNull(index))
                )
            }
        } else {
            emptyList()
        }
        val qorTotal = if (includeQor) {
            Qor15Scoring.total(response)?.let { "$it / 150" }
        } else {
            null
        }
        return SubmittedPromReview(
            title = AppConstants.timepointLabel(targetHour),
            submittedAtLabel = submittedAtLabel,
            lines = lines,
            qorTotal = qorTotal,
            qorLines = qorLines
        )
    }

    private fun nrs(value: Int?): String = value?.toString() ?: "없음"

    private fun vomitLabel(response: PromResponseEntity): String {
        if (!response.vomitingAnswered) return "없음"
        val count = response.vomitingCount ?: 0
        return when {
            count <= 0 -> "없었어요"
            count >= 3 -> "있었어요 · 3번 이상"
            else -> "있었어요 · ${count}번"
        }
    }
}
