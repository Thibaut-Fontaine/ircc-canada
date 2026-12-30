package ca.thibaut.irccmonitor.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusChangeDetectorTest {

    private val candidateText = "Vous êtes un candidat. Vous recevrez un message si vous êtes invité à présenter une demande."
    private val invitationText = "Vous avez reçu une invitation à présenter une demande."
    private val processingText = "En traitement."

    @Test
    fun noPreviousStateIsBaselineWithoutNotificationData() {
        val hash = Hashing.sha256Hex(candidateText)
        val decision = StatusChangeDetector.decide(null, candidateText, hash)

        assertTrue(decision is StatusDecision.Baseline)
        val baseline = decision as StatusDecision.Baseline
        assertEquals(candidateText, baseline.state.statusText)
        assertEquals(hash, baseline.state.statusHash)
    }

    @Test
    fun sameHashIsUnchanged() {
        val previous = StatusState(candidateText, Hashing.sha256Hex(candidateText))
        val decision = StatusChangeDetector.decide(
            previous,
            candidateText,
            Hashing.sha256Hex(candidateText),
        )

        assertEquals(StatusDecision.Unchanged, decision)
    }

    @Test
    fun differentHashIsChangedWithPreviousAndNewHash() {
        val previous = StatusState(candidateText, Hashing.sha256Hex(candidateText))
        val newHash = Hashing.sha256Hex(processingText)
        val decision = StatusChangeDetector.decide(previous, processingText, newHash)

        assertTrue(decision is StatusDecision.Changed)
        val changed = decision as StatusDecision.Changed
        assertEquals(previous.statusHash, changed.previousHash)
        assertEquals(newHash, changed.newHash)
        assertEquals(processingText, changed.statusText)
        assertFalse(changed.isInvitation)
    }

    @Test
    fun invitationChangeIsFlaggedAsInvitation() {
        val previous = StatusState(candidateText, Hashing.sha256Hex(candidateText))
        val newHash = Hashing.sha256Hex(invitationText)
        val decision = StatusChangeDetector.decide(previous, invitationText, newHash)

        assertTrue(decision is StatusDecision.Changed)
        val changed = decision as StatusDecision.Changed
        assertTrue(changed.isInvitation)
        assertEquals(newHash, changed.newHash)
        assertEquals(invitationText, changed.statusText)
    }

    @Test
    fun candidateWordingWithInvitedPhraseIsNotFlaggedAsInvitation() {
        val previous = StatusState(processingText, Hashing.sha256Hex(processingText))
        val newHash = Hashing.sha256Hex(candidateText)
        val decision = StatusChangeDetector.decide(previous, candidateText, newHash)

        assertTrue(decision is StatusDecision.Changed)
        assertFalse((decision as StatusDecision.Changed).isInvitation)
    }

    @Test
    fun hashIsDeterministicSha256OfNormalizedText() {
        val raw = "  Vous&nbsp;êtes un   candidat.  "
        val normalized = TextNormalizer.normalize(raw)
        val expectedHash = Hashing.sha256Hex(normalized)

        val first = StatusChangeDetector.decide(null, raw, expectedHash)
        val second = StatusChangeDetector.decide(null, raw, Hashing.sha256Hex(normalized))

        assertEquals(
            (first as StatusDecision.Baseline).state,
            (second as StatusDecision.Baseline).state,
        )
        assertEquals("Vous êtes un candidat.", normalized)
        assertEquals(expectedHash, first.state.statusHash)
        assertEquals(normalized, first.state.statusText)
        assertEquals(64, expectedHash.length)
    }

    @Test
    fun blankTextIsIgnored() {
        val blankHash = Hashing.sha256Hex("")
        assertEquals(StatusDecision.Ignored, StatusChangeDetector.decide(null, "", blankHash))
        assertEquals(
            StatusDecision.Ignored,
            StatusChangeDetector.decide(
                StatusState(candidateText, Hashing.sha256Hex(candidateText)),
                " \n\t&nbsp; ",
                blankHash,
            ),
        )
    }

    @Test
    fun textIsNormalizedBeforeInvitationCheck() {
        val previous = StatusState(processingText, Hashing.sha256Hex(processingText))
        val raw = "Vous avez re&ccedil;u une invitation&nbsp;&agrave; pr&eacute;senter une demande."
        val normalized = TextNormalizer.normalize(raw)
        val decision = StatusChangeDetector.decide(previous, raw, Hashing.sha256Hex(normalized))

        val changed = decision as StatusDecision.Changed
        assertEquals(normalized.trim(), changed.statusText)
        assertTrue(changed.isInvitation)
    }
}
