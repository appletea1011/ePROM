package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StaffGuideTest {

    @Test
    fun `three guides are listed in ward outpatient device order`() {
        assertEquals(
            listOf(StaffGuideId.Ward, StaffGuideId.Outpatient, StaffGuideId.DeviceData),
            StaffGuides.all.map { it.id }
        )
    }

    @Test
    fun `each guide has screens to visit and coach mark targets`() {
        StaffGuides.all.forEach { guide ->
            assertTrue(guide.title.isNotBlank())
            assertTrue(guide.summary.isNotBlank())
            assertTrue(guide.steps.size >= 3)
            guide.steps.forEach { step ->
                assertTrue(step.title.isNotBlank())
                assertTrue(step.body.isNotBlank())
            }
            assertTrue(guide.summary.contains("${guide.steps.size}단계"))
            val destinations = guide.steps.map { it.destination }.toSet()
            assertTrue(destinations.size >= 2)
        }
    }

    @Test
    fun `steps are numbered from one in reading order`() {
        StaffGuides.all.forEach { guide ->
            guide.steps.forEachIndexed { index, step ->
                assertTrue(step.title.startsWith("${index + 1}. "))
            }
        }
    }

    @Test
    fun `ward guide covers enroll handoff kiosk and release`() {
        val steps = StaffGuides.byId(StaffGuideId.Ward).steps
        val text = steps.joinToString("\n") { "${it.title}\n${it.body}" }
        assertTrue(text.contains("등록하고 설명으로"))
        assertTrue(text.contains("해당없음"))
        assertTrue(text.contains("수술전 설문 시작"))
        assertTrue(text.contains("수술전 설문을 시행한 태블릿"))
        assertTrue(text.contains("활성화하고 이 환자에게 전달"))
        assertTrue(text.contains("SNUBH ePROM"))
        assertTrue(text.contains("제출 확인과 방해금지"))
        assertTrue(text.contains("수술 종료 시각 변경"))
        assertTrue(text.contains("연구 중단"))
        assertTrue(text.contains("환자가 거부하면"))
        val dests = steps.map { it.destination }
        assertTrue(
            dests.indexOf(StaffTourDestination.InspectPreviewAlarm) <
                dests.indexOf(StaffTourDestination.InspectPreviewSurvey)
        )
        assertFalse(text.contains("아직 수술 후 알람"))
        // 2026-09-25 병동 종료설문 제거, 2026-09-29 퇴원 경계 확정
        assertFalse(text.contains("9문항"))
        assertTrue(text.contains("외래에서"))
        assertTrue(text.contains("바로 누르세요"))
        val last = steps.last()
        assertEquals(StaffTourDestination.Hub, last.destination)
        assertEquals(StaffTourTarget.HubPatient, last.target)
    }

    @Test
    fun `outpatient guide stays separate from ward enrollment`() {
        val text = StaffGuides.byId(StaffGuideId.Outpatient).steps.joinToString("\n") { it.body }
        assertTrue(text.contains("Study ID"))
        assertTrue(text.contains("통증 조절 만족도(${PainControlSatisfaction.MIN}~${PainControlSatisfaction.MAX})"))
        assertTrue(text.contains("사용성"))
        assertTrue(text.contains("부담"))
        assertFalse(text.contains("설명 중에는 실제로 시작하지 않습니다"))
        assertEquals(3, StaffGuides.byId(StaffGuideId.Outpatient).steps.size)
    }

    @Test
    fun `ward tour walks enroll handoff inspect preview and linked patient`() {
        val destinations = StaffGuides.byId(StaffGuideId.Ward).steps.map { it.destination }
        assertTrue(StaffTourDestination.EnrollRegister in destinations)
        assertTrue(StaffTourDestination.EnrollTeach in destinations)
        assertTrue(StaffTourDestination.Handoff in destinations)
        assertTrue(StaffTourDestination.InspectPreviewSurvey in destinations)
        assertTrue(StaffTourDestination.InspectPreviewAlarm in destinations)
        assertTrue(StaffTourDestination.LinkedPatient in destinations)
    }

    @Test
    fun `device guide covers permissions export and inspect`() {
        val text = StaffGuides.byId(StaffGuideId.DeviceData).steps.joinToString("\n") { it.body }
        assertTrue(text.contains("정확한 알람"))
        assertTrue(text.contains("CSV"))
        assertTrue(text.contains("화면 점검"))
        assertTrue(text.contains("PIN"))
        assertTrue(text.contains("시트"))
        assertTrue(text.contains("환자 화면 순차 점검"))
        assertTrue(text.contains("소리"))
    }
}
