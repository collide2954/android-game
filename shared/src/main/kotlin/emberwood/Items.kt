package emberwood

enum class ItemKind { CONSUMABLE, QUEST, WEAPON, ARMOR }

enum class ItemType(
    val title: String,
    val kind: ItemKind,
    val tier: Int = 0,
    val attackBonus: Int = 0,
    val armorBonus: Int = 0,
    val hpBonus: Int = 0,
    val value: Int = 1,
) {
    HEALTH_POTION("Ember Draught", ItemKind.CONSUMABLE, value = 10),
    GLOWCAP("Glowcap", ItemKind.QUEST),
    BONE_DUST("Bone Dust", ItemKind.QUEST),
    WORN_BLADE("Worn Blade", ItemKind.WEAPON, tier = 1, attackBonus = 2, value = 6),
    WOLFBANE_EDGE("Wolfbane Edge", ItemKind.WEAPON, tier = 2, attackBonus = 5, value = 15),
    GRAVECALLER_RELIC("Gravecaller Relic", ItemKind.WEAPON, tier = 3, attackBonus = 9, value = 30),
    HOLLOW_FANG("Hollow Fang", ItemKind.WEAPON, tier = 4, attackBonus = 14, value = 60),
    PATCHED_CLOAK("Patched Cloak", ItemKind.ARMOR, tier = 1, armorBonus = 2, hpBonus = 10, value = 6),
    WOLFHIDE_VEST("Wolfhide Vest", ItemKind.ARMOR, tier = 2, armorBonus = 4, hpBonus = 25, value = 15),
    BONE_PLATE("Bone Plate", ItemKind.ARMOR, tier = 3, armorBonus = 7, hpBonus = 45, value = 30),
    WRAITHWEAVE("Wraithweave", ItemKind.ARMOR, tier = 4, armorBonus = 10, hpBonus = 70, value = 60),
}
