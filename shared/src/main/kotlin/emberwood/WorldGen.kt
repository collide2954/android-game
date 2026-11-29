package emberwood

import kotlin.math.abs
import kotlin.math.sign
import kotlin.random.Random

class GeneratedWorld(
    val map: TileMap,
    val playerSpawn: Vec2,
    val spawns: List<SpawnPoint>,
    val npcs: List<NpcPlacement>,
)

object WorldGen {
    const val DEFAULT_SEED = 1337L
    const val WIDTH = 112
    const val HEIGHT = 80

    private const val VILLAGE_EDGE = 32
    private val plaza = 18 to 40
    private val hollow = 98 to 60
    private const val HOLLOW_RADIUS = 9
    private val graveyardX = 64..92
    private val graveyardY = 6..28

    fun generate(seed: Long = DEFAULT_SEED): GeneratedWorld {
        val rng = Random(seed)
        val map = TileMap(WIDTH, HEIGHT)
        assignZones(map)
        growForest(map, rng)
        buildVillage(map, rng)
        buildGraveyard(map, rng)
        buildHollow(map)
        carveRoads(map, rng)
        placeLanterns(map)
        scatterDecor(map, rng)
        frame(map)
        val spawn = Vec2(plaza.first + 0.5, plaza.second + 0.5)
        raiseTerrain(map, rng)
        rampRoads(map)
        connectRegions(map, spawn)
        sealUnreachable(map, spawn)
        val npcs = listOf(
            NpcPlacement(NpcType.ELDER_MARA, Vec2(18.5, 36.5)),
            NpcPlacement(NpcType.WICK, Vec2(22.5, 43.5)),
            NpcPlacement(NpcType.BRAM, Vec2(14.5, 43.5)),
        )
        return GeneratedWorld(map, spawn, placeSpawns(map, rng, spawn), npcs)
    }

    private fun inHollow(x: Int, y: Int, extra: Int = 0): Boolean {
        val dx = x - hollow.first
        val dy = y - hollow.second
        val r = HOLLOW_RADIUS + extra
        return dx * dx + dy * dy <= r * r
    }

    private fun assignZones(map: TileMap) {
        for (y in 0 until map.height) for (x in 0 until map.width) {
            val zone = when {
                x < VILLAGE_EDGE -> Zone.VILLAGE
                inHollow(x, y, 3) -> Zone.HOLLOW
                x in graveyardX && y in graveyardY -> Zone.GRAVEYARD
                else -> Zone.FOREST
            }
            map.setZone(x, y, zone)
        }
    }

    private fun growForest(map: TileMap, rng: Random) {
        var trees = BooleanArray(map.width * map.height) { i ->
            val x = i % map.width
            val p = if (x < VILLAGE_EDGE) 0.47 else 0.47 + 0.04 * (x - VILLAGE_EDGE) / (map.width - VILLAGE_EDGE)
            rng.nextDouble() < p
        }
        repeat(3) {
            val next = BooleanArray(trees.size)
            for (y in 0 until map.height) for (x in 0 until map.width) {
                var n = 0
                for (dy in -1..1) for (dx in -1..1) {
                    if (dx == 0 && dy == 0) continue
                    val nx = x + dx
                    val ny = y + dy
                    if (!map.inBounds(nx, ny) || trees[map.index(nx, ny)]) n++
                }
                val self = trees[map.index(x, y)]
                next[map.index(x, y)] = n >= 5 || (self && n >= 4)
            }
            trees = next
        }
        for (y in 0 until map.height) for (x in 0 until map.width) {
            map[x, y] = if (trees[map.index(x, y)]) Tile.TREE else Tile.GRASS
        }
    }

    private fun fill(map: TileMap, xs: IntRange, ys: IntRange, tile: Tile) {
        for (y in ys) for (x in xs) map[x, y] = tile
    }

