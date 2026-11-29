package emberwood.client

import emberwood.Vec2
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class JoystickTest {
    private val stick = Joystick(radius = 100.0, deadZone = 0.1)

    @Test
    fun idleStickHasNoDirection() {
        assertFalse(stick.active)
        assertEquals(Vec2.ZERO, stick.direction)
    }

    @Test
    fun floatsToWhereThumbLands() {
        stick.press(1, 200.0, 500.0)
        assertTrue(stick.active)
        assertEquals(Vec2(200.0, 500.0), stick.origin)
    }

    @Test
    fun partialDragGivesProportionalDirection() {
        stick.press(1, 0.0, 0.0)
        stick.drag(1, 50.0, 0.0)
        assertEquals(0.5, stick.direction.x, 1e-9)
        assertEquals(0.0, stick.direction.y, 1e-9)
    }

    @Test
    fun dragBeyondRadiusClampsAndPullsOriginAlong() {
        stick.press(1, 0.0, 0.0)
        stick.drag(1, 300.0, 0.0)
        assertEquals(1.0, stick.direction.length, 1e-9)
        assertEquals(Vec2(200.0, 0.0), stick.origin)
        assertEquals(Vec2(100.0, 0.0), stick.knobOffset)
    }

    @Test
    fun ignoresTinyMovementsInDeadZone() {
        stick.press(1, 0.0, 0.0)
        stick.drag(1, 5.0, 5.0)
        assertEquals(Vec2.ZERO, stick.direction)
    }

    @Test
    fun onlyTheOwningFingerControlsIt() {
        stick.press(1, 0.0, 0.0)
        stick.drag(2, 80.0, 0.0)
        assertEquals(Vec2.ZERO, stick.direction)
        stick.release(2)
        assertTrue(stick.active)
        stick.release(1)
        assertFalse(stick.active)
        assertEquals(Vec2.ZERO, stick.direction)
    }
}
