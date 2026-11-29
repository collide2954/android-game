package emberwood.client

import emberwood.Tile
import emberwood.TileMap
import emberwood.Zone
import kotlin.math.sqrt

class Atlas(val canvas: PixelCanvas, private val regions: Map<String, List<Region>>, val white: Region) {
    companion object {
        private const val CELL = 18
        private const val COLS = 16

        private fun hash(x: Int, y: Int): Int {
            var h = x * 73856093 xor y * 19349663
            h = (h xor (h ushr 13)) * 1274126177
            return (h xor (h ushr 16)) and 0x7FFFFFFF
        }

        fun build(): Atlas {
            val entries = mutableListOf<Pair<String, PixelCanvas>>()
            for (t in listOf(Tile.GRASS, Tile.DARK_GRASS, Tile.FLOWERS, Tile.MUSHROOMS, Tile.PATH, Tile.COBBLE, Tile.DIRT, Tile.WATER)) {
                for (v in 0 until 4) entries += t.name to Art.ground(t, v * 7 + 1, v * 13 + 2)
            }
            for (v in 0 until 3) entries += "RAMP" to Art.steps(v)
            for (v in 0 until 3) entries += "CLIFF" to Art.cliff(v, stone = false)
            for (v in 0 until 3) entries += "STONE" to Art.cliff(v, stone = true)
            entries += "WALL" to Art.wallFace(0)
            entries += "WINDOW" to Art.wallFace(1)
            entries += "DOOR" to Art.wallFace(2)
            for (v in 0 until 2) entries += "ROOF" to Art.ground(Tile.ROOF, v, v)
            val white = PixelCanvas(16, 16).apply { rect(0, 0, 16, 16, -1) }
            entries += "WHITE" to white
            val rows = (entries.size + COLS - 1) / COLS
            var height = 1
            while (height < rows * CELL) height *= 2
            val canvas = PixelCanvas(COLS * CELL, height)
            val map = LinkedHashMap<String, MutableList<Region>>()
            for ((i, e) in entries.withIndex()) {
                val (name, img) = e
                val cx = (i % COLS) * CELL
                val cy = (i / COLS) * CELL
                for (y in -1..16) for (x in -1..16) canvas[cx + 1 + x, cy + 1 + y] = img[x.coerceIn(0, 15), y.coerceIn(0, 15)]
                val w = canvas.width.toFloat()
                val h = canvas.height.toFloat()
                val r = Region((cx + 1 + 0.5f) / w, (cy + 1 + 0.5f) / h, (cx + 17 - 0.5f) / w, (cy + 17 - 0.5f) / h)
                map.getOrPut(name) { mutableListOf() } += r
            }
            return Atlas(canvas, map, map.getValue("WHITE").first())
        }
    }

    fun named(name: String, x: Int, y: Int): Region {
        val list = regions.getValue(name)
        return list[hash(x, y) % list.size]
    }

    fun top(t: Tile, x: Int, y: Int): Region = when (t) {
        Tile.WALL, Tile.ROOF -> named("ROOF", x, y)
        Tile.RAMP -> named("RAMP", x, y)
        Tile.TREE, Tile.ROCK, Tile.LANTERN -> named(Tile.GRASS.name, x, y)
        Tile.DEAD_TREE -> named(Tile.DARK_GRASS.name, x, y)
        Tile.GRAVE, Tile.FENCE -> named(Tile.DIRT.name, x, y)
        else -> named(t.name, x, y)
    }
}

object TerrainMesher {
    const val LEVEL = 0.6f
    const val WATER_SURFACE = 0.35f
    private const val WALL_HEIGHT = 1.5f

    private fun surfaceTile(map: TileMap, x: Int, y: Int): Tile = map[x, y]

    fun baseHeight(map: TileMap, x: Int, y: Int): Float {
        val h = map.height(x, y) * LEVEL
        return when (map[x, y]) {
            Tile.WATER -> h + WATER_SURFACE
            Tile.WALL -> h + WALL_HEIGHT
            Tile.ROOF -> h + if (map[x, y + 1] == Tile.ROOF) 2.4f else 2.0f
            else -> h
        }
    }

    fun cornerHeight(map: TileMap, x: Int, y: Int, cx: Int, cy: Int): Float {
        val base = baseHeight(map, x, y)
        if (map[x, y] != Tile.RAMP) return base
        val (dx, dy) = map.rampRise(x, y) ?: return base + LEVEL / 2
        val raised = when {
            dx > 0 -> cx == 1
            dx < 0 -> cx == 0
            dy > 0 -> cy == 1
            else -> cy == 0
        }
        return if (raised) base + LEVEL else base
    }

