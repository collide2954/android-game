package emberwood

import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class Vec2Test {
    @Test
    fun addsAndScales() {
        assertEquals(Vec2(4.0, 6.0), Vec2(1.0, 2.0) + Vec2(3.0, 4.0))
        assertEquals(Vec2(-2.0, -2.0), Vec2(1.0, 2.0) - Vec2(3.0, 4.0))
        assertEquals(Vec2(2.0, 4.0), Vec2(1.0, 2.0) * 2.0)
    }

    @Test
    fun measuresLengthAndDistance() {
        assertEquals(5.0, Vec2(3.0, 4.0).length)
        assertEquals(sqrt(2.0), Vec2(1.0, 1.0).distanceTo(Vec2(2.0, 2.0)))
    }

    @Test
    fun normalizesSafely() {
        val n = Vec2(10.0, 0.0).normalized()
        assertEquals(Vec2(1.0, 0.0), n)
        assertEquals(Vec2.ZERO, Vec2.ZERO.normalized())
    }

    @Test
    fun clampsLength() {
        assertEquals(Vec2(1.0, 0.0), Vec2(5.0, 0.0).clampLength(1.0))
        assertEquals(Vec2(0.5, 0.0), Vec2(0.5, 0.0).clampLength(1.0))
    }

    @Test
    fun measuresAngleBetweenDirections() {
        val angle = Vec2(1.0, 0.0).angleTo(Vec2(0.0, 1.0))
        assertTrue(angle > 1.57 && angle < 1.58)
    }
}
