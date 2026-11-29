package emberwood

import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.random.Random

class Player(val id: Int, record: CharacterRecord, var position: Vec2) {
    var record: CharacterRecord = record
        internal set
    var stats: Stats = Stats.of(record.cls, record.level, record.weapon, record.armor)
        private set
    var hp: Int = stats.maxHp
        internal set
    var facing = Vec2(1.0, 0.0)
        internal set
    var dead = false
        internal set
    internal var attacking = false
    internal var attackTimer = 0.0
    internal val cooldowns = DoubleArray(2)
    internal var potionCooldown = 0.0
    internal var moveBudget = 0.0
    internal var respawnTimer = 0.0
    internal var shieldTimer = 0.0
    internal var invulnerableTimer = 0.0
    internal var combatTimer = 0.0
    internal var regen = 0.0

    internal fun refreshStats() {
        stats = Stats.of(record.cls, record.level, record.weapon, record.armor)
        hp = min(hp, stats.maxHp)
    }
}

enum class MonsterState { IDLE, CHASE, RETURN }

internal class Poison(val sourceId: Int, val perSecond: Double, var remaining: Double, var accumulated: Double = 0.0)

class Monster(val id: Int, val type: MonsterType, val home: Vec2) {
    var position = home
        internal set
    var hp = type.maxHp
        internal set
    var alive = true
        internal set
    var targetId: Int? = null
        internal set
    var state = MonsterState.IDLE
        internal set
    internal var facing = 1
    internal var respawnTimer = 0.0
    internal var attackTimer = 0.0
    internal var stunTimer = 0.0
    internal var tauntTimer = 0.0
    internal var wanderTimer = 0.0
    internal var wanderTarget: Vec2? = null
    internal var novaTimer = World.NOVA_INTERVAL
    internal val poisons = mutableListOf<Poison>()
    internal val taggers = mutableSetOf<Int>()
    internal var path: List<Pair<Int, Int>> = emptyList()
    internal var pathGoal: Pair<Int, Int>? = null
    internal var repathTimer = 0.0

    val stunned get() = stunTimer > 0
    val poisoned get() = poisons.isNotEmpty()
    val enraged get() = type.boss && hp < type.maxHp / 2
}

class Loot(val id: Int, val item: ItemType?, val coins: Int, val position: Vec2) {
    internal var ttl = World.LOOT_SECONDS
}

class Npc(val id: Int, val type: NpcType, val position: Vec2)

class World(val generated: GeneratedWorld, seed: Long = 1) {
    companion object {
        const val TICK = 0.05
        const val RESPAWN_SECONDS = 4.0
        const val NOVA_INTERVAL = 7.0
        const val NOVA_RADIUS = 3.5
        const val VIEW_RADIUS = 24.0
        const val TALK_RANGE = 4.5
        const val PICKUP_RADIUS = 1.2
        const val PLAYER_RADIUS = 0.35
        const val LEASH = 16.0
        const val LOOT_SECONDS = 60.0
        const val POTION_PRICE = 10
        const val SHARE_RADIUS = 30.0
    }

    val map = generated.map
    private val rng = Random(seed)
    private var nextId = 1
    private val players = LinkedHashMap<Int, Player>()
    private val monsters = LinkedHashMap<Int, Monster>()
    private val loot = LinkedHashMap<Int, Loot>()
    private val npcList: List<Npc> = generated.npcs.map { Npc(nextId++, it.type, it.position) }
    private val pending = mutableListOf<WorldEvent>()
    var tickCount = 0L
        private set

    init {
        for (s in generated.spawns) spawnMonster(s.type, s.position)
    }

    fun player(id: Int): Player? = players[id]
    fun players(): List<Player> = players.values.toList()
    fun monster(id: Int): Monster? = monsters[id]
    fun monsters(): List<Monster> = monsters.values.toList()
    fun loot(): List<Loot> = loot.values.toList()
    fun npcs(): List<Npc> = npcList

    private fun emit(e: WorldEvent) {
        pending += e
    }

    fun join(record: CharacterRecord): Int {
        val saved = if (record.x != null && record.y != null) Vec2(record.x, record.y) else null
        val start = saved?.takeIf { !Collision.blocked(map, it, PLAYER_RADIUS) } ?: generated.playerSpawn
        val id = nextId++
        players[id] = Player(id, record.copy(name = NameRules.normalize(record.name)), start)
        return id
    }

