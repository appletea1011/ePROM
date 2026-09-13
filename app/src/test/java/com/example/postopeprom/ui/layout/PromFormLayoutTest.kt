package com.example.postopeprom.ui.layout

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PromFormLayoutTest {

    @Test
    fun filling_on_survey_step_locks_outer_scroll() {
        assertTrue(PromFormLayout.lockOuterScroll(hostIsSurveyStep = true, fillingSurvey = true))
    }

    @Test
    fun teach_step_keeps_outer_scroll_even_while_preparing() {
        assertFalse(PromFormLayout.lockOuterScroll(hostIsSurveyStep = false, fillingSurvey = true))
    }

    @Test
    fun submitted_survey_step_allows_outer_scroll() {
        assertFalse(PromFormLayout.lockOuterScroll(hostIsSurveyStep = true, fillingSurvey = false))
    }
}
