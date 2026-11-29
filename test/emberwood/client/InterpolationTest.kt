package emberwood.client

import emberwood.Vec2
import kotlin.test.Test
import kotlin.test.assertEquals

class InterpolationTest {
    @Test
    fun lerpsBetweenSamples() {
        val track = Track()
        track.add(1000.0, Vec2(0.0, 0.0))
        track.add(1100.0, Vec2(2.0, 0.0))
        assertEquals(Vec2(1.0, 0.0), track.at(1050.0))
    }

    @Test
    fun clampsOutsideRange() {
        val track = Track()
        track.add(1000.0, Vec2(1.0, 1.0))
        track.add(1100.0, Vec2(3.0, 3.0))
        assertEquals(Vec2(1.0, 1.0), track.at(900.0))
        assertEquals(Vec2(3.0, 3.0), track.at(5000.0))
    }

    @Test
    fun keepsBoundedHistory() {
        val track = Track(capacity = 4)
        repeat(10) { track.add(it * 100.0, Vec2(it.toDouble(), 0.0)) }
        assertEquals(4, track.size)
        assertEquals(Vec2(6.0, 0.0), track.at(0.0))
    }

    @Test
    fun snapsWhenEntityJumpsFar() {
        val track = Track()
        track.add(1000.0, Vec2(0.0, 0.0))
        track.add(1100.0, Vec2(50.0, 0.0))
        assertEquals(Vec2(50.0, 0.0), track.at(1050.0))
    }
}