    fun leave(id: Int): CharacterRecord {
        val p = players.remove(id) ?: error("no player $id")
        for (m in monsters.values) if (m.targetId == id) m.targetId = null
        val pos = if (p.dead) generated.playerSpawn else p.position
        return p.record.copy(x = pos.x, y = pos.y)
    }

    fun record(id: Int): CharacterRecord? = players[id]?.let { it.record.copy(x = it.position.x, y = it.position.y) }

    fun place(id: Int, position: Vec2) {
        players[id]?.position = position
    }

    fun face(id: Int, direction: Vec2) {
        val p = players[id] ?: return
        val d = direction.normalized()
        if (d != Vec2.ZERO) p.facing = d
    }

    fun spawnMonster(type: MonsterType, position: Vec2): Int {
        val id = nextId++
        monsters[id] = Monster(id, type, position)
        return id
    }

    fun dropLoot(item: ItemType?, coins: Int, position: Vec2): Int {
        val id = nextId++
        loot[id] = Loot(id, item, coins, position)
        return id
    }

    fun submitMove(id: Int, position: Vec2, facing: Vec2): Boolean {
        val p = players[id] ?: return false
        if (p.dead) return false
        val distance = position.distanceTo(p.position)
        val valid = position.x.isFinite() && position.y.isFinite() &&
            distance <= p.moveBudget + 0.05 &&
            !Collision.blocked(map, position, PLAYER_RADIUS) &&
            Collision.move(map, p.position, position - p.position, PLAYER_RADIUS).distanceTo(position) < 1e-6
        face(id, facing)
        if (!valid) {
            emit(WorldEvent.Teleport(id, p.position.x, p.position.y))
            return false
        }
        p.moveBudget -= distance
        p.position = position
        return true
    }

    fun setAttacking(id: Int, attacking: Boolean) {
        players[id]?.attacking = attacking
    }

    fun tick(dt: Double): List<WorldEvent> {
        tickCount++
        for (p in players.values.toList()) updatePlayer(p, dt)
        for (m in monsters.values.toList()) updateMonster(m, dt)
        val expired = loot.values.filter { it.ttl - dt <= 0 }
        for (l in loot.values) l.ttl -= dt
        for (l in expired) loot.remove(l.id)
        val out = pending.toList()
        pending.clear()
        return out
    }

    private fun updatePlayer(p: Player, dt: Double) {
        if (p.dead) {
            p.respawnTimer -= dt
            if (p.respawnTimer <= 0) {
                p.dead = false
                p.hp = p.stats.maxHp
                p.position = generated.playerSpawn
                p.moveBudget = 0.0
                emit(WorldEvent.Respawned(p.id))
                emit(WorldEvent.Teleport(p.id, p.position.x, p.position.y))
            }
            return
        }
        p.moveBudget = min(p.moveBudget + p.stats.speed * dt * 1.35, p.stats.speed * 0.6 + 0.5)
        for (i in p.cooldowns.indices) p.cooldowns[i] = (p.cooldowns[i] - dt).coerceAtLeast(0.0)
        p.attackTimer -= dt
        p.potionCooldown = (p.potionCooldown - dt).coerceAtLeast(0.0)
        p.shieldTimer -= dt
        p.invulnerableTimer -= dt
        p.combatTimer -= dt
        val rate = when {
            map.zoneAt(p.position).safe -> 0.2
            p.combatTimer <= 0 -> 0.02
            else -> 0.0
        }
        if (p.hp < p.stats.maxHp && rate > 0) {
            p.regen += p.stats.maxHp * rate * dt
            val whole = floor(p.regen).toInt()
            if (whole > 0) {
                p.regen -= whole
                p.hp = min(p.stats.maxHp, p.hp + whole)
            }
        }
        if (p.attacking && p.attackTimer <= 0) {
            val target = findTarget(p, p.stats.attackRange)
            if (target != null) {
                p.attackTimer = p.stats.attackCooldown
                val crit = rng.nextDouble() < p.stats.critChance
                faceToward(p, target.position)
                strike(p, target, 1.0, crit, Combat.styleOf(p.record.cls))
            }
        }
        pickUp(p)
    }

