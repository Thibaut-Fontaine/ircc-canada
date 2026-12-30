package ca.thibaut.irccmonitor.core

import java.util.Locale

/**
 * Decides whether an IRCC announcement is relevant to the monitored topics.
 * Pure Kotlin and case-insensitive; text is normalized before matching.
 */
object RelevanceFilter {

    private val DIRECT_PHRASES = listOf(
        "international experience canada",
        "working holiday",
        "young professionals",
        "work permit",
        "temporary foreign worker",
        "temporary worker",
        "labour market impact assessment",
        "labor market impact assessment",
        "international mobility program",
        "employer compliance",
        "compliant employer",
        "immigration policy",
        "immigration policies",
        "immigration level",
        "immigration system",
        "immigration rules",
        "immigration strategy",
        "express entry",
        "temporary resident",
        "economic immigration",
        "category-based selection",
        "category based selection",
    )

    private val WHOLE_WORD_TERMS = Regex("(?<![a-z0-9])(?:iec|pgwp|lmia)(?![a-z0-9])")

    private val GENERIC_PHRASES = listOf(
        "eligibility requirements",
        "eligibility criteria",
        "application procedures",
        "application procedure",
        "application process",
        "application instructions",
    )

    private val IMMIGRATION_CONTEXT_TERMS = listOf(
        "immigration",
        "ircc",
        "visa",
        "permit",
        "international experience canada",
        "express entry",
        "temporary resident",
        "permanent resident",
        "refugee",
        "asylum",
        "sponsorship",
        "citizenship",
    )

    fun isRelevant(title: String, summary: String): Boolean {
        val text = TextNormalizer.normalize("$title $summary").lowercase(Locale.ROOT)
        if (text.isEmpty()) return false

        if (DIRECT_PHRASES.any { text.contains(it) }) return true
        if (WHOLE_WORD_TERMS.containsMatchIn(text)) return true

        val hasGeneric = GENERIC_PHRASES.any { text.contains(it) }
        if (!hasGeneric) return false

        return IMMIGRATION_CONTEXT_TERMS.any { text.contains(it) }
    }
}
