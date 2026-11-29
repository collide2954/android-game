package emberwood

import kotlin.math.ceil
import kotlin.math.floor

enum class Tile(val walkable: Boolean) {
    GRASS(true),
    DARK_GRASS(true),
    FLOWERS(true),
    MUSHROOMS(true),
    PATH(true),
    COBBLE(true),
    DIRT(true),
    WATER(false),
    TREE(false),
    DEAD_TREE(false),
    ROCK(false),
    WALL(false),
    ROOF(false),
    LANTERN(false),
    GRAVE(false),
    FENCE(false),
    RAMP(true),
}

enum class Zone(val title: String, val safe: Boolean) {
    VILLAGE("Emberwood Village", true),
    FOREST("Whispering Forest", false),
    GRAVEYARD("Ashen Graveyard", false),
    HOLLOW("The Hollow", false),
}

class TileMap(val width: Int, val height: Int) {
    val tiles = IntArray(width * height)
    val zones = IntArray(width * height)
    val heights = IntArray(width * height)

    fun inBounds(x: Int, y: Int) = x in 0 until width && y in 0 until height

    fun index(x: Int, y: Int) = y * width + x

    operator fun get(x: Int, y: Int): Tile = if (inBounds(x, y)) Tile.entries[tiles[index(x, y)]] else Tile.TREE

    operator fun set(x: Int, y: Int, tile: Tile) {
        if (inBounds(x, y)) tiles[index(x, y)] = tile.ordinal
    }

    fun isWalkable(x: Int, y: Int) = inBounds(x, y) && this[x, y].walkable

    fun zoneAt(x: Int, y: Int): Zone = if (inBounds(x, y)) Zone.entries[zones[index(x, y)]] else Zone.FOREST

    fun zoneAt(p: Vec2): Zone = zoneAt(p.x.toInt(), p.y.toInt())

    fun setZone(x: Int, y: Int, zone: Zone) {
        if (inBounds(x, y)) zones[index(x, y)] = zone.ordinal
    }

    fun height(x: Int, y: Int): Int = if (inBounds(x, y)) heights[index(x, y)] else 0

    fun setHeight(x: Int, y: Int, h: Int) {
        if (inBounds(x, y)) heights[index(x, y)] = h.coerceIn(0, MAX_HEIGHT)
    }

    fun span(x: Int, y: Int): IntRange {
        val h = height(x, y)
        return if (this[x, y] == Tile.RAMP) h..h + 1 else h..h
    }

    fun connects(a: IntRange, b: IntRange) = a.first <= b.last && b.first <= a.last

    fun passable(fx: Int, fy: Int, tx: Int, ty: Int) = isWalkable(tx, ty) && connects(span(fx, fy), span(tx, ty))

    fun rampRise(x: Int, y: Int): Pair<Int, Int>? {
        if (this[x, y] != Tile.RAMP) return null
        val h = height(x, y)
        return NEIGHBORS.firstOrNull { (dx, dy) -> isWalkable(x + dx, y + dy) && height(x + dx, y + dy) == h + 1 }
            ?: NEIGHBORS.firstOrNull { (dx, dy) -> height(x + dx, y + dy) == h + 1 }
    }

    fun surfaceHeight(p: Vec2): Double {
        val tx = floor(p.x).toInt()
        val ty = floor(p.y).toInt()
        val h = height(tx, ty).toDouble()
        if (this[tx, ty] != Tile.RAMP) return h
        val (dx, dy) = rampRise(tx, ty) ?: return h + 0.5
        val fx = p.x - tx
        val fy = p.y - ty
        val t = when {
            dx > 0 -> fx
            dx < 0 -> 1 - fx
            dy > 0 -> fy
            else -> 1 - fy
        }
        return h + t.coerceIn(0.0, 1.0)
    }

    fun levelAt(p: Vec2): Int = floor(surfaceHeight(p) + 0.5).toInt()

    fun lineOfSight(a: Vec2, b: Vec2): Boolean {
        val level = maxOf(surfaceHeight(a), surfaceHeight(b)) + 0.01
        val ax = floor(a.x).toInt()
        val ay = floor(a.y).toInt()
        val bx = floor(b.x).toInt()
        val by = floor(b.y).toInt()
        val steps = ceil(a.distanceTo(b) / 0.2).toInt()
        for (i in 1 until steps) {
            val p = a.lerp(b, i.toDouble() / steps)
            val tx = floor(p.x).toInt()
            val ty = floor(p.y).toInt()
            if ((tx == ax && ty == ay) || (tx == bx && ty == by)) continue
            val t = this[tx, ty]
            if (t == Tile.WALL || t == Tile.ROOF) return false
            if (height(tx, ty) > level) return false
        }
        return true
    }

    fun lanterns(): List<Pair<Int, Int>> {
        val result = mutableListOf<Pair<Int, Int>>()
        for (y in 0 until height) for (x in 0 until width) if (this[x, y] == Tile.LANTERN) result += x to y
        return result
    }

    fun reachableFrom(sx: Int, sy: Int): BooleanArray {
        val seen = BooleanArray(width * height)
        if (!isWalkable(sx, sy)) return seen
        val queue = ArrayDeque<Int>()
        seen[index(sx, sy)] = true
        queue.add(index(sx, sy))
        while (queue.isNotEmpty()) {
            val i = queue.removeFirst()
            val x = i % width
            val y = i / width
            for ((dx, dy) in NEIGHBORS) {
                val nx = x + dx
                val ny = y + dy
                if (passable(x, y, nx, ny) && !seen[index(nx, ny)]) {
                    seen[index(nx, ny)] = true
                    queue.add(index(nx, ny))
                }
            }
        }
        return seen
    }

    companion object {
        const val MAX_HEIGHT = 4
        val NEIGHBORS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
    }
}
