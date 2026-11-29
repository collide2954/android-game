package emberwood.server

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class ChatFilterTest {
    private var now = 0L
    private val filter = ChatFilter { now }

    @Test
    fun trimsAndLimitsLength() {
        assertEquals("hi there", filter.accept(1, "  hi there  "))
        assertEquals(ChatFilter.MAX_LENGTH, filter.accept(1, "x".repeat(500))!!.length)
    }

    @Test
    fun dropsEmptyAndControlCharacters() {
        assertNull(filter.accept(1, "   "))
        assertEquals("ab", filter.accept(1, "a\u0000\nb"))
    }

    @Test
    fun rateLimitsSpammers() {
        repeat(ChatFilter.BURST) { assertEquals("m", filter.accept(1, "m")) }
        assertNull(filter.accept(1, "m"))
        assertEquals("m", filter.accept(2, "m"))
        now += ChatFilter.WINDOW_MS
        assertEquals("m", filter.accept(1, "m"))
    }
}
