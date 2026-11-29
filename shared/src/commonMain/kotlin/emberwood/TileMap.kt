package emberwood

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
                if (isWalkable(nx, ny) && !seen[index(nx, ny)]) {
                    seen[index(nx, ny)] = true
                    queue.add(index(nx, ny))
                }
            }
        }
        return seen
    }

    companion object {
        private val NEIGHBORS = listOf(1 to 0, -1 to 0, 0 to 1, 0 to -1)
    }
}
