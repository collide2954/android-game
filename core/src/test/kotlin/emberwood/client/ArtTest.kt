package emberwood.client

import emberwood.CharacterClass
import emberwood.ItemType
import emberwood.MonsterType
import emberwood.NpcType
import emberwood.Tile
import emberwood.WorldGen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ArtTest {
    private fun PixelCanvas.opaque() = pixels.count { it != 0 }

    @Test
    fun outlineSurroundsShapes() {
        val c = PixelCanvas(5, 5)
        c[2, 2] = 0xFFFF0000.toInt()
        c.outline(Palette.OUTLINE)
        assertEquals(Palette.OUTLINE, c[1, 2])
        assertEquals(Palette.OUTLINE, c[2, 1])
        assertEquals(0, c[0, 0])
    }

    @Test
    fun flipsHorizontally() {
        val c = PixelCanvas(4, 1)
        c[0, 0] = 1
        assertEquals(1, c.flipped()[3, 0])
    }

    @Test
    fun everyClassHasTwoDistinctWalkFrames() {
        for (cls in CharacterClass.entries) {
            val frames = Art.hero(cls)
            assertEquals(2, frames.size)
            assertTrue(frames.all { it.opaque() > 60 }, "$cls too sparse")
            assertNotEquals(frames[0].pixels.toList(), frames[1].pixels.toList())
        }
    }

    @Test
    fun classesLookDifferent() {
        val looks = CharacterClass.entries.map { Art.hero(it)[0].pixels.toList() }.toSet()
        assertEquals(CharacterClass.entries.size, looks.size)
    }

    @Test
    fun everyMonsterAndNpcHasArt() {
        for (m in MonsterType.entries) assertTrue(Art.monster(m).all { it.opaque() > 30 }, "$m")
        for (n in NpcType.entries) assertTrue(Art.npc(n).all { it.opaque() > 60 }, "$n")
        assertTrue(Art.monster(MonsterType.HOLLOW_WRAITH)[0].width > Art.monster(MonsterType.SLIME)[0].width)
    }

    @Test
    fun everyItemHasAnIcon() {
        for (i in ItemType.entries) assertTrue(Art.item(i).opaque() > 10, "$i")
        assertTrue(Art.coin().opaque() > 10)
    }

    @Test
    fun mapRendersAtSixteenPixelsPerTile() {
        val world = WorldGen.generate()
        val canvas = Art.renderMap(world.map)
        assertEquals(world.map.width * Art.TILE, canvas.width)
        assertEquals(world.map.height * Art.TILE, canvas.height)
        assertTrue(canvas.pixels.none { it == 0 })
    }

    @Test
    fun tilesVaryButDeterministically() {
        val a = Art.tile(Tile.GRASS, 3, 4)
        assertEquals(a.pixels.toList(), Art.tile(Tile.GRASS, 3, 4).pixels.toList())
        assertNotEquals(a.pixels.toList(), Art.tile(Tile.GRASS, 9, 1).pixels.toList())
    }

    @Test
    fun lightIsBrightInCenterAndFadesOut() {
        val light = Art.light(32)
        val center = light[16, 16] ushr 24
        val edge = light[0, 16] ushr 24
        assertTrue(center > 200 && edge < 10)
    }
}
