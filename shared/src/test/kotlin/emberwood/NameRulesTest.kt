package emberwood

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class NameRulesTest {
    @Test
    fun acceptsSimpleNames() {
        assertNull(NameRules.problem("Ash"))
        assertNull(NameRules.problem("Lantern Bearer"))
    }

    @Test
    fun rejectsBadNames() {
        assertEquals("Name must be 3-16 characters", NameRules.problem("Al"))
        assertEquals("Name must be 3-16 characters", NameRules.problem("A".repeat(17)))
        assertEquals("Use letters, numbers and single spaces", NameRules.problem("Bad!Name"))
        assertEquals("Use letters, numbers and single spaces", NameRules.problem("Two  Spaces"))
    }

    @Test
    fun normalizesWhitespace() {
        assertEquals("Ash", NameRules.normalize("  Ash  "))
    }
}
