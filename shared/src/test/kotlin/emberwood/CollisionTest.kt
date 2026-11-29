package emberwood

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CollisionTest {
    private val map = TileMap(10, 10).apply {
        for (x in 0 until 10) for (y in 0 until 10) set(x, y, Tile.GRASS)
        for (y in 0 until 10) set(5, y, Tile.WALL)
    }

    @Test
    fun movesFreelyInOpenSpace() {
        val result = Collision.move(map, Vec2(2.5, 2.5), Vec2(1.0, 1.0), 0.3)
        assertEquals(Vec2(3.5, 3.5), result)
    }

    @Test
    fun stopsAtWall() {
        val result = Collision.move(map, Vec2(4.0, 2.5), Vec2(2.0, 0.0), 0.3)
        assertTrue(result.x <= 5.0 - 0.3 + 1e-9, "x=${result.x}")
        assertEquals(2.5, result.y)
    }

    @Test
    fun slidesAlongWall() {
        val result = Collision.move(map, Vec2(4.6, 2.5), Vec2(1.0, 1.0), 0.3)
        assertTrue(result.x < 5.0)
        assertEquals(3.5, result.y)
    }

    @Test
    fun largeStepsCannotTunnelThroughWalls() {
        val result = Collision.move(map, Vec2(4.0, 2.5), Vec2(4.0, 0.0), 0.3)
        assertTrue(result.x < 5.0)
    }

    @Test
    fun detectsBlockedCircle() {
        assertTrue(Collision.blocked(map, Vec2(5.1, 2.0), 0.3))
        assertTrue(!Collision.blocked(map, Vec2(2.0, 2.0), 0.3))
    }
}
