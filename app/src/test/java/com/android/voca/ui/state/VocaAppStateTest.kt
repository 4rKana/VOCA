package com.android.voca.ui.state

import com.android.voca.domain.model.TimelineMarkerType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class VocaAppStateTest {

    private fun createState(): VocaAppState =
        VocaAppState(scope = CoroutineScope(SupervisorJob() + Dispatchers.Unconfined))

    @Test
    fun saveAndDeletePresentation_updatesPresentationsAndSessions() {
        val state = createState()
        val initialCount = state.presentations.value.size

        val createdId = state.savePresentation(
            existingId = null,
            title = "Presentasi Uji",
            description = "Deskripsi singkat",
            targetDurationSec = 120,
            cueCards = listOf(
                CueCardUi(id = -1L, orderIndex = 0, heading = "Pembuka", bodyText = "Isi pembuka")
            )
        )

        assertEquals(initialCount + 1, state.presentations.value.size)
        val created = state.getPresentation(createdId)
        assertNotNull(created)
        assertEquals("Presentasi Uji", created?.title)
        assertEquals(1, created?.cueCards?.size)

        state.deletePresentation(createdId)
        assertNull(state.getPresentation(createdId))
        assertEquals(initialCount, state.presentations.value.size)
    }

    @Test
    fun addAndRemoveTimestampNote_keepsMarkersSorted() {
        val state = createState()
        val targetSessionId = state.sessions.value.first().id

        state.addTimestampNote(targetSessionId, 12_000L, "Catatan uji")
        val updated = state.getSession(targetSessionId)
        assertNotNull(updated)
        val added = updated!!.markers.firstOrNull {
            it.type == TimelineMarkerType.USER_NOTE && it.label == "Catatan uji"
        }
        assertNotNull(added)
        assertEquals(
            updated.markers.map { it.timestampMs }.sorted(),
            updated.markers.map { it.timestampMs }
        )

        state.removeMarker(targetSessionId, added!!)
        val afterDelete = state.getSession(targetSessionId)!!
        assertTrue(afterDelete.markers.none { it == added })
    }

    @Test
    fun updateEvaluation_persistsRatingAndNotes() {
        val state = createState()
        val sessionId = state.sessions.value.first().id

        state.updateEvaluation(sessionId, 5, "Penyampaian jelas dan stabil")
        val session = state.getSession(sessionId)!!
        assertEquals(5, session.selfRating)
        assertEquals("Penyampaian jelas dan stabil", session.generalNotes)
    }
}
