package ca.thibaut.irccmonitor.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class HashingTest {

    @Test
    fun sha256MatchesKnownVectors() {
        assertEquals(
            "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad",
            Hashing.sha256Hex("abc"),
        )
        assertEquals(
            "e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            Hashing.sha256Hex(""),
        )
    }

    @Test
    fun sha256IsDeterministicAndUnicodeSafe() {
        val first = Hashing.sha256Hex("IRCC — café")
        val second = Hashing.sha256Hex("IRCC — café")
        assertEquals(first, second)
        assertEquals(64, first.length)
        assertNotEquals(first, Hashing.sha256Hex("IRCC — cafe"))
    }
}