    private fun faceToward(p: Player, target: Vec2) {
        val d = (target - p.position).normalized()
        if (d != Vec2.ZERO) p.facing = d
    }

    private fun variance() = 0.9 + rng.nextDouble() * 0.2

    private fun strike(p: Player, m: Monster, multiplier: Double, crit: Boolean, style: HitStyle): Int {
        val height = Combat.elevationMultiplier(map.levelAt(p.position), map.levelAt(m.position))
        val amount = Combat.damage(p.stats.attack, m.type.armor, multiplier * height, crit, variance())
        damageMonster(m, p.id, amount, crit, style)
        return amount
    }

    private fun findTarget(p: Player, range: Double): Monster? =
        monsters.values
            .filter { it.alive && it.position.distanceTo(p.position) <= range + it.type.radius && map.lineOfSight(p.position, it.position) }
            .minByOrNull {
                val d = it.position.distanceTo(p.position)
                val ahead = p.facing.angleTo(it.position - p.position) < 1.0
                if (ahead) d - 0.75 else d
            }

    private fun damageMonster(m: Monster, sourceId: Int, amount: Int, crit: Boolean, style: HitStyle) {
        if (!m.alive) return
        m.hp -= amount
        m.taggers += sourceId
        emit(WorldEvent.Hit(sourceId, m.id, amount, crit, style))
        players[sourceId]?.combatTimer = 5.0
        if (m.targetId == null && m.tauntTimer <= 0) {
            val attacker = players[sourceId]
            if (attacker != null && !map.zoneAt(attacker.position).safe) {
                m.targetId = sourceId
                m.state = MonsterState.CHASE
            }
        }
        if (m.hp <= 0) kill(m)
    }

    private fun kill(m: Monster) {
        m.alive = false
        m.hp = 0
        m.respawnTimer = m.type.respawnSeconds
        m.poisons.clear()
        m.targetId = null
        m.state = MonsterState.IDLE
        emit(WorldEvent.Died(m.id))
        val credited = m.taggers.mapNotNull { players[it] }.filter { it.position.distanceTo(m.position) <= SHARE_RADIUS }
        m.taggers.clear()
        for (p in credited) {
            grantXp(p.id, Leveling.xpReward(m.type, p.record.level))
            creditKill(p, m.type)
            for (drop in m.type.drops.filter { it.questOnly }) questDrop(p, drop)
        }
        val (lo, hi) = m.type.coins.first to m.type.coins.last
        dropLoot(null, lo + rng.nextInt(hi - lo + 1), m.position)
        for (drop in m.type.drops.filter { !it.questOnly }) {
            if (rng.nextDouble() < drop.chance) {
                dropLoot(drop.item, 0, m.position + Vec2(rng.nextDouble() - 0.5, rng.nextDouble() - 0.5) * 0.8)
            }
        }
    }

    private fun updateQuest(p: Player, q: QuestType, count: Int) {
        p.record = p.record.copy(quests = p.record.quests + (q to QuestState(QuestStatus.ACTIVE, count)))
        emit(WorldEvent.QuestProgressed(p.id, q, count, q.needed))
        if (count >= q.needed) emit(WorldEvent.Notice(p.id, "${q.title} complete! Return to ${q.giver.title}."))
    }

    private fun creditKill(p: Player, type: MonsterType) {
        for ((q, state) in p.record.quests) {
            if (q.killTarget == type && state.status == QuestStatus.ACTIVE && state.count < q.needed) updateQuest(p, q, state.count + 1)
        }
    }

    private fun questDrop(p: Player, drop: Drop) {
        val quest = p.record.quests.entries.firstOrNull { (q, s) -> q.collectItem == drop.item && s.status == QuestStatus.ACTIVE } ?: return
        val have = p.record.items[drop.item] ?: 0
        if (have >= quest.key.needed || rng.nextDouble() >= drop.chance) return
        p.record = p.record.copy(items = p.record.items + (drop.item to have + 1))
        emit(WorldEvent.Picked(p.id, drop.item, 0))
        updateQuest(p, quest.key, have + 1)
    }

