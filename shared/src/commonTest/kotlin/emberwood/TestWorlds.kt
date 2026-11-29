package emberwood

object TestWorlds {
    val spawn = Vec2(4.5, 15.5)

    fun generated(): GeneratedWorld {
        val map = TileMap(40, 30)
        for (y in 0 until 30) for (x in 0 until 40) {
            map[x, y] = if (x == 0 || y == 0 || x == 39 || y == 29) Tile.TREE else Tile.GRASS
            map.setZone(x, y, if (x < 8) Zone.VILLAGE else Zone.FOREST)
        }
        map[20, 5] = Tile.WALL
        val npcs = listOf(
            NpcPlacement(NpcType.ELDER_MARA, Vec2(4.5, 12.5)),
            NpcPlacement(NpcType.WICK, Vec2(4.5, 19.5)),
            NpcPlacement(NpcType.BRAM, Vec2(2.5, 15.5)),
        )
        return GeneratedWorld(map, spawn, emptyList(), npcs)
    }

    fun world(seed: Long = 7) = World(generated(), seed)
}

fun World.step(seconds: Double): List<WorldEvent> {
    val events = mutableListOf<WorldEvent>()
    var t = 0.0
    while (t < seconds - 1e-9) {
        events += tick(World.TICK)
        t += World.TICK
    }
    return events
}

fun World.joinAs(cls: CharacterClass, name: String = "Hero", level: Int = 1): Int =
    join(CharacterRecord(name = name, cls = cls, level = level))
