package com.example.postopeprom.domain

import com.example.postopeprom.data.local.entity.PromResponseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SubmittedPromReviewFormatterTest {

    @Test
    fun `24h includes qor total and skips unanswered bowel gas`() {
        val review = SubmittedPromReviewFormatter.build(
            targetHour = 24,
            submittedAtEpochMs = 1_704_067_202_000L,
            response = sample(
                vomitingAnswered = true,
                vomitingCount = 0,
                bowelGasAnswered = false,
                qor = List(15) { 10 }
            ),
            nowEpochMs = 1_704_067_202_000L
        )
        assertEquals("수술 후 24시간", review.title)
        assertEquals("안정 시 통증", review.lines[0].label)
        assertEquals("2", review.lines[0].value)
        assertEquals("없었어요", review.lines.first { it.label == "구토" }.value)
        assertTrue(review.lines.none { it.label == "장내 가스 배출" })
        assertEquals("150 / 150", review.qorTotal)
        assertEquals(15, review.qorLines.size)
        assertTrue(review.qorLines[0].label.startsWith("1."))
        assertEquals("10", review.qorLines[0].value)
    }

    @Test
    fun `4h omits qor and formats vomit count`() {
        val review = SubmittedPromReviewFormatter.build(
            targetHour = 4,
            submittedAtEpochMs = 0L,
            response = sample(
                vomitingAnswered = true,
                vomitingCount = 3,
                bowelGasAnswered = true,
                bowelGasPassed = true,
                qor = List(15) { null }
            ),
            nowEpochMs = 1_704_067_202_000L
        )
        assertEquals("수술 후 4시간", review.title)
        assertEquals("제출 시각 없음", review.submittedAtLabel)
        assertEquals("있었어요 · 3번 이상", review.lines.first { it.label == "구토" }.value)
        assertEquals("되었어요", review.lines.first { it.label == "장내 가스 배출" }.value)
        assertEquals(null, review.qorTotal)
        assertTrue(review.qorLines.isEmpty())
    }

    @Test
    fun `preop review lists device use first`() {
        val review = SubmittedPromReviewFormatter.build(
            targetHour = 0,
            submittedAtEpochMs = 1_704_067_202_000L,
            response = sample(
                vomitingAnswered = true,
                vomitingCount = 0,
                bowelGasAnswered = false,
                qor = List(15) { 9 },
                deviceUseFrequency = "sometimes"
            ),
            nowEpochMs = 1_704_067_202_000L
        )
        assertEquals("수술 전 baseline", review.title)
        assertEquals("스마트폰·태블릿 사용", review.lines[0].label)
        assertEquals("가끔 사용함", review.lines[0].value)
        assertEquals("안정 시 통증", review.lines[1].label)
    }

    private fun sample(
        vomitingAnswered: Boolean,
        vomitingCount: Int?,
        bowelGasAnswered: Boolean,
        bowelGasPassed: Boolean = false,
        qor: List<Int?>,
        deviceUseFrequency: String? = null
    ): PromResponseEntity =
        PromResponseEntity(
            assessmentId = "A1",
            painRestNrs = 2,
            painMovementNrs = 4,
            nauseaScore = 1,
            vomitingCount = vomitingCount,
            vomitingAnswered = vomitingAnswered,
            bowelGasPassed = bowelGasPassed,
            bowelGasAnswered = bowelGasAnswered,
            dizzinessScore = 0,
            sedationScore = 1,
            freeText = null,
            submittedAtEpochMs = 1_704_067_202_000L,
            qor15Breathing = qor[0],
            qor15Eating = qor[1],
            qor15Resting = qor[2],
            qor15Sleeping = qor[3],
            qor15Hygiene = qor[4],
            qor15Communication = qor[5],
            qor15Support = qor[6],
            qor15Work = qor[7],
            qor15EmotionControl = qor[8],
            qor15Happiness = qor[9],
            qor15ModeratePain = qor[10],
            qor15SeverePain = qor[11],
            qor15NauseaVomiting = qor[12],
            qor15Anxiety = qor[13],
            qor15Sadness = qor[14],
            deviceUseFrequency = deviceUseFrequency
        )
}