    fun grantXp(id: Int, amount: Int): List<WorldEvent> {
        val p = players[id] ?: return emptyList()
        val before = pending.size
        val r = Leveling.addXp(p.record.level, p.record.xp, amount)
        p.record = p.record.copy(level = r.level, xp = r.xp)
        if (r.levelsGained > 0) {
            p.refreshStats()
            p.hp = p.stats.maxHp
            emit(WorldEvent.LevelUp(id, r.level))
            emit(WorldEvent.Notice(id, "You reached level ${r.level}!"))
        }
        return pending.subList(before, pending.size).toList()
    }

    fun damagePlayer(id: Int, amount: Int, sourceId: Int = 0, style: HitStyle = HitStyle.MELEE) {
        val p = players[id] ?: return
        if (p.dead || p.invulnerableTimer > 0) return
        val dealt = if (p.shieldTimer > 0) (amount * 0.5).roundToInt() else amount
        p.hp -= dealt
        p.combatTimer = 5.0
        emit(WorldEvent.Hit(sourceId, id, dealt, false, style))
        if (p.hp <= 0) {
            p.hp = 0
            p.dead = true
            p.attacking = false
            p.respawnTimer = RESPAWN_SECONDS
            emit(WorldEvent.Died(id))
            emit(WorldEvent.Notice(id, "You fall... the lanterns guide you home."))
            for (m in monsters.values) if (m.targetId == id) m.targetId = null
        }
    }

    private fun heal(p: Player, amount: Int) {
        if (p.dead) return
        val healed = min(amount, p.stats.maxHp - p.hp)
        if (healed <= 0) return
        p.hp += healed
        emit(WorldEvent.Healed(p.id, healed))
    }

    private fun pickUp(p: Player) {
        val near = loot.values.filter { it.position.distanceTo(p.position) <= PICKUP_RADIUS }
        for (l in near) {
            loot.remove(l.id)
            if (l.coins > 0) {
                p.record = p.record.copy(coins = p.record.coins + l.coins)
                emit(WorldEvent.Picked(p.id, null, l.coins))
            }
            l.item?.let { give(p, it) }
        }
    }

    private fun give(p: Player, item: ItemType) {
        val r = p.record
        when (item.kind) {
            ItemKind.CONSUMABLE -> {
                p.record = r.copy(potions = r.potions + 1)
                emit(WorldEvent.Picked(p.id, item, 0))
            }
            ItemKind.QUEST -> p.record = r.copy(items = r.items + (item to (r.items[item] ?: 0) + 1))
            ItemKind.WEAPON, ItemKind.ARMOR -> {
                val current = if (item.kind == ItemKind.WEAPON) r.weapon else r.armor
                if (current == null || item.tier > current.tier) {
                    p.record = if (item.kind == ItemKind.WEAPON) r.copy(weapon = item) else r.copy(armor = item)
                    p.refreshStats()
                    emit(WorldEvent.Picked(p.id, item, 0))
                    emit(WorldEvent.Notice(p.id, "Equipped ${item.title}!"))
                } else {
                    p.record = r.copy(coins = r.coins + item.value)
                    emit(WorldEvent.Picked(p.id, null, item.value))
                    emit(WorldEvent.Notice(p.id, "Salvaged ${item.title} for ${item.value} coins"))
                }
            }
        }
    }

    fun cast(id: Int, slot: Int): Boolean {
        val p = players[id] ?: return false
        if (p.dead || slot !in 0..1 || p.cooldowns[slot] > 0) return false
        val skill = p.record.cls.skills[slot]
        if (!perform(p, skill)) return false
        p.cooldowns[slot] = skill.cooldown
        return true
    }

    private fun used(p: Player, skill: SkillType, target: Monster?) {
        val at = target?.position ?: p.position
        emit(WorldEvent.SkillUsed(p.id, skill, target?.id, at.x, at.y))
    }

