package emberwood.client

import emberwood.Tile
import emberwood.TileMap
import emberwood.WorldGen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class TerrainTest {
    private fun flat(w: Int, h: Int) = TileMap(w, h).apply { for (y in 0 until h) for (x in 0 until w) this[x, y] = Tile.GRASS }

    @Test
    fun flatGroundIsOneQuadPerTile() {
        val parts = TerrainMesher.build(flat(2, 2), 0, 0, 2, 2)
        assertEquals(4 * 4, parts.sumOf { it.vertexCount })
    }

    @Test
    fun cliffsGetSideWalls() {
        val map = flat(2, 1).apply { setHeight(1, 0, 2) }
        val parts = TerrainMesher.build(map, 0, 0, 2, 1)
        assertEquals((2 + 1) * 4, parts.sumOf { it.vertexCount })
    }

    @Test
    fun cornerHeightsFollowRamps() {
        val map = flat(3, 1).apply { setHeight(2, 0, 1); this[1, 0] = Tile.RAMP }
        assertEquals(0f, TerrainMesher.cornerHeight(map, 1, 0, 0, 0))
        assertEquals(TerrainMesher.LEVEL, TerrainMesher.cornerHeight(map, 1, 0, 1, 0))
    }

    @Test
    fun atlasHasARegionForEveryGroundAndAWhitePixel() {
        val atlas = Atlas.build()
        for (t in Tile.entries) assertTrue(atlas.top(t, 0, 0).let { it.u2 > it.u1 && it.v2 > it.v1 }, "$t")
        val white = atlas.white
        val px = atlas.canvas[(white.u1 * atlas.canvas.width).toInt() + 1, (white.v1 * atlas.canvas.height).toInt() + 1]
        assertEquals(-1, px)
    }

    @Test
    fun wholeWorldChunkBuildsWithinLimits() {
        val world = WorldGen.generate()
        val parts = TerrainMesher.build(world.map, 16, 32, 8, 8)
        assertTrue(parts.isNotEmpty())
        assertTrue(parts.all { it.vertexCount <= MeshBuilder.MAX_VERTICES })
    }
}
