package emberwood

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

enum class HitStyle { MELEE, ARROW, MAGIC, SHADOW, POISON, NOVA }

enum class EntityKind { PLAYER, MONSTER, NPC }

object Flags {
    const val STUNNED = 1
    const val POISONED = 2
    const val SHIELDED = 4
    const val DEAD = 8
    const val INVULNERABLE = 16
    const val ENRAGED = 32
}

@Serializable
data class EntityView(
    val id: Int,
    val kind: EntityKind,
    val type: String,
    val name: String,
    val x: Double,
    val y: Double,
    val hp: Int,
    val maxHp: Int,
    val level: Int,
    val facing: Int = 1,
    val flags: Int = 0,
)

@Serializable
data class LootView(val id: Int, val item: ItemType? = null, val coins: Int = 0, val x: Double, val y: Double)

@Serializable
data class Snapshot(val tick: Long, val entities: List<EntityView>, val loot: List<LootView>)

@Serializable
data class QuestView(val type: QuestType, val status: QuestStatus, val count: Int, val needed: Int)

@Serializable
data class SelfState(
    val id: Int,
    val name: String,
    val cls: CharacterClass,
    val level: Int,
    val xp: Int,
    val xpNext: Int,
    val hp: Int,
    val maxHp: Int,
    val attack: Int,
    val armorValue: Int,
    val coins: Int,
    val potions: Int,
    val weapon: ItemType? = null,
    val armor: ItemType? = null,
    val skills: List<SkillType>,
    val cooldowns: List<Double>,
    val potionCooldown: Double,
    val dead: Boolean,
    val respawnIn: Double,
    val zone: Zone,
    val quests: List<QuestView>,
)

@Serializable
data class Dialog(
    val npcId: Int,
    val npc: NpcType,
    val text: String,
    val offers: List<QuestType>,
    val turnIns: List<QuestType>,
    val active: List<QuestType>,
    val shop: Boolean,
)

@Serializable
sealed class WorldEvent {
    open val privateTo: Int? get() = null

    @Serializable @SerialName("hit")
    data class Hit(val source: Int, val target: Int, val amount: Int, val crit: Boolean, val style: HitStyle) : WorldEvent()

    @Serializable @SerialName("heal")
    data class Healed(val target: Int, val amount: Int) : WorldEvent()

    @Serializable @SerialName("died")
    data class Died(val id: Int) : WorldEvent()

    @Serializable @SerialName("respawned")
    data class Respawned(val id: Int) : WorldEvent()

    @Serializable @SerialName("skill")
    data class SkillUsed(val source: Int, val skill: SkillType, val target: Int? = null, val x: Double, val y: Double) : WorldEvent()

    @Serializable @SerialName("level")
    data class LevelUp(val id: Int, val level: Int) : WorldEvent()

    @Serializable @SerialName("teleport")
    data class Teleport(val id: Int, val x: Double, val y: Double) : WorldEvent()

    @Serializable @SerialName("nova")
    data class Nova(val source: Int, val radius: Double) : WorldEvent()

    @Serializable @SerialName("notice")
    data class Notice(val playerId: Int, val text: String) : WorldEvent() {
        override val privateTo: Int get() = playerId
    }

    @Serializable @SerialName("quest")
    data class QuestProgressed(val playerId: Int, val quest: QuestType, val count: Int, val needed: Int) : WorldEvent() {
        override val privateTo: Int get() = playerId
    }

    @Serializable @SerialName("picked")
    data class Picked(val playerId: Int, val item: ItemType? = null, val coins: Int = 0) : WorldEvent() {
        override val privateTo: Int get() = playerId
    }
}