    private fun perform(p: Player, skill: SkillType): Boolean {
        when (skill) {
            SkillType.SHIELD_BASH -> {
                val t = findTarget(p, skill.range) ?: return false
                used(p, skill, t)
                strike(p, t, 1.4, false, HitStyle.MELEE)
                t.stunTimer = if (t.type.boss) 0.6 else 1.8
            }
            SkillType.BULWARK -> {
                used(p, skill, null)
                p.shieldTimer = 5.0
                for (m in monsters.values) {
                    if (m.alive && m.position.distanceTo(p.position) <= skill.range) {
                        m.targetId = p.id
                        m.tauntTimer = 4.0
                        m.state = MonsterState.CHASE
                    }
                }
            }
            SkillType.VOLLEY -> {
                val dir = p.facing
                val targets = monsters.values.filter {
                    it.alive && it.position.distanceTo(p.position) <= skill.range + it.type.radius &&
                        dir.angleTo(it.position - p.position) <= 0.6 && map.lineOfSight(p.position, it.position)
                }
                if (targets.isEmpty()) return false
                used(p, skill, targets.first())
                for (t in targets) strike(p, t, 1.1, false, HitStyle.ARROW)
            }
            SkillType.ROLL -> {
                p.position = Collision.move(map, p.position, p.facing * skill.range, PLAYER_RADIUS)
                p.invulnerableTimer = 0.6
                p.moveBudget = 0.0
                used(p, skill, null)
                emit(WorldEvent.Teleport(p.id, p.position.x, p.position.y))
            }
            SkillType.MEND -> {
                used(p, skill, null)
                for (ally in players.values) {
                    if (!ally.dead && ally.position.distanceTo(p.position) <= skill.range) {
                        heal(ally, (25 + 8 * p.record.level + 0.2 * ally.stats.maxHp).roundToInt())
                    }
                }
            }
            SkillType.SMITE -> {
                val t = findTarget(p, skill.range) ?: return false
                used(p, skill, t)
                strike(p, t, 2.2, false, HitStyle.MAGIC)
            }
            SkillType.SHADOWSTEP -> {
                val t = findTarget(p, skill.range) ?: return false
                val dir = (t.position - p.position).normalized().let { if (it == Vec2.ZERO) p.facing else it }
                val behind = t.position + dir * (t.type.radius + 0.6)
                if (!Collision.blocked(map, behind, PLAYER_RADIUS, Collision.spanAt(map, t.position))) {
                    p.position = behind
                    p.moveBudget = 0.0
                    emit(WorldEvent.Teleport(p.id, behind.x, behind.y))
                }
                p.facing = dir * -1.0
                used(p, skill, t)
                strike(p, t, 1.5, true, HitStyle.SHADOW)
            }
            SkillType.POISON_BLADE -> {
                val t = findTarget(p, skill.range) ?: return false
                used(p, skill, t)
                strike(p, t, 1.0, false, HitStyle.MELEE)
                if (t.alive) t.poisons += Poison(p.id, p.stats.attack * 0.5, 6.0)
            }
            SkillType.SOUL_DRAIN -> {
                val t = findTarget(p, skill.range) ?: return false
                used(p, skill, t)
                heal(p, strike(p, t, 1.6, false, HitStyle.SHADOW))
            }
            SkillType.WITHER -> {
                val t = findTarget(p, skill.range) ?: return false
                used(p, skill, t)
                for (m in monsters.values) {
                    if (m.alive && m.position.distanceTo(t.position) <= 2.5) {
                        m.poisons += Poison(p.id, p.stats.attack * 0.4, 5.0)
                        m.taggers += p.id
                    }
                }
            }
        }
        return true
    }

    fun usePotion(id: Int): Boolean {
        val p = players[id] ?: return false
        if (p.dead || p.record.potions <= 0 || p.potionCooldown > 0) return false
        p.record = p.record.copy(potions = p.record.potions - 1)
        p.potionCooldown = 3.0
        heal(p, (p.stats.maxHp * 0.4).roundToInt())
        return true
    }

    private fun near(p: Player, type: NpcType): Npc? =
        npcList.firstOrNull { it.type == type && it.position.distanceTo(p.position) <= TALK_RANGE }

    private fun available(r: CharacterRecord, q: QuestType) =
        q !in r.quests && (q.prerequisite == null || r.quests[q.prerequisite]?.status == QuestStatus.COMPLETED)

    private fun ready(r: CharacterRecord, q: QuestType): Boolean {
        val s = r.quests[q] ?: return false
        return s.status == QuestStatus.ACTIVE && s.count >= q.needed
    }

