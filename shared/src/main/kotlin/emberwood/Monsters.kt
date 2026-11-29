package emberwood

data class Drop(val item: ItemType, val chance: Double, val questOnly: Boolean = false)

enum class MonsterType(
    val title: String,
    val level: Int,
    val maxHp: Int,
    val attack: Int,
    val armor: Int,
    val speed: Double,
    val aggroRange: Double,
    val attackRange: Double,
    val attackCooldown: Double,
    val xp: Int,
    val respawnSeconds: Double,
    val radius: Double,
    val coins: IntRange,
    val drops: List<Drop>,
    val boss: Boolean = false,
) {
    SLIME(
        "Moss Slime", 1, 32, 4, 0, 2.2, 4.0, 1.0, 1.4, 14, 8.0, 0.35, 1..3,
        listOf(Drop(ItemType.GLOWCAP, 0.6, questOnly = true), Drop(ItemType.HEALTH_POTION, 0.08), Drop(ItemType.WORN_BLADE, 0.05), Drop(ItemType.PATCHED_CLOAK, 0.05)),
    ),
    WOLF(
        "Gloam Wolf", 4, 75, 9, 2, 4.0, 6.0, 1.1, 1.1, 36, 12.0, 0.4, 3..7,
        listOf(Drop(ItemType.HEALTH_POTION, 0.12), Drop(ItemType.WOLFBANE_EDGE, 0.06), Drop(ItemType.WOLFHIDE_VEST, 0.06)),
    ),
    SKELETON(
        "Restless Bones", 7, 140, 15, 5, 3.0, 6.0, 1.2, 1.3, 70, 14.0, 0.4, 6..12,
        listOf(Drop(ItemType.BONE_DUST, 0.65, questOnly = true), Drop(ItemType.HEALTH_POTION, 0.15), Drop(ItemType.GRAVECALLER_RELIC, 0.05), Drop(ItemType.BONE_PLATE, 0.05)),
    ),
    SKELETON_ARCHER(
        "Bone Archer", 8, 95, 13, 3, 2.8, 8.0, 6.0, 1.8, 75, 14.0, 0.4, 6..12,
        listOf(Drop(ItemType.BONE_DUST, 0.65, questOnly = true), Drop(ItemType.HEALTH_POTION, 0.15), Drop(ItemType.GRAVECALLER_RELIC, 0.05)),
    ),
    HOLLOW_WRAITH(
        "The Hollow Wraith", 12, 2600, 30, 8, 3.2, 9.0, 2.0, 1.6, 900, 90.0, 0.9, 120..200,
        listOf(Drop(ItemType.HOLLOW_FANG, 0.5), Drop(ItemType.WRAITHWEAVE, 0.5), Drop(ItemType.HEALTH_POTION, 1.0)),
        boss = true,
    ),
}

enum class NpcType(val title: String, val greeting: String) {
    ELDER_MARA("Elder Mara", "The lanterns burn low, traveler. The forest grows bolder each night."),
    WICK("Wick the Lamplighter", "Keep to the light! Well... unless you're fetching me something."),
    BRAM("Bram the Smith", "Need an Ember Draught? Ten coins, and worth every one."),
}

data class SpawnPoint(val type: MonsterType, val position: Vec2) {
    fun tileIndex(map: TileMap) = map.index(position.x.toInt(), position.y.toInt())
}

data class NpcPlacement(val type: NpcType, val position: Vec2)
