package com.example.postopeprom.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.unit.dp
import com.example.postopeprom.ui.components.HospitalElevatedCard
import com.example.postopeprom.ui.components.SecondaryOutlineButton
import com.example.postopeprom.ui.staff.StaffScreenScaffold
import com.example.postopeprom.ui.theme.PostOpTheme
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * 병동에서 환자등록번호 입력 후 「시작」을 누르면 나던
 * 중첩 verticalScroll 크래시가 다시 생기지 않는지 확인합니다.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34])
class PreopSurveyLayoutCrashTest {

    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun enroll_like_filling_host_lays_out_without_nested_scroll_crash() {
        composeRule.setContent {
            PostOpTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    EnrollLikeFillingHost()
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("수술 전 설문").assertIsDisplayed()
        composeRule.onNodeWithText("다음").assertIsDisplayed()
        composeRule.onNodeWithTag("stickyPromBody").assertExists()
    }

    @Test
    fun staff_scaffold_fill_body_matches_enroll_survey_step() {
        composeRule.setContent {
            PostOpTheme {
                StaffScreenScaffold(
                    title = "SNUBH ePROM",
                    subtitle = "환자 등록 · 설명 · 수술전 설문",
                    fillBody = true
                ) {
                    HospitalElevatedCard(
                        modifier = Modifier.weight(1f).fillMaxSize(),
                        fillHeight = true
                    ) {
                        StickyPromFormStub(modifier = Modifier.weight(1f).fillMaxSize())
                    }
                    SecondaryOutlineButton(
                        text = "설문 종료 (의료진)",
                        onClick = {}
                    )
                }
            }
        }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("다음").assertIsDisplayed()
        composeRule.onNodeWithText("설문 종료 (의료진)").assertIsDisplayed()
    }

    @Test
    fun nested_unbounded_vertical_scroll_is_the_old_crash() {
        val error = runCatching {
            composeRule.setContent {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                    ) {
                        Text("문항")
                    }
                }
            }
            composeRule.waitForIdle()
        }.exceptionOrNull()
        val detail = generateSequence(error) { it.cause }
            .mapNotNull { it.message }
            .joinToString("\n")
        assertTrue(
            "중첩 verticalScroll 크래시가 사라져 가드가 필요 없어졌다면 이 테스트를 지우세요. 실제: $detail",
            error != null && (
                detail.contains("infinity", ignoreCase = true) ||
                    detail.contains("Vertically scrollable")
                )
        )
    }
}

@Composable
private fun EnrollLikeFillingHost() {
    Column(modifier = Modifier.fillMaxSize()) {
        Text("SNUBH ePROM", modifier = Modifier.height(56.dp).fillMaxWidth())
        Column(modifier = Modifier.weight(1f).fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("수술 전 설문")
                StickyPromFormStub(modifier = Modifier.weight(1f).fillMaxSize())
                Button(
                    onClick = {},
                    modifier = Modifier.fillMaxWidth().heightIn(min = 56.dp)
                ) {
                    Text("설문 종료 (의료진)")
                }
            }
        }
    }
}

@Composable
private fun StickyPromFormStub(modifier: Modifier = Modifier) {
    Column(modifier = modifier.fillMaxSize()) {
        Text("진행 0 / 28")
        Column(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .testTag("stickyPromBody")
                .verticalScroll(rememberScrollState())
        ) {
            repeat(28) { index ->
                Text(
                    text = "문항 ${index + 1}",
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(72.dp)
                )
            }
        }
        Button(
            onClick = {},
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
        ) {
            Text("다음")
        }
    }
}
