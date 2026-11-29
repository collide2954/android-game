package emberwood.client

import emberwood.Tile
import emberwood.TileMap
import emberwood.Vec2
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MovementTest {
    private val map = TileMap(10, 10).apply {
        for (x in 0 until 10) for (y in 0 until 10) set(x, y, if (x == 0 || y == 0 || x == 9 || y == 9) Tile.TREE else Tile.GRASS)
    }

    @Test
    fun predictsLocalMovementWithCollision() {
        val mover = LocalMover(map, Vec2(5.5, 5.5))
        mover.step(Vec2(1.0, 0.0), speed = 4.0, dt = 0.25)
        assertEquals(Vec2(6.5, 5.5), mover.position)
        repeat(20) { mover.step(Vec2(1.0, 0.0), 4.0, 0.25) }
        assertTrue(mover.position.x < 9.0)
    }

    @Test
    fun remembersFacing() {
        val mover = LocalMover(map, Vec2(5.5, 5.5))
        mover.step(Vec2(0.0, -0.5), 4.0, 0.1)
        assertEquals(Vec2(0.0, -1.0), mover.facing)
        mover.step(Vec2.ZERO, 4.0, 0.1)
        assertEquals(Vec2(0.0, -1.0), mover.facing)
    }

    @Test
    fun serverCorrectionSnaps() {
        val mover = LocalMover(map, Vec2(5.5, 5.5))
        mover.correct(Vec2(2.5, 2.5))
        assertEquals(Vec2(2.5, 2.5), mover.position)
    }

    @Test
    fun throttlesMoveMessages() {
        val sender = MoveThrottle(intervalMs = 66.0)
        assertTrue(sender.shouldSend(0.0, Vec2(1.0, 1.0), Vec2(1.0, 0.0)))
        assertFalse(sender.shouldSend(30.0, Vec2(1.2, 1.0), Vec2(1.0, 0.0)))
        assertTrue(sender.shouldSend(70.0, Vec2(1.2, 1.0), Vec2(1.0, 0.0)))
        assertFalse(sender.shouldSend(200.0, Vec2(1.2, 1.0), Vec2(1.0, 0.0)))
        assertTrue(sender.shouldSend(300.0, Vec2(1.2, 1.0), Vec2(0.0, 1.0)))
    }
}