    private fun sideRegion(atlas: Atlas, map: TileMap, x: Int, y: Int, dx: Int, dy: Int): Region = when (map[x, y]) {
        Tile.WALL -> {
            val door = dy > 0 && map[x - 1, y] == Tile.WALL && map[x + 1, y] == Tile.WALL && map[x - 2, y] == Tile.WALL && map[x + 2, y] == Tile.WALL
            when {
                door -> atlas.named("DOOR", x, y)
                Art.isWindow(map, x, y) && dy != 0 -> atlas.named("WINDOW", x, y)
                else -> atlas.named("WALL", x, y)
            }
        }
        Tile.ROOF -> atlas.named("ROOF", x, y)
        else -> if (map.zoneAt(x, y) == Zone.GRAVEYARD || map.zoneAt(x, y) == Zone.HOLLOW) atlas.named("STONE", x, y) else atlas.named("CLIFF", x, y)
    }

    fun build(map: TileMap, x0: Int, y0: Int, w: Int, h: Int, atlas: Atlas = Atlas.build(), props: ((MeshBuilder, Int, Int) -> Unit)? = null): List<MeshData> {
        val b = MeshBuilder()
        for (ty in y0 until y0 + h) for (tx in x0 until x0 + w) {
            if (!map.inBounds(tx, ty)) continue
            val t = surfaceTile(map, tx, ty)
            val ground = Art.groundFor(t, map.zoneAt(tx, ty))
            val region = if (t == Tile.WALL || t == Tile.ROOF || t == Tile.RAMP || t == Tile.WATER) atlas.top(t, tx, ty) else atlas.top(ground, tx, ty)
            val sw = cornerHeight(map, tx, ty, 0, 1)
            val se = cornerHeight(map, tx, ty, 1, 1)
            val ne = cornerHeight(map, tx, ty, 1, 0)
            val nw = cornerHeight(map, tx, ty, 0, 0)
            val x = tx.toFloat()
            val z = ty.toFloat()
            val ex = 1f
            val ez = (nw - sw)
            val fx = (se - sw)
            val nx = -fx
            val nz = ez
            val len = sqrt(nx * nx + 1f + nz * nz)
            val rotate = if (t == Tile.RAMP) map.rampRise(tx, ty)?.let { (dx, dy) -> if (dx != 0) 1 else 0 } ?: 0 else 0
            b.quad(
                x, sw, z + 1, x + 1, se, z + 1, x + 1, ne, z, x, nw, z,
                nx / len, ex / len, nz / len, Colors3.WHITE, region.u1, region.v1, region.u2, region.v2, rotate,
            )
            side(b, atlas, map, tx, ty, 1, 0, se, ne)
            side(b, atlas, map, tx, ty, -1, 0, nw, sw)
            side(b, atlas, map, tx, ty, 0, 1, sw, se)
            side(b, atlas, map, tx, ty, 0, -1, ne, nw)
            props?.invoke(b, tx, ty)
        }
        return b.build()
    }

    private fun side(b: MeshBuilder, atlas: Atlas, map: TileMap, tx: Int, ty: Int, dx: Int, dy: Int, top0: Float, top1: Float) {
        val nxT = tx + dx
        val nyT = ty + dy
        if (!map.inBounds(nxT, nyT)) return
        val (c0, c1) = when {
            dx > 0 -> (0 to 1) to (0 to 0)
            dx < 0 -> (1 to 0) to (1 to 1)
            dy > 0 -> (0 to 0) to (1 to 0)
            else -> (1 to 1) to (0 to 1)
        }
        val bot0 = minOf(cornerHeight(map, nxT, nyT, c0.first, c0.second), top0)
        val bot1 = minOf(cornerHeight(map, nxT, nyT, c1.first, c1.second), top1)
        if (top0 - bot0 < 1e-4f && top1 - bot1 < 1e-4f) return
        val r = sideRegion(atlas, map, tx, ty, dx, dy)
        val shade = Colors3.pack(-1, if (dy != 0) 0.9f else 0.8f)
        val x = tx.toFloat()
        val z = ty.toFloat()
        when {
            dx > 0 -> b.quad(x + 1, bot0, z + 1, x + 1, bot1, z, x + 1, top1, z, x + 1, top0, z + 1, 1f, 0f, 0f, shade, r.u1, r.v1, r.u2, r.v2)
            dx < 0 -> b.quad(x, bot0, z, x, bot1, z + 1, x, top1, z + 1, x, top0, z, -1f, 0f, 0f, shade, r.u1, r.v1, r.u2, r.v2)
            dy > 0 -> b.quad(x, bot0, z + 1, x + 1, bot1, z + 1, x + 1, top1, z + 1, x, top0, z + 1, 0f, 0f, 1f, shade, r.u1, r.v1, r.u2, r.v2)
            else -> b.quad(x + 1, bot0, z, x, bot1, z, x, top1, z, x + 1, top0, z, 0f, 0f, -1f, shade, r.u1, r.v1, r.u2, r.v2)
        }
    }
}
