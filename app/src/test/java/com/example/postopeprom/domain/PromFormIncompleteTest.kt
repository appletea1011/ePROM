package com.example.postopeprom.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PromFormIncompleteTest {

    @Test
    fun `empty form lists symptom items first then qor`() {
        val items = PromFormIncomplete.all(
            painRest = null,
            painMovement = null,
            nausea = null,
            drowsiness = null,
            dizziness = null,
            hadVomit = null,
            showBowelGasQuestion = true,
            bowelGasPassed = null,
            includeQor15 = true,
            qor15Scores = List(15) { null }
        )
        assertEquals("painRest", items.first().id)
        assertEquals(0, items.first().page)
        assertEquals(7 + 15, items.size)
        assertEquals(3, PromFormIncomplete.qorPage(0, true))
        assertEquals(4, PromFormIncomplete.qorPage(5, true))
        assertEquals(7, PromFormIncomplete.qorPage(10, true))
        assertEquals("qor-10", items.first { it.id == PromFormIncomplete.qorId(10) }.id)
        assertEquals(7, items.first { it.id == PromFormIncomplete.qorId(10) }.page)
        assertEquals(9, PromFormIncomplete.totalPages(true, true))
        assertEquals(6, PatientSurveyPaging.qorPageCount())
        assertEquals(2, PromFormIncomplete.totalPages(false, false))
    }

    @Test
    fun `current page next is blocked only by that page`() {
        val items = PromFormIncomplete.all(
            painRest = 3,
            painMovement = 4,
            nausea = 1,
            drowsiness = 0,
            dizziness = 2,
            hadVomit = false,
            showBowelGasQuestion = false,
            bowelGasPassed = null,
            includeQor15 = true,
            qor15Scores = List(15) { index -> if (index < 5) 8 else null }
        )
        assertTrue(PromFormIncomplete.onPage(PromFormIncomplete.PAGE_PAIN, items).isEmpty())
        assertTrue(PromFormIncomplete.onPage(PromFormIncomplete.PAGE_SYMPTOMS, items).isEmpty())
        assertTrue(PromFormIncomplete.onPage(PromFormIncomplete.qorPage(0, false), items).isEmpty())
        assertEquals(1, PromFormIncomplete.onPage(PromFormIncomplete.qorPage(5, false), items).size)
        assertEquals(2, PromFormIncomplete.onPage(PromFormIncomplete.qorPage(10, false), items).size)
    }

    @Test
    fun `bowel gas is not required when the question is hidden`() {
        val items = PromFormIncomplete.all(
            painRest = 0,
            painMovement = 0,
            nausea = 0,
            drowsiness = 0,
            dizziness = 0,
            hadVomit = false,
            showBowelGasQuestion = false,
            bowelGasPassed = null,
            includeQor15 = false,
            qor15Scores = emptyList()
        )
        assertTrue(items.isEmpty())
        assertEquals(6, PromFormIncomplete.requiredCount(false, false))
        assertEquals(6, PromFormIncomplete.answeredCount(
            painRest = 0,
            painMovement = 0,
            nausea = 0,
            drowsiness = 0,
            dizziness = 0,
            hadVomit = false,
            showBowelGasQuestion = false,
            bowelGasPassed = null,
            includeQor15 = false,
            qor15Scores = emptyList()
        ))
        assertEquals(22, PromFormIncomplete.requiredCount(true, true))
    }

    @Test
    fun `preop device use is first page and shifts later pages`() {
        val items = PromFormIncomplete.all(
            painRest = null,
            painMovement = null,
            nausea = null,
            drowsiness = null,
            dizziness = null,
            hadVomit = null,
            showBowelGasQuestion = false,
            bowelGasPassed = null,
            includeQor15 = true,
            qor15Scores = List(15) { null },
            showDeviceUseQuestion = true,
            deviceUseFrequency = null
        )
        assertEquals(PromFormIncomplete.ID_DEVICE_USE, items.first().id)
        assertEquals(0, items.first().page)
        assertEquals(1, items.first { it.id == PromFormIncomplete.ID_PAIN_REST }.page)
        assertEquals(2, items.first { it.id == PromFormIncomplete.ID_VOMIT }.page)
        assertEquals(3, PromFormIncomplete.qorPage(0, false, true))
        assertEquals(7, items.first { it.id == PromFormIncomplete.qorId(10) }.page)
        assertEquals(9, PromFormIncomplete.totalPages(false, true, true))
        assertEquals(22, PromFormIncomplete.requiredCount(false, true, true))
        assertEquals(22, items.size)
        assertEquals(
            1,
            PromFormIncomplete.answeredCount(
                painRest = null,
                painMovement = null,
                nausea = null,
                drowsiness = null,
                dizziness = null,
                hadVomit = null,
                showBowelGasQuestion = false,
                bowelGasPassed = null,
                includeQor15 = true,
                qor15Scores = List(15) { null },
                showDeviceUseQuestion = true,
                deviceUseFrequency = DeviceUseFrequency.Daily
            )
        )
    }

    @Test
    fun `preop self efficacy replaces device use in current protocol`() {
        val missing = PromFormIncomplete.all(
            painRest = 0,
            painMovement = 0,
            nausea = 0,
            drowsiness = 0,
            dizziness = 0,
            hadVomit = false,
            showBowelGasQuestion = false,
            bowelGasPassed = null,
            includeQor15 = false,
            qor15Scores = emptyList(),
            showSelfEfficacyQuestion = true,
            selfEfficacy1to5 = null
        )
        assertEquals(PromFormIncomplete.ID_SELF_EFFICACY, missing.single().id)
        assertEquals(0, missing.single().page)
        assertEquals(7, PromFormIncomplete.requiredCount(false, false, showSelfEfficacyQuestion = true))
    }
}
