package ca.thibaut.irccmonitor.core

import java.util.Locale

/**
 * Parses the fixed, server-rendered IRCC dashboard HTML block for the
 * "Votre état du profil d'EIC" section.
 *
 * This intentionally targets only the verified fixed structure:
 * an H2 heading followed by the next `div` with class `panel-body` in the
 * same panel section. There is no runtime endpoint discovery or generic
 * markup extraction.
 */
object EicStatusParser {

    private val H2_REGEX = Regex("(?is)<h2\\b[^>]*>(.*?)</h2\\s*>")
    private val PANEL_TOKEN_REGEX =
        Regex("(?is)</?section\\b[^>]*>|<div\\b([^>]*)>")
    private val DIV_TAG_REGEX = Regex("(?is)<(/?)div\\b[^>]*>")
    private val MASKED_REGION_REGEX = Regex(
        "(?is)<!--.*?(?:-->|\\z)|<script\\b[^>]*/>|<script\\b[^>]*>.*?(?:</script\\s*>|\\z)|" +
            "<style\\b[^>]*/>|<style\\b[^>]*>.*?(?:</style\\s*>|\\z)",
    )
    private val CLASS_ATTR_REGEX =
        Regex("(?is)(?:^|\\s)class\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)'|([^\\s>]+))")
    private val APOSTROPHE_REGEX = Regex("[\u2018\u2019\u02BC\uFF07\u0060\u00B4]")
    private val WHITESPACE_REGEX = Regex("\\s+")

    private const val FRENCH_HEADING = "votre état du profil d'eic"
    private const val ENGLISH_HEADING = "your iec profile status"

    private val CANDIDATE_REGEX = Regex("(?iu)\\b(?:candidat|candidate)\\b")
    private val INVITATION_REGEXES = listOf(
        Regex("(?iu)invitation\\s+à\\s+présenter\\s+une\\s+demande"),
        Regex("(?iu)invité(?:e)?s?\\s+à\\s+présenter\\s+une\\s+demande"),
        Regex("(?iu)invited\\s+to\\s+apply"),
        Regex("(?iu)invitation\\s+to\\s+apply"),
    )

    fun parse(html: String): String? {
        if (html.isBlank()) return null
        val masked = maskCommentsAndRawText(html)

        val heading = H2_REGEX.findAll(masked).firstOrNull { isEicHeading(it.groupValues[1]) }
            ?: return null

        val headingStart = heading.range.first
        val searchFrom = heading.range.last + 1
        val baseSectionDepth = sectionDepthBefore(masked, headingStart)

        var sectionDepth = baseSectionDepth
        for (token in PANEL_TOKEN_REGEX.findAll(masked, searchFrom)) {
            val value = token.value
            val lower = value.lowercase(Locale.ROOT)
            when {
                lower.startsWith("</section") -> {
                    if (baseSectionDepth > 0) {
                        sectionDepth--
                        if (sectionDepth <= 0) return null
                    }
                }
                lower.startsWith("<section") -> {
                    sectionDepth++
                }
                else -> {
                    val attrs = token.groupValues[1]
                    if (!hasClassToken(attrs, "panel-body")) continue
                    val contentStart = token.range.last + 1
                    val contentEnd = findMatchingDivClose(masked, contentStart) ?: return null
                    val text = TextNormalizer.normalize(masked.substring(contentStart, contentEnd)).trim()
                    return text.ifEmpty { null }
                }
            }
        }
        return null
    }

    /**
     * Replaces HTML comments, scripts and styles with spaces while preserving
     * the original length so offsets stay valid for the fixed-structure scan.
     */
    private fun maskCommentsAndRawText(html: String): String {
        val matches = MASKED_REGION_REGEX.findAll(html).toList()
        if (matches.isEmpty()) return html
        val chars = html.toCharArray()
        for (match in matches) {
            for (index in match.range) {
                chars[index] = ' '
            }
        }
        return String(chars)
    }

    fun isInvitation(text: String): Boolean {
        val normalized = TextNormalizer.normalize(text)
        if (normalized.isBlank()) return false
        if (CANDIDATE_REGEX.containsMatchIn(normalized)) return false
        return INVITATION_REGEXES.any { it.containsMatchIn(normalized) }
    }

    private fun isEicHeading(innerHtml: String): Boolean {
        val canonical = TextNormalizer.normalize(innerHtml)
            .replace(APOSTROPHE_REGEX, "'")
            .replace(WHITESPACE_REGEX, " ")
            .trim()
            .lowercase(Locale.ROOT)
        return canonical == FRENCH_HEADING || canonical == ENGLISH_HEADING
    }

    private fun hasClassToken(attrs: String, token: String): Boolean {
        val classValue = extractClassAttribute(attrs) ?: return false
        return classValue.split(WHITESPACE_REGEX).any { it.equals(token, ignoreCase = true) }
    }

    private fun extractClassAttribute(attrs: String): String? {
        val match = CLASS_ATTR_REGEX.find(attrs) ?: return null
        return match.groupValues[1].ifEmpty { match.groupValues[2].ifEmpty { match.groupValues[3] } }
    }

    private fun sectionDepthBefore(html: String, endExclusive: Int): Int {
        var depth = 0
        val sectionTag = Regex("(?is)</?section\\b[^>]*>")
        for (tag in sectionTag.findAll(html.substring(0, endExclusive))) {
            if (tag.value.startsWith("</", ignoreCase = true)) {
                if (depth > 0) depth--
            } else {
                depth++
            }
        }
        return depth
    }

    private fun findMatchingDivClose(html: String, contentStart: Int): Int? {
        var depth = 1
        for (tag in DIV_TAG_REGEX.findAll(html, contentStart)) {
            val isClose = tag.groupValues[1] == "/"
            if (isClose) {
                depth--
                if (depth == 0) return tag.range.first
            } else {
                depth++
            }
        }
        return null
    }
}
