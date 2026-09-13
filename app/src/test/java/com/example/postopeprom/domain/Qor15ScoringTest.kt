package com.example.postopeprom.domain

import com.example.postopeprom.data.local.entity.PromResponseEntity
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class Qor15ScoringTest {

    @Test
    fun `sums fifteen already-reversed items`() {
        val response = sample(List(15) { 10 as Int? })
        assertEquals(150, Qor15Scoring.total(response))
        assertEquals(Qor15Scoring.PART2_STORED_AS, "already_reversed_higher_better")
    }

    @Test
    fun `returns null when any item is missing`() {
        val scores = MutableList<Int?>(15) { 8 }
        scores[11] = null
        assertNull(Qor15Scoring.total(sample(scores)))
        assertNull(Qor15Scoring.total(scores))
    }

    @Test
    fun `list total matches entity total`() {
        val scores = List(15) { 10 as Int? }
        assertEquals(150, Qor15Scoring.total(scores))
        assertEquals(150, Qor15Scoring.total(sample(scores)))
    }

    private fun sample(scores: List<Int?>): PromResponseEntity =
        PromResponseEntity(
            assessmentId = "A",
            freeText = null,
            qor15Breathing = scores[0],
            qor15Eating = scores[1],
            qor15Resting = scores[2],
            qor15Sleeping = scores[3],
            qor15Hygiene = scores[4],
            qor15Communication = scores[5],
            qor15Support = scores[6],
            qor15Work = scores[7],
            qor15EmotionControl = scores[8],
            qor15Happiness = scores[9],
            qor15ModeratePain = scores[10],
            qor15SeverePain = scores[11],
            qor15NauseaVomiting = scores[12],
            qor15Anxiety = scores[13],
            qor15Sadness = scores[14]
        )
}
