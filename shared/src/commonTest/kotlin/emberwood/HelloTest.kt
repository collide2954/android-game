package emberwood

import kotlin.test.Test
import kotlin.test.assertEquals

class HelloTest {
    @Test
    fun greets() = assertEquals("Emberwood", greet())
}