    fun talk(id: Int, npcId: Int): Dialog? {
        val p = players[id] ?: return null
        val npc = npcList.firstOrNull { it.id == npcId } ?: return null
        if (p.dead || npc.position.distanceTo(p.position) > TALK_RANGE) return null
        val mine = QuestType.entries.filter { it.giver == npc.type }
        val r = p.record
        return Dialog(
            npcId = npc.id,
            npc = npc.type,
            text = npc.type.greeting,
            offers = mine.filter { available(r, it) },
            turnIns = mine.filter { ready(r, it) },
            active = mine.filter { r.quests[it]?.status == QuestStatus.ACTIVE && !ready(r, it) },
            shop = npc.type == NpcType.BRAM,
        )
    }

    fun acceptQuest(id: Int, quest: QuestType): Boolean {
        val p = players[id] ?: return false
        if (near(p, quest.giver) == null || !available(p.record, quest)) return false
        val count = quest.collectItem?.let { min(p.record.items[it] ?: 0, quest.needed) } ?: 0
        p.record = p.record.copy(quests = p.record.quests + (quest to QuestState(QuestStatus.ACTIVE, count)))
        emit(WorldEvent.Notice(id, "Quest accepted: ${quest.title}"))
        emit(WorldEvent.QuestProgressed(id, quest, count, quest.needed))
        return true
    }

    fun turnIn(id: Int, quest: QuestType): Boolean {
        val p = players[id] ?: return false
        if (near(p, quest.giver) == null || !ready(p.record, quest)) return false
        var r = p.record.copy(
            quests = p.record.quests + (quest to QuestState(QuestStatus.COMPLETED, quest.needed)),
            coins = p.record.coins + quest.rewardCoins,
            potions = p.record.potions + quest.rewardPotions,
        )
        quest.collectItem?.let { item -> r = r.copy(items = r.items - item) }
        p.record = r
        emit(WorldEvent.Notice(id, "${quest.title} complete! +${quest.rewardXp} XP, +${quest.rewardCoins} coins"))
        grantXp(id, quest.rewardXp)
        quest.rewardItem?.let { give(p, it) }
        return true
    }

    fun buyPotion(id: Int): Boolean {
        val p = players[id] ?: return false
        if (near(p, NpcType.BRAM) == null || p.record.coins < POTION_PRICE) return false
        p.record = p.record.copy(coins = p.record.coins - POTION_PRICE, potions = p.record.potions + 1)
        emit(WorldEvent.Picked(id, ItemType.HEALTH_POTION, 0))
        return true
    }

    private fun validTarget(m: Monster, p: Player?): Boolean =
        p != null && !p.dead && !map.zoneAt(p.position).safe && m.home.distanceTo(p.position) < LEASH

    private fun updateMonster(m: Monster, dt: Double) {
        if (!m.alive) {
            m.respawnTimer -= dt
            if (m.respawnTimer <= 0) {
                m.alive = true
                m.hp = m.type.maxHp
                m.position = m.home
                m.state = MonsterState.IDLE
                m.novaTimer = NOVA_INTERVAL
                emit(WorldEvent.Respawned(m.id))
            }
            return
        }
        m.attackTimer -= dt
        m.stunTimer -= dt
        m.tauntTimer -= dt
        tickPoisons(m, dt)
        if (!m.alive || m.stunned) return

        var target = m.targetId?.let { players[it] }
        if (m.targetId != null && !validTarget(m, target)) {
            m.targetId = null
            target = null
            m.state = MonsterState.RETURN
        }
        if (target == null && m.state != MonsterState.RETURN) {
            target = players.values
                .filter { validTarget(m, it) && it.position.distanceTo(m.position) <= m.type.aggroRange && map.lineOfSight(m.position, it.position) }
                .minByOrNull { it.position.distanceTo(m.position) }
            if (target != null) {
                m.targetId = target.id
                m.state = MonsterState.CHASE
            }
        }
        when {
            target != null -> chase(m, target, dt)
            m.state == MonsterState.RETURN -> {
                navigate(m, m.home, m.type.speed * 1.3, dt)
                m.hp = min(m.type.maxHp, m.hp + (m.type.maxHp * 0.5 * dt).roundToInt().coerceAtLeast(1))
                if (m.position.distanceTo(m.home) < 0.5) {
                    m.state = MonsterState.IDLE
                    m.hp = m.type.maxHp
                    m.taggers.clear()
                }
            }
            else -> wander(m, dt)
        }
    }

