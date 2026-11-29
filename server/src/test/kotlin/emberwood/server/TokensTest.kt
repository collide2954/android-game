package emberwood.server

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class TokensTest {
    @Test
    fun tokensAreLongRandomHex() {
        val a = Tokens.generate()
        val b = Tokens.generate()
        assertNotEquals(a, b)
        assertEquals(64, a.length)
        assertTrue(a.all { it in "0123456789abcdef" })
    }

    @Test
    fun hashingIsStableAndHidesToken() {
        val t = Tokens.generate()
        assertEquals(Tokens.hash(t), Tokens.hash(t))
        assertNotEquals(t, Tokens.hash(t))
        assertEquals(64, Tokens.hash(t).length)
    }
}
