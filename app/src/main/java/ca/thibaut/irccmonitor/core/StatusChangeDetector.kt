package ca.thibaut.irccmonitor.core

/** Last stored IEC status (normalized text + SHA-256 hash). */
data class StatusState(
    val statusText: String,
    val statusHash: String,
)

/** Pure result of comparing the stored IEC status with a freshly parsed one. */
sealed class StatusDecision {
    data object Ignored : StatusDecision()

    data class Baseline(val state: StatusState) : StatusDecision()

    data object Unchanged : StatusDecision()

    data class Changed(
        val previousHash: String,
        val newHash: String,
        val statusText: String,
        val isInvitation: Boolean,
    ) : StatusDecision()
}

/**
 * Pure IEC status change detection.
 *
 * `currentHash` must be the SHA-256 hex digest of the normalized current text
 * (see [TextNormalizer.normalize] and [Hashing.sha256Hex]). The first status
 * establishes a baseline without notifying; identical hashes are unchanged;
 * only a different hash produces a change.
 */
object StatusChangeDetector {

    fun decide(
        previous: StatusState?,
        currentText: String,
        currentHash: String,
    ): StatusDecision {
        val normalized = TextNormalizer.normalize(currentText).trim()
        if (normalized.isEmpty()) return StatusDecision.Ignored
        if (previous == null) {
            return StatusDecision.Baseline(StatusState(normalized, currentHash))
        }
        if (previous.statusHash == currentHash) return StatusDecision.Unchanged
        return StatusDecision.Changed(
            previousHash = previous.statusHash,
            newHash = currentHash,
            statusText = normalized,
            isInvitation = EicStatusParser.isInvitation(normalized),
        )
    }
}
