package ca.thibaut.irccmonitor.core

import java.util.Locale

/**
 * Converts HTML/entity encoded text into plain display text.
 * Pure Kotlin so it can be exercised by JVM unit tests.
 */
object TextNormalizer {

    private val SCRIPT_STYLE_TAG = Regex("(?is)<(script|style)\\b[^>]*>.*?</\\1\\s*>")
    private val BLOCK_TAG = Regex(
        "(?i)</?(?:p|div|br|li|ul|ol|h[1-6]|tr|td|th|table|thead|tbody|tfoot|" +
            "blockquote|section|article|header|footer|hr|figure|figcaption|pre)\\b[^>]*>",
    )
    private val ANY_TAG = Regex("</?[A-Za-z][^>]*>")
    private val ENTITY = Regex("&(#\\d{1,7}|#[xX][0-9a-fA-F]{1,6}|[A-Za-z][A-Za-z0-9]{1,31});")

    private val NAMED_ENTITIES = mapOf(
        "amp" to "&",
        "lt" to "<",
        "gt" to ">",
        "quot" to "\"",
        "apos" to "'",
        "nbsp" to "\u00A0",
        "ensp" to "\u2002",
        "emsp" to "\u2003",
        "thinsp" to "\u2009",
        "ndash" to "\u2013",
        "mdash" to "\u2014",
        "hellip" to "\u2026",
        "lsquo" to "\u2018",
        "rsquo" to "\u2019",
        "ldquo" to "\u201C",
        "rdquo" to "\u201D",
        "laquo" to "\u00AB",
        "raquo" to "\u00BB",
        "lsaquo" to "\u2039",
        "rsaquo" to "\u203A",
        "sbquo" to "\u201A",
        "bdquo" to "\u201E",
        "copy" to "\u00A9",
        "reg" to "\u00AE",
        "trade" to "\u2122",
        "eacute" to "\u00E9",
        "egrave" to "\u00E8",
        "ecirc" to "\u00EA",
        "euml" to "\u00EB",
        "agrave" to "\u00E0",
        "acirc" to "\u00E2",
        "auml" to "\u00E4",
        "aring" to "\u00E5",
        "aelig" to "\u00E6",
        "ccedil" to "\u00E7",
        "igrave" to "\u00EC",
        "icirc" to "\u00EE",
        "iuml" to "\u00EF",
        "ograve" to "\u00F2",
        "ocirc" to "\u00F4",
        "ouml" to "\u00F6",
        "oelig" to "\u0153",
        "oslash" to "\u00F8",
        "ugrave" to "\u00F9",
        "ucirc" to "\u00FB",
        "uuml" to "\u00FC",
        "ygrave" to "\u1EF3",
        "yuml" to "\u00FF",
        "szlig" to "\u00DF",
        "ntilde" to "\u00F1",
        "middot" to "\u00B7",
        "bull" to "\u2022",
        "deg" to "\u00B0",
        "plusmn" to "\u00B1",
        "times" to "\u00D7",
        "divide" to "\u00F7",
        "frac12" to "\u00BD",
        "frac14" to "\u00BC",
        "frac34" to "\u00BE",
        "cent" to "\u00A2",
        "pound" to "\u00A3",
        "euro" to "\u20AC",
        "sect" to "\u00A7",
        "para" to "\u00B6",
        "dagger" to "\u2020",
        "permil" to "\u2030",
        "circ" to "\u02C6",
        "tilde" to "\u02DC",
    )

    private const val MAX_NORMALIZATION_ROUNDS = 6

    fun normalize(input: String): String {
        if (input.isEmpty()) return ""
        var text = input
        var round = 0
        while (round < MAX_NORMALIZATION_ROUNDS) {
            val before = text
            text = decodeEntitiesOnce(stripTags(text))
            if (text == before) break
            round++
        }
        return collapseWhitespace(text)
    }

    private fun stripTags(text: String): String {
        var result = SCRIPT_STYLE_TAG.replace(text, " ")
        result = BLOCK_TAG.replace(result, " ")
        return ANY_TAG.replace(result, "")
    }

    private fun decodeEntitiesOnce(text: String): String {
        if (!text.contains('&')) return text
        return ENTITY.replace(text) { match ->
            val body = match.groupValues[1]
            when {
                body.startsWith("#x") || body.startsWith("#X") ->
                    codePointToText(body.substring(2).toIntOrNull(16)) ?: match.value
                body.startsWith("#") ->
                    codePointToText(body.substring(1).toIntOrNull(10)) ?: match.value
                else -> resolveNamedEntity(body) ?: match.value
            }
        }
    }

    private fun resolveNamedEntity(body: String): String? {
        NAMED_ENTITIES[body]?.let { return it }
        val lower = NAMED_ENTITIES[body.lowercase(Locale.ROOT)] ?: return null
        if (body.firstOrNull()?.isUpperCase() == true && lower.isNotEmpty() && lower[0].isLetter()) {
            return lower.replaceFirstChar { it.uppercaseChar() }
        }
        return lower
    }

    private fun codePointToText(codePoint: Int?): String? {
        if (codePoint == null || codePoint <= 0 || codePoint > Character.MAX_CODE_POINT) return null
        if (codePoint in Character.MIN_SURROGATE.code..Character.MAX_SURROGATE.code) return null
        return String(Character.toChars(codePoint))
    }

    private fun collapseWhitespace(text: String): String {
        val result = StringBuilder(text.length)
        var pendingSpace = false
        var index = 0
        while (index < text.length) {
            val codePoint = text.codePointAt(index)
            index += Character.charCount(codePoint)
            if (Character.isWhitespace(codePoint) || Character.isSpaceChar(codePoint)) {
                if (result.isNotEmpty()) pendingSpace = true
            } else {
                if (pendingSpace) {
                    result.append(' ')
                    pendingSpace = false
                }
                result.appendCodePoint(codePoint)
            }
        }
        return result.toString()
    }
}
