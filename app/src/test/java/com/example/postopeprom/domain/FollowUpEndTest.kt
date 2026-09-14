package com.example.postopeprom.domain

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FollowUpEndTest {

    @Test
    fun other_requires_detail_discharge_is_not_eprom_failure() {
        assertNotNull(FollowUpEndRules.validate(FollowUpEndStatus.Other, 1L, null))
        assertNull(FollowUpEndRules.validate(FollowUpEndStatus.Other, 1L, "상세"))
        assertFalse(
            FollowUpEndRules.isEpromDiscontinuationFailure(
                FollowUpEndStatus.DischargeBeforeFinalTarget
            )
        )
        assertTrue(
            FollowUpEndRules.isEpromDiscontinuationFailure(
                FollowUpEndStatus.ParticipantInitiatedEpromCessation
            )
        )
    }
}
