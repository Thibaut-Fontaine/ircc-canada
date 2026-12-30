package ca.thibaut.irccmonitor.core

import org.junit.Assert.assertEquals
import org.junit.Test

class TextNormalizerTest {

    @Test
    fun stripsHtmlTagsAndTurnsBreaksAndParagraphsIntoSpaces() {
        val input = "<p>Hello <b>world</b></p><br/>Next<br>line</div><p>Again</p>"
        assertEquals("Hello world Next line Again", TextNormalizer.normalize(input))
    }

    @Test
    fun decodesNamedAndNumericEntities() {
        val input = "Tom &amp; Jerry &lt; &gt; &quot; &#39; &eacute; &#160;end"
        assertEquals("Tom & Jerry < > \" ' é end", TextNormalizer.normalize(input))
    }

    @Test
    fun decodesDecimalAndHexNumericEntities() {
        assertEquals("It’s 2026 — ok", TextNormalizer.normalize("It&#8217;s &#50;026 &#x2014; ok"))
    }

    @Test
    fun decodesDoubleEscapedEntities() {
        assertEquals("A & B", TextNormalizer.normalize("A &amp;amp; B"))
        assertEquals("A & B", TextNormalizer.normalize("A &amp;#38; B"))
        assertEquals("one two", TextNormalizer.normalize("one&amp;nbsp;two"))
    }

    @Test
    fun stripsTagsHiddenBehindDoubleEscapedHtml() {
        val input = "&lt;p&gt;&lt;b&gt;Bold&lt;/b&gt; text&lt;/p&gt;"
        assertEquals("Bold text", TextNormalizer.normalize(input))
    }

    @Test
    fun collapsesWhitespaceAndTrimsNbsp() {
        val input = "\u00A0 a \n\t b\u00A0\u00A0c \u202F "
        assertEquals("a b c", TextNormalizer.normalize(input))
    }

    @Test
    fun blankInputBecomesEmpty() {
        assertEquals("", TextNormalizer.normalize(" \n\t\u00A0\u202F "))
        assertEquals("", TextNormalizer.normalize(""))
    }

    @Test
    fun preservesUnknownEntities() {
        assertEquals("AT&T &bogus;", TextNormalizer.normalize("AT&amp;T &bogus;"))
    }

    @Test
    fun decodesFrenchAccentEntities() {
        assertEquals(
            "Présenté à côté d’une œuvre",
            TextNormalizer.normalize("Pr&eacute;sent&eacute; &agrave; c&ocirc;t&eacute; d&rsquo;une &oelig;uvre"),
        )
        assertEquals(
            "être déjà où ça",
            TextNormalizer.normalize("&ecirc;tre d&eacute;j&agrave; o&ugrave; &ccedil;a"),
        )
        assertEquals(
            "Noël naïve garçon",
            TextNormalizer.normalize("No&euml;l na&iuml;ve gar&ccedil;on"),
        )
    }

    @Test
    fun decodesNamedNbspAndDoubleEscapedNbsp() {
        assertEquals(
            "Votre état du profil d'EIC",
            TextNormalizer.normalize("Votre&nbsp;état du profil d&apos;EIC"),
        )
        assertEquals("one two", TextNormalizer.normalize("one&nbsp;two"))
        assertEquals("one two", TextNormalizer.normalize("one&amp;nbsp;two"))
    }
}
