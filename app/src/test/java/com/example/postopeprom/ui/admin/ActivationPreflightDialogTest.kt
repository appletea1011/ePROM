package com.example.postopeprom.ui.admin

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import com.example.postopeprom.domain.ActivationPreflight
import com.example.postopeprom.domain.ActivationReadiness
import com.example.postopeprom.ui.theme.PostOpTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [28])
class ActivationPreflightDialogTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun shows_local_clock_guidance_and_requires_manual_confirmation() {
        composeRule.setContent {
            PostOpTheme {
                ActivationPreflightDialog(
                    readiness = ActivationReadiness.allGranted,
                    clockConfirmed = false,
                    onClockConfirmedChange = {},
                    onOpenSetting = {},
                    onConfirm = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithTag("activation-preflight-clock").assertIsDisplayed()
        composeRule.onNodeWithText("병원 표준시와 비교하세요.", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText("차이가 5분 이상이면", substring = true).assertIsDisplayed()
        composeRule.onNodeWithText(ActivationPreflight.CLOCK_CONFIRM_LABEL).assertIsDisplayed()
        composeRule.onNodeWithTag("activation-preflight-confirm").assertIsNotEnabled()
    }

    @Test
    fun hard_block_stays_disabled_even_after_clock_confirmation() {
        composeRule.setContent {
            PostOpTheme {
                ActivationPreflightDialog(
                    readiness = ActivationReadiness.allGranted.copy(notificationsGranted = false),
                    clockConfirmed = true,
                    onClockConfirmedChange = {},
                    onOpenSetting = {},
                    onConfirm = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithText(ActivationPreflight.LABEL_NOTIFICATIONS).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("설정하기").performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("activation-preflight-confirm").assertIsNotEnabled()
    }

    @Test
    fun soft_warning_can_continue_after_clock_confirmation() {
        composeRule.setContent {
            PostOpTheme {
                ActivationPreflightDialog(
                    readiness = ActivationReadiness.allGranted.copy(batteryExemptionGranted = false),
                    clockConfirmed = true,
                    onClockConfirmedChange = {},
                    onOpenSetting = {},
                    onConfirm = {},
                    onDismiss = {}
                )
            }
        }
        composeRule.onNodeWithText(ActivationPreflight.LABEL_BATTERY).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithText("경고입니다", substring = true).performScrollTo().assertIsDisplayed()
        composeRule.onNodeWithTag("activation-preflight-confirm").assertIsEnabled()
    }
}
