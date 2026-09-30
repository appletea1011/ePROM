package com.example.postopeprom.ui

import androidx.activity.ComponentActivity
import androidx.compose.material3.Surface
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.example.postopeprom.ui.staff.StudyDiscontinueFlowContent
import com.example.postopeprom.ui.staff.staffMessageLooksLikeError
import com.example.postopeprom.ui.theme.PostOpTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** 2026-09-29 감사: 시스템 뒤로가기는 화면의 「이전」과 같게 동작해야 합니다. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class SystemBackNavigationTest {
    @get:Rule val compose = createAndroidComposeRule<ComponentActivity>()

    private var hubCalls = 0

    private fun pressBack() {
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
    }

    @Test fun discontinue_flow_back_steps_back_instead_of_leaving_with_rescue_answers() {
        compose.setContent {
            PostOpTheme { Surface {
                StudyDiscontinueFlowContent(
                    uiState = UiState(lockedStudyId = "ePROM-001"),
                    onBackToHub = { hubCalls++ },
                    onRefresh = {},
                    prepareRescue = { _, reply -> reply(24) },
                    onConfirm = { _, _, _, _ -> }
                )
            } }
        }
        compose.onNodeWithText("퇴원에 의한 중단").performScrollTo().performClick()
        compose.onNodeWithText("다음").performScrollTo().performClick()
        compose.onNodeWithText("거부하거나 응답할 수 없음 · 미수집").performScrollTo().performClick()
        compose.onNodeWithText("해제 확인").performScrollTo().assertIsDisplayed()

        pressBack()
        compose.onNodeWithText("퇴원 전 QoR-15K (24시간)").performScrollTo().assertIsDisplayed()
        pressBack()
        compose.onNodeWithText("중단 사유를 고르세요.").performScrollTo().assertIsDisplayed()
        assertEquals(0, hubCalls)
    }

    @Test fun every_message_on_the_message_channel_is_shown_as_an_error() {
        // 예전 키워드 추측에서 안내색으로 보이던 실패 문구들
        listOf(
            "Study를 선택해 주세요.",
            "성별을 선택해 주세요.",
            "설문을 저장하지 못했습니다. 다시 제출해 주세요.",
            "응답하지 않은 문항이 있습니다.",
            "이미 등록된 Study ID입니다. 다른 번호를 고르거나, 「이미 등록된 번호로 설명 시작」을 사용하세요.",
            "다시 연결할 수 없는 환자입니다.",
            "온보딩 수준 4는 수술후 활성화를 허용하지 않습니다."
        ).forEach { assertTrue(it, staffMessageLooksLikeError(it)) }
        assertFalse(staffMessageLooksLikeError(""))
    }
}
