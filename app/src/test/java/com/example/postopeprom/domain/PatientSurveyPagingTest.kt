package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PatientSurveyPagingTest {

    @Test
    fun pagesNeverMixPart1AndPart2() {
        val pages = (0 until PatientSurveyPaging.qorPageCount()).map { page ->
            PatientSurveyPaging.qorItemIndices(page).toList()
        }
        assertEquals(listOf(
            listOf(0, 1, 2),
            listOf(3, 4, 5),
            listOf(6, 7, 8),
            listOf(9),
            listOf(10, 11),
            listOf(12, 13, 14)
        ), pages)
        pages.forEach { items ->
            val part1 = items.any { it < PatientSurveyPaging.PART2_FIRST_INDEX }
            val part2 = items.any { it >= PatientSurveyPaging.PART2_FIRST_INDEX }
            assertFalse(part1 && part2)
        }
        assertEquals(15, pages.sumOf { it.size })
        assertTrue(PatientSurveyPaging.isPart2IntroPage(4))
        assertFalse(PatientSurveyPaging.isPart2IntroPage(3))
        assertFalse(PatientSurveyPaging.isPart2IntroPage(5))
        assertTrue(PatientSurveyPaging.qorPageTitle(4).startsWith("지난 24시간동안 발생한 증상"))
        assertTrue(PatientSurveyPaging.qorPageTitle(3).startsWith("지난 24시간동안 느꼈던 감정"))
        assertFalse(PatientSurveyPaging.qorPageTitle(3).contains("1부"))
        assertFalse(PatientSurveyPaging.qorPageTitle(4).contains("2부"))
    }
}
