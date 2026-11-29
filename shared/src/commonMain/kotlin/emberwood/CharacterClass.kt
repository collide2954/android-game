package emberwood

enum class SkillType(val title: String, val cooldown: Double, val range: Double, val description: String) {
    SHIELD_BASH("Shield Bash", 6.0, 1.8, "Slam a foe, stunning it"),
    BULWARK("Bulwark", 14.0, 5.0, "Halve damage taken and taunt nearby foes"),
    VOLLEY("Volley", 7.0, 7.0, "Loose arrows at every foe ahead"),
    ROLL("Roll", 8.0, 3.5, "Dash away, briefly untouchable"),
    MEND("Mend", 6.0, 5.0, "Heal yourself and nearby allies"),
    SMITE("Radiant Smite", 5.0, 6.0, "A searing bolt of lantern light"),
    SHADOWSTEP("Shadowstep", 7.0, 7.0, "Blink behind a foe and strike critically"),
    POISON_BLADE("Poison Blade", 9.0, 1.8, "Poison a foe over time"),
    SOUL_DRAIN("Soul Drain", 6.0, 6.0, "Rip life from a foe to heal yourself"),
    WITHER("Wither", 10.0, 6.0, "Rot every foe around the target"),
}

enum class CharacterClass(
    val title: String,
    val role: String,
    val baseHp: Int,
    val hpPerLevel: Int,
    val baseAttack: Double,
    val attackPerLevel: Double,
    val baseArmor: Int,
    val speed: Double,
    val attackRange: Double,
    val attackCooldown: Double,
    val critChance: Double,
    val skills: List<SkillType>,
) {
    WARDEN("Warden", "Stalwart tank", 150, 18, 9.0, 2.0, 6, 3.7, 1.5, 0.9, 0.05, listOf(SkillType.SHIELD_BASH, SkillType.BULWARK)),
    RANGER("Ranger", "Keen-eyed archer", 95, 11, 11.0, 2.5, 2, 4.2, 6.0, 0.8, 0.12, listOf(SkillType.VOLLEY, SkillType.ROLL)),
    MYSTIC("Mystic", "Lantern healer", 90, 10, 8.0, 2.0, 2, 3.9, 5.0, 1.0, 0.05, listOf(SkillType.MEND, SkillType.SMITE)),
    ROGUE("Rogue", "Shadow duelist", 105, 12, 12.0, 2.6, 3, 4.5, 1.4, 0.6, 0.25, listOf(SkillType.SHADOWSTEP, SkillType.POISON_BLADE)),
    NECROMANCER("Necromancer", "Grave-touched caster", 85, 10, 10.0, 2.4, 1, 3.8, 5.5, 1.1, 0.08, listOf(SkillType.SOUL_DRAIN, SkillType.WITHER)),
}

data class Stats(
    val maxHp: Int,
    val attack: Int,
    val armor: Int,
    val speed: Double,
    val attackRange: Double,
    val attackCooldown: Double,
    val critChance: Double,
) {
    companion object {
        fun of(c: CharacterClass, level: Int, weapon: ItemType? = null, armor: ItemType? = null): Stats {
            val l = level - 1
            return Stats(
                maxHp = c.baseHp + c.hpPerLevel * l + (armor?.hpBonus ?: 0),
                attack = (c.baseAttack + c.attackPerLevel * l).toInt() + (weapon?.attackBonus ?: 0),
                armor = c.baseArmor + l / 2 + (armor?.armorBonus ?: 0),
                speed = c.speed,
                attackRange = c.attackRange,
                attackCooldown = c.attackCooldown,
                critChance = c.critChance,
            )
        }
    }
}
