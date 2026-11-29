package emberwood.client

import emberwood.Dialog
import emberwood.EntityKind
import emberwood.EntityView
import emberwood.HitStyle
import emberwood.ItemType
import emberwood.LootView
import emberwood.SelfState
import emberwood.ServerMessage
import emberwood.SkillType
import emberwood.Vec2
import emberwood.WorldEvent

sealed class Effect {
    data class Damage(val source: Int, val target: Int, val amount: Int, val crit: Boolean, val style: HitStyle) : Effect()
    data class Heal(val target: Int, val amount: Int) : Effect()
    data class Death(val id: Int) : Effect()
    data class Respawn(val id: Int) : Effect()
    data class LevelUp(val id: Int, val level: Int) : Effect()
    data class Skill(val source: Int, val skill: SkillType, val target: Int?, val at: Vec2) : Effect()
    data class Nova(val source: Int, val radius: Double) : Effect()
    data class Toast(val text: String) : Effect()
    data class Pickup(val item: ItemType?, val coins: Int) : Effect()
    data class Quest(val text: String) : Effect()
}

class RemoteEntity(var view: EntityView) {
    val track = Track()
}

data class ChatEntry(val from: String, val text: String, val system: Boolean)

class GameModel {
    companion object {
        const val CHAT_LIMIT = 40
        const val INTERPOLATION_DELAY_MS = 110.0
    }

    var playerId = 0
        private set
    var token: String? = null
        private set
    var seed: Long = 0
        private set
    var self: SelfState? = null
        private set
    var rejection: String? = null
    var dialog: Dialog? = null
    var welcomed = false
        private set
    var lastPingMs = 0.0
    val entities = LinkedHashMap<Int, RemoteEntity>()
    var loot: List<LootView> = emptyList()
        private set
    val chat = ArrayDeque<ChatEntry>()
    private val effects = mutableListOf<Effect>()
    private var correction: Vec2? = null

    fun drainEffects(): List<Effect> = effects.toList().also { effects.clear() }

    fun takeCorrection(): Vec2? = correction.also { correction = null }

    fun apply(msg: ServerMessage, now: Double) {
        when (msg) {
            is ServerMessage.Welcome -> {
                playerId = msg.playerId
                token = msg.token
                seed = msg.seed
                self = msg.self
                welcomed = true
                rejection = null
            }
            is ServerMessage.Rejected -> rejection = msg.reason
            is ServerMessage.State -> {
                self = msg.self
                val seen = HashSet<Int>()
                for (v in msg.snapshot.entities) {
                    seen += v.id
                    val e = entities.getOrPut(v.id) { RemoteEntity(v) }
                    e.view = v
                    e.track.add(now, Vec2(v.x, v.y))
                }
                entities.keys.retainAll(seen)
                loot = msg.snapshot.loot
            }
            is ServerMessage.Events -> msg.events.forEach { event(it) }
            is ServerMessage.ChatLine -> {
                chat.addLast(ChatEntry(msg.from, msg.text, msg.system))
                while (chat.size > CHAT_LIMIT) chat.removeFirst()
            }
            is ServerMessage.DialogOpen -> dialog = msg.dialog
            is ServerMessage.Pong -> lastPingMs = now - msg.time
        }
    }

    private fun event(e: WorldEvent) {
        val fx = when (e) {
            is WorldEvent.Hit -> Effect.Damage(e.source, e.target, e.amount, e.crit, e.style)
            is WorldEvent.Healed -> Effect.Heal(e.target, e.amount)
            is WorldEvent.Died -> Effect.Death(e.id)
            is WorldEvent.Respawned -> Effect.Respawn(e.id)
            is WorldEvent.LevelUp -> Effect.LevelUp(e.id, e.level)
            is WorldEvent.SkillUsed -> Effect.Skill(e.source, e.skill, e.target, Vec2(e.x, e.y))
            is WorldEvent.Nova -> Effect.Nova(e.source, e.radius)
            is WorldEvent.Notice -> Effect.Toast(e.text)
            is WorldEvent.Picked -> Effect.Pickup(e.item, e.coins)
            is WorldEvent.QuestProgressed -> Effect.Quest("${e.quest.title}: ${e.count.coerceAtMost(e.needed)}/${e.needed}")
            is WorldEvent.Teleport -> {
                if (e.id == playerId) correction = Vec2(e.x, e.y)
                null
            }
        }
        if (fx != null) effects += fx
    }

    fun nearestNpc(from: Vec2, range: Double): RemoteEntity? =
        entities.values.filter { it.view.kind == EntityKind.NPC }
            .map { it to Vec2(it.view.x, it.view.y).distanceTo(from) }
            .filter { it.second <= range }
            .minByOrNull { it.second }?.first
}
