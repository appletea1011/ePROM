package com.example.postopeprom.ui

import androidx.compose.material3.Surface
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.*
import com.example.postopeprom.domain.PatientSurveyPaging
import androidx.compose.ui.test.junit4.createComposeRule
import com.example.postopeprom.domain.StudyDiscontinuationReason
import com.example.postopeprom.ui.staff.StudyDiscontinueFlowContent
import com.example.postopeprom.ui.theme.PostOpTheme
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class StudyDiscontinueFlowTest {
    @get:Rule val compose = createComposeRule()

    private var confirmed: StudyDiscontinuationReason? = null
    private var savedRescueHour: Int? = null
    private var savedScores: List<Int>? = null

    private fun show(rescueHour: Int?) {
        compose.setContent {
            PostOpTheme { Surface {
                StudyDiscontinueFlowContent(
                    uiState = UiState(lockedStudyId = "ePROM-001"),
                    onBackToHub = {}, onRefresh = {},
                    prepareRescue = { _, reply -> reply(rescueHour) },
                    onConfirm = { _, reason, hour, scores ->
                        confirmed = reason
                        savedRescueHour = hour
                        savedScores = scores
                    }
                )
            } }
        }
    }

    /** WP-6: 「활성 대상 해제」로 연결만 푼 환자도 다시 연결하지 않고 여기서 골라 중단합니다. */
    @Test fun unlinked_active_patient_can_be_chosen_and_discontinued() {
        var confirmedStudy: String? = null
        var rescueAskedFor: String? = null
        compose.setContent {
            PostOpTheme { Surface {
                StudyDiscontinueFlowContent(
                    uiState = UiState(
                        relinkCandidates = listOf(RelinkCandidateUi("ePROM-002", "99999999", "오늘 오전 9시"))
                    ),
                    onBackToHub = {}, onRefresh = {},
                    prepareRescue = { sid, reply -> rescueAskedFor = sid; reply(null) },
                    onConfirm = { sid, reason, _, _ -> confirmedStudy = sid; confirmed = reason }
                )
            } }
        }
        compose.onNodeWithText("연결되지 않은 환자 중 중단할 환자를 고르세요.").assertIsDisplayed()
        compose.onNodeWithText("Study ID ePROM-002 · 99999999").performClick()
        compose.onNodeWithText("연구번호  ePROM-002").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("퇴원에 의한 중단").performScrollTo().performClick()
        compose.onNodeWithText("다음").performScrollTo().performClick()
        assertEquals("ePROM-002", rescueAskedFor)
        compose.onNodeWithText("연결되지 않은 환자입니다. 확인을 누르면 해제 시각이 기록되고, 같은 환자에게 다시 연결할 수 없습니다.")
            .performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("연구 중단 확정").performScrollTo().performClick()
        assertEquals("ePROM-002", confirmedStudy)
        assertEquals(StudyDiscontinuationReason.Discharge, confirmed)
    }

    @Test fun no_linked_or_unlinked_patient_says_so() {
        compose.setContent {
            PostOpTheme { Surface {
                StudyDiscontinueFlowContent(
                    uiState = UiState(), onBackToHub = {}, onRefresh = {},
                    prepareRescue = { _, reply -> reply(null) }, onConfirm = { _, _, _, _ -> }
                )
            } }
        }
        compose.onNodeWithText("중단할 수 있는 환자가 없습니다.").assertIsDisplayed()
    }

    @Test fun patient_request_goes_straight_to_confirmation_without_exit_survey() {
        show(null)
        compose.onNodeWithText("환자 요청에 의한 중단").performScrollTo().performClick()
        compose.onNodeWithText("다음").performScrollTo().performClick()
        compose.onNodeWithText("해제 확인").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("환자가 거부함 · 설문 없이 진행").assertDoesNotExist()
        compose.onNodeWithText("중단 설문  작성 완료").assertDoesNotExist()
        compose.onNodeWithText("연구 중단하고 연결 해제").performScrollTo().performClick()
        assertEquals(StudyDiscontinuationReason.PatientRequest, confirmed)
        assertNull(savedRescueHour)
    }

    @Test fun discharge_keeps_optional_uncollected_qor_before_confirmation() {
        show(24)
        compose.onNodeWithText("퇴원에 의한 중단").performScrollTo().performClick()
        compose.onNodeWithText("퇴원 날짜").assertDoesNotExist()
        compose.onNodeWithText("퇴원 시각").assertDoesNotExist()
        compose.onNodeWithText("다음").performScrollTo().performClick()
        compose.onNodeWithText("퇴원 전 QoR-15K (24시간)").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("거부하거나 응답할 수 없음 · 미수집").performScrollTo().performClick()
        compose.onNodeWithText("해제 확인").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("연구 중단하고 연결 해제").performScrollTo().performClick()
        assertEquals(StudyDiscontinuationReason.Discharge, confirmed)
        assertNull(savedRescueHour)
    }

    @Test fun discharge_without_missing_qor_goes_straight_to_confirmation() {
        show(null)
        compose.onNodeWithText("퇴원에 의한 중단").performScrollTo().performClick()
        compose.onNodeWithText("퇴원 날짜").assertDoesNotExist()
        compose.onNodeWithText("퇴원 시각").assertDoesNotExist()
        compose.onNodeWithText("다음").performScrollTo().performClick()
        compose.onNodeWithText("해제 확인").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("거부하거나 응답할 수 없음 · 미수집").assertDoesNotExist()
    }

    @Test fun completed_rescue_reaches_confirmation_with_all_fifteen_answers() {
        show(24)
        compose.onNodeWithText("퇴원에 의한 중단").performScrollTo().performClick()
        compose.onNodeWithText("퇴원 날짜").assertDoesNotExist()
        compose.onNodeWithText("퇴원 시각").assertDoesNotExist()
        compose.onNodeWithText("다음").performScrollTo().performClick()
        repeat(PatientSurveyPaging.qorPageCount()) { page ->
            val sliders = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsActions.SetProgress))
            repeat(PatientSurveyPaging.qorItemIndices(page).count()) { index ->
                sliders[index].performScrollTo().performSemanticsAction(SemanticsActions.SetProgress) { it(6f) }
            }
            val next = if (page == PatientSurveyPaging.qorPageCount() - 1) "다음 · 중단 확인" else "다음"
            compose.onNodeWithText(next).performScrollTo().performClick()
        }
        compose.onNodeWithText("해제 확인").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("연구 중단하고 연결 해제").performScrollTo().performClick()
        assertEquals(StudyDiscontinuationReason.Discharge, confirmed)
        assertEquals(24, savedRescueHour)
        assertEquals(15, savedScores?.size)
    }
}
