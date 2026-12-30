package ca.thibaut.irccmonitor.core

import java.util.Locale

/**
 * Converts feed text constructs (HTML/entity encoded) into plain display text.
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
        "copy" to "\u00A9",
        "reg" to "\u00AE",
        "trade" to "\u2122",
        "eacute" to "\u00E9",
        "egrave" to "\u00E8",
        "agrave" to "\u00E0",
        "ccedil" to "\u00E7",
        "uuml" to "\u00FC",
        "ouml" to "\u00F6",
        "auml" to "\u00E4",
        "ntilde" to "\u00F1",
        "middot" to "\u00B7",
        "bull" to "\u2022",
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
                else -> NAMED_ENTITIES[body]
                    ?: NAMED_ENTITIES[body.lowercase(Locale.ROOT)]
                    ?: match.value
            }
        }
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