    private fun tickPoisons(m: Monster, dt: Double) {
        val iterator = m.poisons.iterator()
        val ticks = mutableListOf<Pair<Int, Int>>()
        while (iterator.hasNext()) {
            val poison = iterator.next()
            poison.accumulated += poison.perSecond * dt
            poison.remaining -= dt
            val whole = floor(poison.accumulated).toInt()
            if (whole > 0) {
                poison.accumulated -= whole
                ticks += poison.sourceId to whole
            }
            if (poison.remaining <= 0) iterator.remove()
        }
        for ((source, amount) in ticks) damageMonster(m, source, amount, false, HitStyle.POISON)
    }

    private fun chase(m: Monster, target: Player, dt: Double) {
        val d = m.position.distanceTo(target.position)
        val reach = m.type.attackRange + PLAYER_RADIUS + m.type.radius * 0.5
        if (m.type.boss) {
            m.novaTimer -= dt
            val inBlast = players.values.filter { !it.dead && it.position.distanceTo(m.position) <= NOVA_RADIUS }
            if (m.novaTimer <= 0 && inBlast.isNotEmpty()) {
                m.novaTimer = if (m.enraged) NOVA_INTERVAL * 0.6 else NOVA_INTERVAL
                emit(WorldEvent.Nova(m.id, NOVA_RADIUS))
                for (p in inBlast) {
                    damagePlayer(p.id, Combat.damage((m.type.attack * 1.3).roundToInt(), p.stats.armor, 1.0, false, variance()), m.id, HitStyle.NOVA)
                }
            }
        }
        if (d > reach * 0.85) {
            val speed = m.type.speed * (if (m.enraged) 1.3 else 1.0)
            if (!navigate(m, target.position, speed, dt)) {
                m.targetId = null
                m.state = MonsterState.RETURN
                return
            }
        }
        val canHit = if (m.type.attackRange > 3) map.lineOfSight(m.position, target.position) else map.connects(Collision.spanAt(map, m.position), Collision.spanAt(map, target.position)) || map.levelAt(m.position) == map.levelAt(target.position)
        if (d <= reach && canHit && m.attackTimer <= 0) {
            m.attackTimer = m.type.attackCooldown * (if (m.enraged) 0.75 else 1.0)
            val style = when {
                m.type.boss -> HitStyle.SHADOW
                m.type.attackRange > 3 -> HitStyle.ARROW
                else -> HitStyle.MELEE
            }
            val crit = rng.nextDouble() < 0.05
            val height = Combat.elevationMultiplier(map.levelAt(m.position), map.levelAt(target.position))
            damagePlayer(target.id, Combat.damage(m.type.attack, target.stats.armor, height, crit, variance()), m.id, style)
        }
    }

    private fun wander(m: Monster, dt: Double) {
        m.wanderTimer -= dt
        if (m.wanderTimer <= 0) {
            m.wanderTimer = 2.0 + rng.nextDouble() * 3.0
            val angle = rng.nextDouble() * 2 * PI
            val dist = rng.nextDouble() * 2.5
            val dest = m.home + Vec2(cos(angle), sin(angle)) * dist
            m.wanderTarget = dest.takeIf { !Collision.blocked(map, it, m.type.radius) && !map.zoneAt(it).safe }
        }
        val dest = m.wanderTarget ?: return
        if (m.position.distanceTo(dest) < 0.2) {
            m.wanderTarget = null
            return
        }
        moveMonster(m, dest, m.type.speed * 0.35, dt)
    }

    fun provoke(monsterId: Int, playerId: Int) {
        val m = monsters[monsterId] ?: return
        if (players[playerId] == null) return
        m.targetId = playerId
        m.state = MonsterState.CHASE
    }

    private fun tileOf(p: Vec2) = floor(p.x).toInt() to floor(p.y).toInt()