    private fun buildVillage(map: TileMap, rng: Random) {
        val (cx, cy) = plaza
        for (y in cy - 15..cy + 15) for (x in cx - 14..cx + 14) {
            val dx = (x - cx) / 14.0
            val dy = (y - cy) / 15.0
            if (dx * dx + dy * dy <= 1.0) map[x, y] = if (rng.nextDouble() < 0.06) Tile.FLOWERS else Tile.GRASS
        }
        for (y in cy - 6..cy + 6) for (x in cx - 6..cx + 6) {
            val dx = x - cx
            val dy = y - cy
            if (dx * dx + dy * dy <= 36) map[x, y] = Tile.COBBLE
        }
        for ((hx, hy) in listOf(7 to 29, 25 to 29, 7 to 47, 25 to 47)) {
            fill(map, hx until hx + 5, hy until hy + 2, Tile.ROOF)
            fill(map, hx until hx + 5, hy + 2 until hy + 4, Tile.WALL)
        }
        for (y in 56..66) for (x in 9..25) {
            val dx = (x - 17) / 7.0
            val dy = (y - 61) / 4.5
            if (dx * dx + dy * dy <= 1.0) map[x, y] = Tile.WATER
        }
        map[10, 39] = Tile.ROCK
        map[26, 41] = Tile.ROCK
    }

    private fun buildGraveyard(map: TileMap, rng: Random) {
        fill(map, graveyardX, graveyardY, Tile.DIRT)
        for (x in graveyardX) {
            map[x, graveyardY.first] = Tile.FENCE
            map[x, graveyardY.last] = Tile.FENCE
        }
        for (y in graveyardY) {
            map[graveyardX.first, y] = Tile.FENCE
            map[graveyardX.last, y] = Tile.FENCE
        }
        for (x in 76..79) map[x, graveyardY.last] = Tile.DIRT
        for (y in graveyardY.first + 3 until graveyardY.last - 2 step 3) {
            for (x in graveyardX.first + 3 until graveyardX.last - 2 step 3) {
                if (x in 75..80) continue
                if (rng.nextDouble() < 0.7) map[x, y] = Tile.GRAVE
            }
        }
        for (y in graveyardY.first + 1 until graveyardY.last) for (x in graveyardX.first + 1 until graveyardX.last) {
            if (map[x, y] == Tile.DIRT && rng.nextDouble() < 0.04) map[x, y] = Tile.DEAD_TREE
        }
    }

    private fun buildHollow(map: TileMap) {
        val (cx, cy) = hollow
        for (y in cy - HOLLOW_RADIUS - 1..cy + HOLLOW_RADIUS + 1) for (x in cx - HOLLOW_RADIUS - 1..cx + HOLLOW_RADIUS + 1) {
            val dx = x - cx
            val dy = y - cy
            val d2 = dx * dx + dy * dy
            when {
                d2 <= HOLLOW_RADIUS * HOLLOW_RADIUS -> map[x, y] = Tile.DARK_GRASS
                d2 <= (HOLLOW_RADIUS + 1) * (HOLLOW_RADIUS + 1) -> map[x, y] = if (x < cx - 6 && abs(dy) <= 1) Tile.DARK_GRASS else Tile.DEAD_TREE
            }
        }
    }

    private fun carve(map: TileMap, x: Int, y: Int, radius: Int) {
        for (dy in -radius..radius) for (dx in -radius..radius) {
            val t = map[x + dx, y + dy]
            if (!map.inBounds(x + dx, y + dy)) continue
            if (t == Tile.TREE || t == Tile.GRASS || t == Tile.FLOWERS || t == Tile.DEAD_TREE && map.zoneAt(x + dx, y + dy) != Zone.HOLLOW) {
                map[x + dx, y + dy] = Tile.PATH
            }
        }
    }

    private fun road(map: TileMap, rng: Random, from: Pair<Int, Int>, to: Pair<Int, Int>, wiggle: Boolean) {
        var x = from.first
        var y = from.second
        carve(map, x, y, 1)
        var guard = 0
        while ((x != to.first || y != to.second) && guard++ < 1000) {
            val dx = to.first - x
            val dy = to.second - y
            val horizontal = abs(dx) > abs(dy) || (abs(dx) == abs(dy) && rng.nextBoolean())
            if (wiggle && rng.nextDouble() < 0.25) {
                if (horizontal) y += if (rng.nextBoolean()) 1 else -1 else x += if (rng.nextBoolean()) 1 else -1
            } else if (horizontal) {
                x += dx.sign
            } else {
                y += dy.sign
            }
            carve(map, x, y, 1)
        }
    }

    private fun carveRoads(map: TileMap, rng: Random) {
        road(map, rng, 24 to 40, 50 to 40, wiggle = false)
        road(map, rng, 50 to 40, 77 to 34, wiggle = true)
        road(map, rng, 77 to 34, 77 to 26, wiggle = false)
        road(map, rng, 50 to 40, 84 to 60, wiggle = true)
        road(map, rng, 84 to 60, 89 to 60, wiggle = false)
        road(map, rng, 12 to 40, 4 to 40, wiggle = false)
        road(map, rng, 18 to 46, 18 to 54, wiggle = false)
    }

