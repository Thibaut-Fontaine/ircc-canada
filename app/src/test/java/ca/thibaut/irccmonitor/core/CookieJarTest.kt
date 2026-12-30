package ca.thibaut.irccmonitor.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CookieJarTest {

    @Test
    fun addsNewCookiesToExistingHeader() {
        assertEquals(
            "a=1; b=2; c=3; d=4",
            CookieJar.merge(
                "a=1; b=2",
                listOf(
                    "c=3; Path=/; Secure; HttpOnly",
                    "d=4; Domain=.cic.gc.ca; SameSite=Lax",
                ),
            ),
        )
    }

    @Test
    fun replacesExistingCookieInPlaceAndKeepsOrder() {
        assertEquals(
            "a=1; b=new; c=3",
            CookieJar.merge(
                "a=1; b=2; c=3",
                listOf("b=new; Path=/mycic"),
            ),
        )
    }

    @Test
    fun laterSetCookieWinsWhenHeaderRepeatsAName() {
        assertEquals(
            "a=3",
            CookieJar.merge(
                "a=1",
                listOf("a=2; Path=/", "a=3; Path=/mycic"),
            ),
        )
    }

    @Test
    fun deletesCookieOnZeroOrNegativeMaxAge() {
        assertEquals("b=2", CookieJar.merge("a=1; b=2", listOf("a=; Max-Age=0; Path=/")))
        assertEquals("b=2", CookieJar.merge("a=1; b=2", listOf("a=gone; Max-Age=-1")))
        assertEquals("b=2", CookieJar.merge("a=1; b=2", listOf("a=; max-age=\"0\"")))
        assertEquals("a=1", CookieJar.merge("a=1", listOf("missing=; Max-Age=0")))
    }

    @Test
    fun ignoresMalformedSetCookieValues() {
        assertEquals(
            "a=1",
            CookieJar.merge(
                "a=1",
                listOf(
                    "",
                    "   ",
                    "no-equals-sign",
                    "=nameless",
                    "bad name=value",
                    "Path=/",
                    "; Max-Age=0",
                    "line\nbreak=1",
                ),
            ),
        )
    }

    @Test
    fun handlesMissingOrMalformedExistingHeader() {
        assertEquals("a=1", CookieJar.merge(null, listOf("a=1")))
        assertEquals("a=1", CookieJar.merge("   ", listOf("a=1")))
        assertEquals("b=2", CookieJar.merge("junk; =bad; a b=1; b=2", emptyList()))
        assertEquals("", CookieJar.merge(null, emptyList()))
    }

    @Test
    fun preservesEqualsSignsInsideValues() {
        assertEquals(
            "token=abc=def==; other=1",
            CookieJar.merge("token=old", listOf("token=abc=def==; Path=/", "other=1")),
        )
    }

    @Test
    fun headerPairsSplitsCookieHeaderForWebViewRestore() {
        val pairs = CookieJar.headerPairs("a=1; b=two=2; junk; =bad")
        assertEquals(listOf("a" to "1", "b" to "two=2"), pairs)
        assertTrue(CookieJar.headerPairs(null).isEmpty())
        assertTrue(CookieJar.headerPairs(" ").isEmpty())
    }
}