    private fun navigate(m: Monster, dest: Vec2, speed: Double, dt: Double): Boolean {
        val direct = m.position.distanceTo(dest) < 3.0 && map.levelAt(m.position) == map.levelAt(dest) && map.lineOfSight(m.position, dest)
        if (direct) {
            m.path = emptyList()
            moveMonster(m, dest, speed, dt)
            return true
        }
        val goal = tileOf(dest)
        m.repathTimer -= dt
        if (m.pathGoal != goal || m.repathTimer <= 0 || m.path.isEmpty()) {
            val (sx, sy) = tileOf(m.position)
            val found = Pathfinder.find(map, sx, sy, goal.first, goal.second, maxNodes = 2500) ?: return false
            m.path = found
            m.pathGoal = goal
            m.repathTimer = 0.6
        }
        val next = m.path.firstOrNull() ?: return true
        val waypoint = Vec2(next.first + 0.5, next.second + 0.5)
        if (m.position.distanceTo(waypoint) < 0.3) {
            m.path = m.path.drop(1)
            return true
        }
        moveMonster(m, waypoint, speed, dt)
        return true
    }

    private fun moveMonster(m: Monster, dest: Vec2, speed: Double, dt: Double) {
        val toDest = dest - m.position
        if (toDest.length < 1e-6) return
        val step = min(speed * dt, toDest.length)
        val base = toDest.normalized()
        for (angle in listOf(0.0, 0.8, -0.8, 1.5, -1.5)) {
            val dir = Vec2(base.x * cos(angle) - base.y * sin(angle), base.x * sin(angle) + base.y * cos(angle))
            val next = Collision.move(map, m.position, dir * step, m.type.radius)
            if (map.zoneAt(next).safe) continue
            if (next.distanceTo(m.position) >= step * 0.5) {
                if (next.x != m.position.x) m.facing = if (next.x > m.position.x) 1 else -1
                m.position = next
                return
            }
        }
    }

    private fun round2(v: Double) = (v * 100).roundToInt() / 100.0

    fun snapshot(viewerId: Int): Snapshot {
        val center = players[viewerId]?.position ?: generated.playerSpawn
        val entities = mutableListOf<EntityView>()
        for (p in players.values) {
            if (p.position.distanceTo(center) > VIEW_RADIUS) continue
            var flags = 0
            if (p.dead) flags = flags or Flags.DEAD
            if (p.shieldTimer > 0) flags = flags or Flags.SHIELDED
            if (p.invulnerableTimer > 0) flags = flags or Flags.INVULNERABLE
            entities += EntityView(
                p.id, EntityKind.PLAYER, p.record.cls.name, p.record.name, round2(p.position.x), round2(p.position.y),
                p.hp, p.stats.maxHp, p.record.level, if (p.facing.x < 0) -1 else 1, flags,
            )
        }
        for (m in monsters.values) {
            if (!m.alive || m.position.distanceTo(center) > VIEW_RADIUS) continue
            var flags = 0
            if (m.stunned) flags = flags or Flags.STUNNED
            if (m.poisoned) flags = flags or Flags.POISONED
            if (m.enraged) flags = flags or Flags.ENRAGED
            entities += EntityView(
                m.id, EntityKind.MONSTER, m.type.name, m.type.title, round2(m.position.x), round2(m.position.y),
                m.hp, m.type.maxHp, m.type.level, m.facing, flags,
            )
        }
        for (n in npcList) {
            entities += EntityView(n.id, EntityKind.NPC, n.type.name, n.type.title, n.position.x, n.position.y, 1, 1, 0)
        }
        val drops = loot.values.filter { it.position.distanceTo(center) <= VIEW_RADIUS }
            .map { LootView(it.id, it.item, it.coins, round2(it.position.x), round2(it.position.y)) }
        return Snapshot(tickCount, entities, drops)
    }

    fun selfState(id: Int): SelfState? {
        val p = players[id] ?: return null
        val r = p.record
        return SelfState(
            id = id,
            name = r.name,
            cls = r.cls,
            level = r.level,
            xp = r.xp,
            xpNext = Leveling.xpToNext(r.level),
            hp = p.hp,
            maxHp = p.stats.maxHp,
            attack = p.stats.attack,
            armorValue = p.stats.armor,
            coins = r.coins,
            potions = r.potions,
            weapon = r.weapon,
            armor = r.armor,
            skills = r.cls.skills,
            cooldowns = p.cooldowns.map { round2(it) },
            potionCooldown = round2(p.potionCooldown),
            dead = p.dead,
            respawnIn = round2(p.respawnTimer.coerceAtLeast(0.0)),
            zone = map.zoneAt(p.position),
            quests = r.quests.map { (q, s) -> QuestView(q, s.status, s.count, q.needed) },
        )
    }
}