    private fun placeLanterns(map: TileMap) {
        val spots = listOf(13 to 35, 23 to 35, 13 to 45, 23 to 45, 30 to 37, 38 to 37, 46 to 37, 74 to 30, 81 to 30)
        for ((x, y) in spots) if (map[x, y] != Tile.PATH) map[x, y] = Tile.LANTERN
    }

    private fun scatterDecor(map: TileMap, rng: Random) {
        for (y in 0 until map.height) for (x in 0 until map.width) {
            if (map[x, y] != Tile.GRASS) continue
            val r = rng.nextDouble()
            val zone = map.zoneAt(x, y)
            map[x, y] = when {
                zone == Zone.FOREST && r < 0.03 -> Tile.MUSHROOMS
                zone == Zone.FOREST && r < 0.05 -> Tile.ROCK
                zone == Zone.FOREST && r < 0.12 -> Tile.DARK_GRASS
                r < 0.02 -> Tile.FLOWERS
                else -> Tile.GRASS
            }
        }
    }

    private fun frame(map: TileMap) {
        for (x in 0 until map.width) for (t in 0..1) {
            map[x, t] = Tile.TREE
            map[x, map.height - 1 - t] = Tile.TREE
        }
        for (y in 0 until map.height) for (t in 0..1) {
            map[t, y] = Tile.TREE
            map[map.width - 1 - t, y] = Tile.TREE
        }
    }

    private fun sealUnreachable(map: TileMap, spawn: Vec2) {
        val reachable = map.reachableFrom(spawn.x.toInt(), spawn.y.toInt())
        for (y in 0 until map.height) for (x in 0 until map.width) {
            if (map.isWalkable(x, y) && !reachable[map.index(x, y)]) {
                map[x, y] = if (map.zoneAt(x, y) == Zone.GRAVEYARD) Tile.GRAVE else Tile.TREE
            }
        }
    }

    private fun open(map: TileMap, x: Int, y: Int): Boolean {
        val h = map.height(x, y)
        for (dy in -1..1) for (dx in -1..1) {
            if (!map.isWalkable(x + dx, y + dy) || map[x + dx, y + dy] == Tile.RAMP || map.height(x + dx, y + dy) != h) return false
        }
        return true
    }

    private fun raiseTerrain(map: TileMap, rng: Random) {
        val cell = 9
        val gw = map.width / cell + 2
        val gh = map.height / cell + 2
        val grid = DoubleArray(gw * gh) { rng.nextDouble() }
        fun noise(x: Int, y: Int): Double {
            val gx = x / cell
            val gy = y / cell
            val fx = (x % cell) / cell.toDouble()
            val fy = (y % cell) / cell.toDouble()
            fun g(ix: Int, iy: Int) = grid[iy * gw + ix]
            val top = g(gx, gy) * (1 - fx) + g(gx + 1, gy) * fx
            val bottom = g(gx, gy + 1) * (1 - fx) + g(gx + 1, gy + 1) * fx
            return top * (1 - fy) + bottom * fy
        }
        for (y in 0 until map.height) for (x in 0 until map.width) {
            val n = noise(x, y)
            var h = when (map.zoneAt(x, y)) {
                Zone.VILLAGE -> 1
                Zone.GRAVEYARD -> 3
                Zone.HOLLOW -> 1
                Zone.FOREST -> 1 + (if (n > 0.55) 1 else 0) + (if (n > 0.8) 1 else 0)
            }
            val gdx = maxOf(graveyardX.first - x, 0, x - graveyardX.last)
            val gdy = maxOf(graveyardY.first - y, 0, y - graveyardY.last)
            if (gdx + gdy in 1..3) h = maxOf(h, 2)
            if (map.zoneAt(x, y) == Zone.VILLAGE && x >= VILLAGE_EDGE - 3) h = minOf(h, 1)
            if (inHollow(x, y)) h = 0
            if (map[x, y] == Tile.WATER) h = 0
            map.setHeight(x, y, h)
        }
        var changed = true
        while (changed) {
            changed = false
            for (y in 0 until map.height) for (x in 0 until map.width) {
                if (map[x, y] == Tile.WATER) continue
                val lowest = TileMap.NEIGHBORS.minOf { (dx, dy) ->
                    if (map.inBounds(x + dx, y + dy) && map[x + dx, y + dy] != Tile.WATER) map.height(x + dx, y + dy) else 99
                }
                if (map.height(x, y) > lowest + 1) {
                    map.setHeight(x, y, lowest + 1)
                    changed = true
                }
            }
        }
    }

