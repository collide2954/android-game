package emberwood

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ElevationTest {
    private fun plateau(withRamp: Boolean): TileMap {
        val map = TileMap(20, 10)
        for (y in 0 until 10) for (x in 0 until 20) {
            map[x, y] = if (x == 0 || y == 0 || x == 19 || y == 9) Tile.TREE else Tile.GRASS
            map.setHeight(x, y, if (x >= 10) 2 else 1)
        }
        if (withRamp) map[9, 5] = Tile.RAMP
        return map
    }

    @Test
    fun rampsSpanTwoLevels() {
        val map = plateau(withRamp = true)
        assertEquals(1..1, map.span(5, 5))
        assertEquals(1..2, map.span(9, 5))
        assertEquals(2..2, map.span(12, 5))
    }

    @Test
    fun cliffsSplitReachabilityUntilARampConnectsThem() {
        assertFalse(plateau(false).reachableFrom(3, 3)[plateau(false).index(15, 5)])
        val ramped = plateau(true)
        assertTrue(ramped.reachableFrom(3, 3)[ramped.index(15, 5)])
    }

    @Test
    fun cannotWalkUpACliff() {
        val map = plateau(false)
        val end = Collision.move(map, Vec2(8.5, 3.5), Vec2(3.0, 0.0), 0.35)
        assertTrue(end.x < 10.0 - 0.3, "x=${end.x}")
    }

    @Test
    fun cannotStepOffACliffEither() {
        val map = plateau(false)
        val end = Collision.move(map, Vec2(11.5, 3.5), Vec2(-3.0, 0.0), 0.35)
        assertTrue(end.x > 10.0 + 0.3, "x=${end.x}")
    }

    @Test
    fun rampsLetYouClimbAndDescend() {
        val map = plateau(true)
        val up = Collision.move(map, Vec2(8.5, 5.5), Vec2(4.0, 0.0), 0.35)
        assertEquals(12.5, up.x, 1e-9)
        val down = Collision.move(map, Vec2(12.5, 5.5), Vec2(-4.0, 0.0), 0.35)
        assertEquals(8.5, down.x, 1e-9)
    }

    @Test
    fun surfaceHeightSlopesAlongRamp() {
        val map = plateau(true)
        assertEquals(1.0, map.surfaceHeight(Vec2(5.5, 5.5)))
        assertEquals(2.0, map.surfaceHeight(Vec2(12.5, 5.5)))
        val mid = map.surfaceHeight(Vec2(9.5, 5.5))
        assertTrue(mid > 1.3 && mid < 1.7, "mid=$mid")
        assertEquals(2, map.levelAt(Vec2(9.95, 5.5)))
    }

    @Test
    fun hillsBlockLineOfSightButHighGroundSeesDown() {
        val map = TileMap(20, 5)
        for (y in 0 until 5) for (x in 0 until 20) map[x, y] = Tile.GRASS
        assertTrue(map.lineOfSight(Vec2(2.5, 2.5), Vec2(17.5, 2.5)))
        map.setHeight(10, 2, 2)
        assertFalse(map.lineOfSight(Vec2(2.5, 2.5), Vec2(17.5, 2.5)))
        for (x in 0..5) map.setHeight(x, 2, 2)
        assertTrue(map.lineOfSight(Vec2(2.5, 2.5), Vec2(17.5, 2.5)))
    }

    @Test
    fun wallsBlockLineOfSightTreesDoNot() {
        val map = TileMap(20, 5)
        for (y in 0 until 5) for (x in 0 until 20) map[x, y] = Tile.GRASS
        map[10, 2] = Tile.TREE
        assertTrue(map.lineOfSight(Vec2(2.5, 2.5), Vec2(17.5, 2.5)))
        map[10, 2] = Tile.WALL
        assertFalse(map.lineOfSight(Vec2(2.5, 2.5), Vec2(17.5, 2.5)))
    }

    @Test
    fun highGroundHitsHarder() {
        assertEquals(1.0, Combat.elevationMultiplier(attackerLevel = 1, targetLevel = 1))
        assertEquals(Combat.HIGH_GROUND_BONUS, Combat.elevationMultiplier(attackerLevel = 2, targetLevel = 1))
        assertEquals(1.0, Combat.elevationMultiplier(attackerLevel = 1, targetLevel = 3))
    }

    @Test
    fun pathfinderRoutesAroundCliffsViaRamp() {
        val map = plateau(true)
        val path = Pathfinder.find(map, 3, 2, 15, 7)
        assertNotNull(path)
        assertTrue(path.any { (x, y) -> x == 9 && y == 5 }, "must use the ramp: $path")
        assertEquals(15 to 7, path.last())
    }

    @Test
    fun pathfinderGivesUpWhenUnreachable() {
        assertNull(Pathfinder.find(plateau(false), 3, 2, 15, 7))
    }

    @Test
    fun pathfinderDoesNotCutCorners() {
        val map = TileMap(6, 6)
        for (y in 0 until 6) for (x in 0 until 6) map[x, y] = Tile.GRASS
        map[2, 1] = Tile.ROCK
        map[1, 2] = Tile.ROCK
        val path = Pathfinder.find(map, 1, 1, 2, 2)!!
        assertTrue(path.size > 1)
    }
}
