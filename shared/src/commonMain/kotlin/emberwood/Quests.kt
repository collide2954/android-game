package emberwood

import kotlinx.serialization.Serializable

enum class QuestType(
    val title: String,
    val giver: NpcType,
    val story: String,
    val killTarget: MonsterType? = null,
    val collectItem: ItemType? = null,
    val needed: Int,
    val prerequisite: QuestType? = null,
    val rewardXp: Int,
    val rewardCoins: Int,
    val rewardPotions: Int = 0,
    val rewardItem: ItemType? = null,
) {
    SLIME_TROUBLE(
        "Slime Trouble", NpcType.ELDER_MARA,
        "Moss slimes are oozing onto the east road. Thin them out before they reach the well.",
        killTarget = MonsterType.SLIME, needed = 6, rewardXp = 80, rewardCoins = 20, rewardPotions = 2,
    ),
    LANTERN_OIL(
        "Lantern Oil", NpcType.WICK,
        "Glowcaps make the brightest oil. The slimes keep swallowing them. Get them back for me!",
        collectItem = ItemType.GLOWCAP, needed = 4, rewardXp = 100, rewardCoins = 25, rewardItem = ItemType.PATCHED_CLOAK,
    ),
    HOWLS_IN_THE_DARK(
        "Howls in the Dark", NpcType.ELDER_MARA,
        "Gloam wolves stalk the deep woods. Drive the pack back so travelers may pass.",
        killTarget = MonsterType.WOLF, needed = 5, prerequisite = SLIME_TROUBLE, rewardXp = 260, rewardCoins = 40, rewardItem = ItemType.WOLFHIDE_VEST,
    ),
    RESTLESS_DEAD(
        "Restless Dead", NpcType.BRAM,
        "Bone dust tempers steel like nothing else. The Ashen Graveyard has plenty, if you can take it.",
        collectItem = ItemType.BONE_DUST, needed = 6, prerequisite = HOWLS_IN_THE_DARK, rewardXp = 520, rewardCoins = 60, rewardItem = ItemType.GRAVECALLER_RELIC,
    ),
    HOLLOW_KING(
        "The Hollow King", NpcType.ELDER_MARA,
        "The Wraith in the Hollow drinks our light. End it, and Emberwood will glow again.",
        killTarget = MonsterType.HOLLOW_WRAITH, needed = 1, prerequisite = RESTLESS_DEAD, rewardXp = 1500, rewardCoins = 200, rewardPotions = 5, rewardItem = ItemType.WRAITHWEAVE,
    ),
}

enum class QuestStatus { ACTIVE, COMPLETED }

@Serializable
data class QuestState(val status: QuestStatus, val count: Int = 0)

@Serializable
data class CharacterRecord(
    val name: String,
    val cls: CharacterClass,
    val level: Int = 1,
    val xp: Int = 0,
    val coins: Int = 0,
    val potions: Int = 2,
    val weapon: ItemType? = null,
    val armor: ItemType? = null,
    val x: Double? = null,
    val y: Double? = null,
    val quests: Map<QuestType, QuestState> = emptyMap(),
    val items: Map<ItemType, Int> = emptyMap(),
)