    private val rampable = setOf(Tile.PATH, Tile.GRASS, Tile.DARK_GRASS, Tile.DIRT, Tile.FLOWERS, Tile.MUSHROOMS)

    private fun rampRoads(map: TileMap) {
        val ramps = mutableListOf<Pair<Int, Int>>()
        for (y in 0 until map.height) for (x in 0 until map.width) {
            if (map[x, y] != Tile.PATH) continue
            val h = map.height(x, y)
            val up = TileMap.NEIGHBORS.any { (dx, dy) ->
                val t = map[x + dx, y + dy]
                t.walkable && t != Tile.RAMP && map.height(x + dx, y + dy) == h + 1 && (t == Tile.PATH || t == Tile.DIRT || t == Tile.DARK_GRASS)
            }
            if (up) ramps += x to y
        }
        for ((x, y) in ramps) map[x, y] = Tile.RAMP
    }

    private fun connectRegions(map: TileMap, spawn: Vec2) {
        repeat(80) {
            val reachable = map.reachableFrom(spawn.x.toInt(), spawn.y.toInt())
            var placed = false
            val done = HashSet<Int>()
            for (y in 1 until map.height - 1) for (x in 1 until map.width - 1) {
                val i = map.index(x, y)
                if (!map.isWalkable(x, y) || reachable[i] || i in done) continue
                val region = map.reachableFrom(x, y)
                var size = 0
                for (j in region.indices) if (region[j]) {
                    size++
                    done += j
                }
                if (size < 6) continue
                candidates@ for (j in region.indices) {
                    if (!region[j]) continue
                    val rx = j % map.width
                    val ry = j / map.width
                    for ((dx, dy) in TileMap.NEIGHBORS) {
                        val nx = rx + dx
                        val ny = ry + dy
                        if (!map.isWalkable(nx, ny) || !reachable[map.index(nx, ny)]) continue
                        val hr = map.height(rx, ry)
                        val hn = map.height(nx, ny)
                        if (abs(hr - hn) != 1) continue
                        val (lx, ly) = if (hr < hn) rx to ry else nx to ny
                        if (map[lx, ly] !in rampable) continue
                        map[lx, ly] = Tile.RAMP
                        placed = true
                        break@candidates
                    }
                }
            }
            if (!placed) return
        }
    }

    private fun placeSpawns(map: TileMap, rng: Random, playerSpawn: Vec2): List<SpawnPoint> {
        val result = mutableListOf<SpawnPoint>()
        fun pick(type: MonsterType, count: Int, accept: (Int, Int) -> Boolean) {
            val candidates = mutableListOf<Pair<Int, Int>>()
            for (y in 0 until map.height) for (x in 0 until map.width) {
                if (open(map, x, y) && map[x, y] != Tile.PATH && accept(x, y)) candidates += x to y
            }
            candidates.shuffle(rng)
            val chosen = mutableListOf<Pair<Int, Int>>()
            for (c in candidates) {
                if (chosen.size >= count) break
                if (chosen.all { abs(it.first - c.first) + abs(it.second - c.second) >= 4 }) chosen += c
            }
            for ((x, y) in chosen) result += SpawnPoint(type, Vec2(x + 0.5, y + 0.5))
        }
        pick(MonsterType.SLIME, 16) { x, y -> map.zoneAt(x, y) == Zone.FOREST && x in 34..56 }
        pick(MonsterType.WOLF, 12) { x, y -> map.zoneAt(x, y) == Zone.FOREST && x in 57..86 }
        pick(MonsterType.SKELETON, 10) { x, y -> map.zoneAt(x, y) == Zone.GRAVEYARD }
        pick(MonsterType.SKELETON_ARCHER, 6) { x, y -> map.zoneAt(x, y) == Zone.GRAVEYARD && y < 20 }
        result += SpawnPoint(MonsterType.HOLLOW_WRAITH, Vec2(hollow.first + 0.5, hollow.second + 0.5))
        return result.filter { it.position.distanceTo(playerSpawn) > 10 }
    }
}
