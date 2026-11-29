package emberwood

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WorldGenTest {
    private val world = WorldGen.generate(WorldGen.DEFAULT_SEED)
    private val map = world.map

    @Test
    fun isDeterministicForSameSeed() {
        val other = WorldGen.generate(WorldGen.DEFAULT_SEED)
        assertTrue(map.tiles.contentEquals(other.map.tiles))
        assertEquals(world.spawns, other.spawns)
    }

    @Test
    fun differentSeedsProduceDifferentForests() {
        val other = WorldGen.generate(WorldGen.DEFAULT_SEED + 1)
        assertFalse(map.tiles.contentEquals(other.map.tiles))
    }

    @Test
    fun borderIsSolid() {
        for (x in 0 until map.width) {
            assertFalse(map.isWalkable(x, 0))
            assertFalse(map.isWalkable(x, map.height - 1))
        }
        for (y in 0 until map.height) {
            assertFalse(map.isWalkable(0, y))
            assertFalse(map.isWalkable(map.width - 1, y))
        }
    }

    @Test
    fun outOfBoundsIsSolid() {
        assertFalse(map.isWalkable(-1, 5))
        assertFalse(map.isWalkable(5, map.height))
    }

    @Test
    fun playerSpawnIsInsideSafeVillage() {
        val spawn = world.playerSpawn
        assertTrue(map.isWalkable(spawn.x.toInt(), spawn.y.toInt()))
        assertEquals(Zone.VILLAGE, map.zoneAt(spawn))
    }

    @Test
    fun everySpawnAndNpcIsReachableFromVillage() {
        val reachable = map.reachableFrom(world.playerSpawn.x.toInt(), world.playerSpawn.y.toInt())
        for (spawn in world.spawns) {
            assertTrue(reachable[spawn.tileIndex(map)], "unreachable ${spawn.type} at ${spawn.position}")
        }
        for (npc in world.npcs) {
            assertTrue(reachable[map.index(npc.position.x.toInt(), npc.position.y.toInt() + 1)], "npc ${npc.type} blocked")
        }
    }

    @Test
    fun monstersNeverSpawnInVillage() {
        assertTrue(world.spawns.isNotEmpty())
        for (spawn in world.spawns) assertFalse(map.zoneAt(spawn.position) == Zone.VILLAGE)
    }

    @Test
    fun containsEveryMonsterTypeAndOneBoss() {
        assertEquals(MonsterType.entries.toSet(), world.spawns.map { it.type }.toSet())
        assertEquals(1, world.spawns.count { it.type.boss })
    }

    @Test
    fun placesAllNpcsAndLanterns() {
        assertEquals(NpcType.entries.toSet(), world.npcs.map { it.type }.toSet())
        assertTrue(map.lanterns().size >= 6)
    }

    @Test
    fun zonesProgressEastward() {
        assertEquals(Zone.VILLAGE, map.zoneAt(world.playerSpawn))
        val boss = world.spawns.first { it.type.boss }
        assertEquals(Zone.HOLLOW, map.zoneAt(boss.position))
        val skeleton = world.spawns.first { it.type == MonsterType.SKELETON }
        assertEquals(Zone.GRAVEYARD, map.zoneAt(skeleton.position))
    }
}

class WorldGenElevationTest {
    private val world = WorldGen.generate(WorldGen.DEFAULT_SEED)
    private val map = world.map

    @Test
    fun graveyardSitsOnAHillAndTheHollowIsSunken() {
        val spawnHeight = map.height(world.playerSpawn.x.toInt(), world.playerSpawn.y.toInt())
        val boss = world.spawns.first { it.type.boss }.position
        val skeleton = world.spawns.first { it.type == MonsterType.SKELETON }.position
        kotlin.test.assertTrue(map.height(skeleton.x.toInt(), skeleton.y.toInt()) > spawnHeight)
        kotlin.test.assertTrue(map.height(boss.x.toInt(), boss.y.toInt()) < spawnHeight)
    }

    @Test
    fun terrainHasRampsAndEveryRampLeadsUp() {
        var ramps = 0
        for (y in 0 until map.height) for (x in 0 until map.width) {
            if (map[x, y] != Tile.RAMP) continue
            ramps++
            val h = map.height(x, y)
            val up = listOf(x + 1 to y, x - 1 to y, x to y + 1, x to y - 1).any { (nx, ny) -> map.height(nx, ny) == h + 1 }
            kotlin.test.assertTrue(up, "ramp at $x,$y has no higher neighbor")
        }
        kotlin.test.assertTrue(ramps >= 4, "ramps=$ramps")
    }

    @Test
    fun heightsStayWithinRange() {
        for (y in 0 until map.height) for (x in 0 until map.width) kotlin.test.assertTrue(map.height(x, y) in 0..TileMap.MAX_HEIGHT)
    }
}
