package emberwood.client

import emberwood.CharacterClass
import emberwood.ItemType
import emberwood.MonsterType
import emberwood.NpcType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

enum class Part { HEAD, TORSO, ARM_L, ARM_R, LEG_L, LEG_R, SKIRT, HELD, SHIELD, CAPE, BODY, TAIL, LEG_FL, LEG_FR, LEG_BL, LEG_BR }

enum class RigKind { HUMANOID, SLIME, WOLF, WRAITH }

data class Vec3f(val x: Float, val y: Float, val z: Float)

class RigPart(val model: VoxelModel, val pivot: Vec3f, val offset: Vec3f)

class Rig(val kind: RigKind, val scale: Float, val parts: Map<Part, RigPart>) {
    fun toMeshRig(): MeshRig = MeshRig(
        kind,
        parts.mapValues { (_, rp) ->
            MeshPart(VoxelMesher.mesh(rp.model, scale, rp.pivot.x, rp.pivot.y, rp.pivot.z), Vec3f(rp.offset.x * scale, rp.offset.y * scale, rp.offset.z * scale))
        },
    )

    val height: Float get() = parts.values.maxOf { (it.offset.y - it.pivot.y + it.model.sy) } * scale
}

enum class Prop { OAK, PINE, DEAD_TREE, ROCK, LANTERN, GRAVE, FENCE }

data class Pose(
    val legL: Double = 0.0,
    val legR: Double = 0.0,
    val armL: Double = 0.0,
    val armR: Double = 0.0,
    val bob: Double = 0.0,
    val squash: Double = 1.0,
    val cape: Double = 0.0,
)

object Animator {
    const val ATTACK_TIME = 0.4

    fun pose(walkPhase: Double, moving: Boolean, attack: Double, time: Double): Pose {
        val swing = if (moving) sin(walkPhase) else 0.0
        val attacking = attack > 0 && attack <= ATTACK_TIME
        val strike = if (attacking) -2.2 * sin(attack / ATTACK_TIME * PI) else null
        return Pose(
            legL = swing * 0.6,
            legR = -swing * 0.6,
            armL = -swing * 0.5,
            armR = strike ?: (swing * 0.5),
            bob = if (moving) abs(sin(walkPhase)) * 0.06 else sin(time * 2.0) * 0.015,
            squash = if (moving) 1.0 + sin(walkPhase * 2) * 0.12 else 1.0 + sin(time * 3.0) * 0.05,
            cape = 0.15 + if (moving) 0.35 + sin(walkPhase * 2) * 0.1 else sin(time * 1.5) * 0.05,
        )
    }
}

object Models {
    private val P = Palette
    const val HUMAN_SCALE = 0.07f

    private fun hash(x: Int, y: Int, salt: Int): Int {
        var h = x * 374761393 + y * 668265263 + salt * 1274126177
        h = (h xor (h ushr 13)) * 1103515245
        return (h xor (h ushr 16)) and 0x7FFFFFFF
    }

    private fun jitter(c: Int, x: Int, y: Int, z: Int, amount: Double = 0.08): Int {
        val n = (hash(x * 31 + z, y, 5) % 1000) / 1000.0
        return P.shade(c, 1.0 - amount + n * amount * 2)
    }

    private fun glow(c: Int) = (c and 0xFFFFFF) or (110 shl 24)

    fun hero(cls: CharacterClass): Rig = humanoid(Art.look(cls))

    fun npc(type: NpcType): Rig = humanoid(Art.look(type))

    fun monster(type: MonsterType): Rig = when (type) {
        MonsterType.SLIME -> slime()
        MonsterType.WOLF -> wolf()
        MonsterType.SKELETON -> humanoid(skeleton(Held.RUSTY_SWORD))
        MonsterType.SKELETON_ARCHER -> humanoid(skeleton(Held.BOW))
        MonsterType.HOLLOW_WRAITH -> wraith()
    }

    private fun skeleton(held: Held) = Look(
        P.BONE, P.BONE, P.BONE, P.BONE, P.argb(0xA89F88), P.argb(0x5E5646), Headgear.SKULL, P.BONE, held,
        eyes = P.argb(0xFF4A3A), skeletal = true,
    )

    private fun head(look: Look): VoxelModel {
        val m = VoxelModel(8, 8, 8)
        val skin = look.skin
        m.fill(1, 0, 1, 6, 6, 6, skin)
        val hair = look.hair
        if (look.headgear != Headgear.SKULL && look.headgear != Headgear.BEARD) {
            m.fill(1, 5, 1, 6, 1, 6, hair)
            m.fill(1, 1, 1, 6, 5, 1, hair)
            m.fill(1, 3, 1, 1, 3, 4, hair)
            m.fill(6, 3, 1, 1, 3, 4, hair)
        }
        m[2, 2, 6] = look.eyes
        m[5, 2, 6] = look.eyes
        if (!look.skeletal) {
            m[2, 1, 6] = P.shade(skin, 0.92)
            m[5, 1, 6] = P.shade(skin, 0.92)
        }
        val g = look.gearColor
        when (look.headgear) {
            Headgear.NONE -> Unit
            Headgear.HELM -> {
                m.fill(1, 6, 1, 6, 1, 6, g)
                m.fill(0, 2, 1, 1, 5, 6, g)
                m.fill(7, 2, 1, 1, 5, 6, g)
                m.fill(1, 1, 0, 6, 6, 1, g)
                m.fill(1, 4, 7, 6, 2, 1, P.shade(g, 1.1))
                m.fill(3, 1, 7, 2, 3, 1, P.shade(g, 0.8))
                m.fill(3, 7, 2, 2, 1, 4, look.cape ?: P.GOLD)
            }
            Headgear.HOOD, Headgear.MASK, Headgear.DEEP_HOOD -> {
                m.fill(1, 6, 0, 6, 1, 7, g)
                m.fill(0, 0, 0, 1, 7, 7, g)
                m.fill(7, 0, 0, 1, 7, 7, g)
                m.fill(1, 0, 0, 6, 7, 1, g)
                m.fill(3, 7, 1, 2, 1, 2, g)
                if (look.headgear == Headgear.MASK) m.fill(1, 0, 7, 6, 2, 1, P.shade(g, 0.8))
                if (look.headgear == Headgear.DEEP_HOOD) {
                    m.fill(0, 4, 7, 8, 3, 1, g)
                    m.fill(0, 0, 7, 1, 4, 1, g)
                    m.fill(7, 0, 7, 1, 4, 1, g)
                    m.fill(1, 0, 6, 6, 4, 1, P.shade(skin, 0.45))
                    m[2, 2, 6] = glow(look.eyes)
                    m[5, 2, 6] = glow(look.eyes)
                }
            }
            Headgear.CIRCLET -> {
                m.fill(1, 3, 6, 6, 1, 1, g)
                m.fill(0, 3, 1, 1, 1, 6, g)
                m.fill(7, 3, 1, 1, 1, 6, g)
                m[3, 3, 7] = glow(P.argb(0x6FC8FF))
                m.fill(1, 0, 0, 6, 6, 1, look.hair)
                m.fill(2, -1, 0, 4, 1, 1, look.hair)
            }
            Headgear.BUN -> m.fill(3, 5, 0, 2, 2, 2, look.hair)
            Headgear.CAP -> {
                m.fill(1, 6, 1, 6, 1, 6, g)
                m.fill(1, 5, 7, 6, 1, 1, P.shade(g, 0.8))
            }
            Headgear.BEARD -> {
                m.fill(1, 0, 6, 6, 2, 2, look.hair)
                m.fill(2, 1, 7, 4, 1, 1, P.shade(look.hair, 0.85))
                m.fill(1, 3, 1, 1, 2, 3, look.hair)
                m.fill(6, 3, 1, 1, 2, 3, look.hair)
            }
            Headgear.SKULL -> {
                m.fill(2, 2, 6, 2, 2, 1, P.argb(0x2A2420))
                m.fill(4, 2, 6, 2, 2, 1, P.argb(0x2A2420))
                m[2, 2, 6] = glow(look.eyes)
                m[5, 2, 6] = glow(look.eyes)
                m.fill(2, 0, 6, 4, 1, 1, P.argb(0x6E6656))
            }
        }
        return m
    }

    private fun torso(look: Look): VoxelModel {
        val m = VoxelModel(6, 6, 4)
        for (y in 0 until 6) for (z in 0 until 4) for (x in 0 until 6) m[x, y, z] = jitter(look.tunic, x, y, z, 0.05)
        m.fill(0, 1, 0, 6, 1, 4, look.accent)
        if (look.skeletal) {
            for (y in listOf(2, 4)) m.fill(1, y, 3, 4, 1, 1, P.argb(0x5E5646))
            m.fill(2, 1, 1, 2, 4, 2, P.argb(0x3A3428))
        }
        if (look.held == Held.SWORD_SHIELD) m.fill(2, 2, 3, 2, 4, 1, look.cape ?: look.accent)
        return m
    }

    private fun arm(look: Look): VoxelModel {
        val m = VoxelModel(2, 6, 2)
        m.fill(0, 2, 0, 2, 4, 2, P.shade(look.tunic, 0.92))
        m.fill(0, 0, 0, 2, 2, 2, look.skin)
        return m
    }

    private fun leg(look: Look): VoxelModel {
        val m = VoxelModel(2, 5, 2)
        m.fill(0, 2, 0, 2, 3, 2, look.pants)
        m.fill(0, 0, 0, 2, 2, 2, look.boots)
        m.fill(0, 0, 2, 2, 1, 0, look.boots)
        return m
    }

    private fun skirt(look: Look): VoxelModel {
        val m = VoxelModel(7, 5, 5)
        for (y in 0 until 5) {
            val inset = if (y >= 3) 1 else 0
            for (z in inset until 5 - inset) for (x in inset until 7 - inset) m[x, y, z] = jitter(look.tunic, x, y, z, 0.05)
        }
        m.fill(0, 0, 0, 7, 1, 5, look.accent)
        m.fill(1, 0, 1, 5, 1, 3, look.tunic)
        return m
    }

    private fun cape(color: Int): VoxelModel {
        val m = VoxelModel(6, 9, 1)
        for (y in 0 until 9) for (x in 0 until 6) m[x, y, 0] = if (y == 0) P.shade(color, 0.7) else jitter(color, x, y, 0, 0.06)
        return m
    }

    private fun held(look: Look): Pair<VoxelModel, Vec3f>? {
        val m = VoxelModel(5, 18, 9)
        val grip = Vec3f(2f, 12f, 4f)
        when (look.held) {
            Held.NONE -> return null
            Held.SWORD_SHIELD, Held.RUSTY_SWORD -> {
                val rusty = look.held == Held.RUSTY_SWORD
                return rotatedSword(if (rusty) P.argb(0x9A8A7A) else P.STEEL, rusty)
            }
            Held.BOW -> {
                for (y in 6 until 18) {
                    val bend = if (y < 9 || y > 14) 1 else 0
                    m[2, y, 4 + bend] = P.WOOD
                }
                m.fill(2, 6, 4, 1, 12, 1, P.WOOD)
                for (y in 7 until 17) m[2, y, 3] = P.argb(0xE8E0C8)
                m.fill(2, 7, 4, 1, 10, 1, 0)
                m.fill(2, 7, 5, 1, 10, 1, P.WOOD)
                return m to Vec3f(2f, 12f, 4f)
            }
            Held.LANTERN_STAFF, Held.OLD_STAFF, Held.BONE_STAFF, Held.LANTERN_POLE -> {
                val wood = if (look.held == Held.BONE_STAFF) P.argb(0x3A2E2A) else P.WOOD
                m.fill(2, 0, 4, 1, 16, 1, wood)
                when (look.held) {
                    Held.LANTERN_STAFF -> {
                        m.fill(1, 15, 3, 3, 3, 3, glow(P.GLOW))
                        m[2, 16, 4] = glow(P.argb(0xFFFFFF))
                    }
                    Held.BONE_STAFF -> {
                        m.fill(1, 15, 3, 3, 3, 3, P.BONE)
                        m[1, 16, 5] = glow(P.GLOW_GREEN)
                        m[3, 16, 5] = glow(P.GLOW_GREEN)
                    }
                    Held.LANTERN_POLE -> {
                        m.fill(2, 15, 5, 1, 1, 3, P.WOOD_DARK)
                        m.fill(1, 11, 6, 3, 4, 3, P.argb(0x2E2A30))
                        m.fill(2, 12, 7, 1, 2, 1, glow(P.GLOW))
                        m.fill(1, 12, 6, 3, 2, 1, glow(P.GLOW))
                    }
                    else -> m.fill(1, 15, 3, 3, 2, 2, P.WOOD_DARK)
                }
                return m to grip
            }
            Held.DAGGERS -> {
                m.fill(2, 12, 4, 1, 1, 1, P.WOOD_DARK)
                m.fill(2, 12, 5, 1, 1, 3, P.STEEL)
                return m to grip
            }
            Held.HAMMER -> {
                m.fill(2, 10, 4, 1, 1, 6, P.WOOD)
                m.fill(1, 9, 8, 3, 3, 2, P.STEEL_DARK)
                return m to grip
            }
        }
    }

    private fun rotatedSword(blade: Int, rusty: Boolean): Pair<VoxelModel, Vec3f> {
        val m = VoxelModel(5, 18, 9)
        m.fill(2, 10, 4, 1, 3, 1, P.WOOD_DARK)
        m.fill(1, 13, 4, 3, 1, 1, if (rusty) P.argb(0x5E4A3A) else P.GOLD)
        m.fill(2, 14, 4, 1, if (rusty) 3 else 4, 1, blade)
        m[2, 17, 4] = P.shade(blade, 1.1)
        val forward = VoxelModel(5, 9, 18)
        for (y in 0 until m.sy) for (z in 0 until m.sz) for (x in 0 until m.sx) {
            val c = m[x, y, z]
            if (c != 0) forward[x, z, y] = c
        }
        return forward to Vec3f(2f, 4f, 11f)
    }

    private fun shield(look: Look): VoxelModel {
        val m = VoxelModel(1, 6, 5)
        m.fill(0, 0, 0, 1, 6, 5, P.argb(0x6E4A2E))
        m.fill(0, 1, 1, 1, 4, 3, look.cape ?: P.STEEL)
        m[0, 3, 2] = P.GOLD
        return m
    }

    fun humanoid(look: Look): Rig {
        val parts = LinkedHashMap<Part, RigPart>()
        parts[Part.TORSO] = RigPart(torso(look), Vec3f(3f, 0f, 2f), Vec3f(0f, 5f, 0f))
        parts[Part.HEAD] = RigPart(head(look), Vec3f(4f, 0f, 4f), Vec3f(0f, 11f, 0f))
        parts[Part.ARM_L] = RigPart(arm(look), Vec3f(1f, 6f, 1f), Vec3f(-4f, 11f, 0f))
        parts[Part.ARM_R] = RigPart(arm(look), Vec3f(1f, 6f, 1f), Vec3f(4f, 11f, 0f))
        if (look.robe) {
            parts[Part.SKIRT] = RigPart(skirt(look), Vec3f(3.5f, 5f, 2.5f), Vec3f(0f, 5f, 0f))
        } else {
            parts[Part.LEG_L] = RigPart(leg(look), Vec3f(1f, 5f, 1f), Vec3f(-1.5f, 5f, 0f))
            parts[Part.LEG_R] = RigPart(leg(look), Vec3f(1f, 5f, 1f), Vec3f(1.5f, 5f, 0f))
        }
        look.cape?.let { parts[Part.CAPE] = RigPart(cape(it), Vec3f(3f, 9f, 1f), Vec3f(0f, 11f, -2f)) }
        held(look)?.let { (model, grip) ->
            val handFromShoulder = Vec3f(grip.x, grip.y + 6f, grip.z)
            parts[Part.HELD] = RigPart(model, handFromShoulder, Vec3f(4f, 11f, 0f))
        }
        if (look.held == Held.SWORD_SHIELD) parts[Part.SHIELD] = RigPart(shield(look), Vec3f(1f, 7f, 2.5f), Vec3f(-5f, 11f, 0f))
        return Rig(RigKind.HUMANOID, HUMAN_SCALE, parts)
    }

    private fun slime(): Rig {
        val m = VoxelModel(11, 10, 11)
        val body = P.argb(0x5FB04A)
        m.ellipsoid(5.5, 3.6, 5.5, 5.4, 3.8, 5.4) { x, y, z -> if (y > 4) jitter(P.argb(0x7CC860), x, y, z) else jitter(body, x, y, z) }
        m[3, 4, 10] = P.EYE
        m[7, 4, 10] = P.EYE
        m[3, 5, 10] = P.argb(0xFFFFFF)
        m.fill(5, 7, 5, 1, 2, 1, P.argb(0xF2E6C8))
        m.fill(4, 9, 4, 3, 1, 3, glow(P.EMBER))
        return Rig(RigKind.SLIME, 0.07f, mapOf(Part.BODY to RigPart(m, Vec3f(5.5f, 0f, 5.5f), Vec3f(0f, 0f, 0f))))
    }

    private fun wolf(): Rig {
        val fur = P.argb(0x4A5468)
        val light = P.argb(0x76829A)
        val body = VoxelModel(6, 5, 11)
        for (y in 0 until 5) for (z in 0 until 11) for (x in 0 until 6) body[x, y, z] = jitter(if (y == 0) light else fur, x, y, z)
        body.fill(0, 4, 0, 1, 1, 11, 0)
        body.fill(5, 4, 0, 1, 1, 11, 0)
        val head = VoxelModel(5, 5, 7)
        head.fill(0, 0, 0, 5, 4, 4, fur)
        head.fill(1, 0, 4, 3, 2, 3, light)
        head[2, 1, 6] = P.EYE
        head.fill(0, 4, 1, 1, 1, 2, fur)
        head.fill(4, 4, 1, 1, 1, 2, fur)
        head[0, 2, 4] = glow(P.argb(0xFFE14A))
        head[4, 2, 4] = glow(P.argb(0xFFE14A))
        val leg = VoxelModel(2, 5, 2).apply { fill(0, 0, 0, 2, 5, 2, P.shade(fur, 0.8)) }
        val tail = VoxelModel(2, 2, 5).apply { fill(0, 0, 0, 2, 2, 5, fur); this[0, 1, 0] = light }
        val parts = linkedMapOf(
            Part.BODY to RigPart(body, Vec3f(3f, 0f, 5.5f), Vec3f(0f, 5f, 0f)),
            Part.HEAD to RigPart(head, Vec3f(2.5f, 1f, 0f), Vec3f(0f, 8f, 5f)),
            Part.LEG_FL to RigPart(leg, Vec3f(1f, 5f, 1f), Vec3f(-2f, 5f, 3.5f)),
            Part.LEG_FR to RigPart(leg, Vec3f(1f, 5f, 1f), Vec3f(2f, 5f, 3.5f)),
            Part.LEG_BL to RigPart(leg, Vec3f(1f, 5f, 1f), Vec3f(-2f, 5f, -3.5f)),
            Part.LEG_BR to RigPart(leg, Vec3f(1f, 5f, 1f), Vec3f(2f, 5f, -3.5f)),
            Part.TAIL to RigPart(tail, Vec3f(1f, 1f, 5f), Vec3f(0f, 9f, -5.5f)),
        )
        return Rig(RigKind.WOLF, 0.075f, parts)
    }

    private fun wraith(): Rig {
        val robe = P.argb(0x3A2450)
        val robeLight = P.argb(0x5A3A78)
        val body = VoxelModel(14, 16, 10)
        for (y in 0 until 16) {
            val half = 3 + y / 3
            val inset = (7 - half).coerceAtLeast(0)
            for (z in 1 until 9) for (x in inset until 14 - inset) {
                if (y < 3 && (x + z + y) % 3 == 0) continue
                body[x, 15 - y, z] = jitter(if (y % 5 == 0) robeLight else robe, x, y, z)
            }
        }
        for (i in 0 until 7) body[3 + hash(i, 1, 2) % 8, 3 + hash(i, 2, 3) % 10, 9] = glow(P.GLOW_CYAN)
        val head = VoxelModel(10, 10, 10)
        head.ellipsoid(5.0, 5.0, 5.0, 5.0, 5.0, 5.0) { x, y, z -> jitter(robe, x, y, z) }
        head.fill(2, 2, 7, 6, 5, 3, P.argb(0x0A0610))
        head.fill(3, 4, 7, 1, 2, 1, glow(P.GLOW_CYAN))
        head.fill(6, 4, 7, 1, 2, 1, glow(P.GLOW_CYAN))
        val arm = VoxelModel(3, 11, 3)
        arm.fill(0, 3, 0, 3, 8, 3, robe)
        arm.fill(0, 0, 0, 1, 3, 1, P.BONE)
        arm.fill(2, 0, 0, 1, 3, 1, P.BONE)
        arm.fill(1, 0, 2, 1, 3, 1, P.BONE)
        val parts = linkedMapOf(
            Part.BODY to RigPart(body, Vec3f(7f, 0f, 5f), Vec3f(0f, 2f, 0f)),
            Part.HEAD to RigPart(head, Vec3f(5f, 0f, 5f), Vec3f(0f, 16f, 0f)),
            Part.ARM_L to RigPart(arm, Vec3f(1.5f, 11f, 1.5f), Vec3f(-8f, 16f, 1f)),
            Part.ARM_R to RigPart(arm, Vec3f(1.5f, 11f, 1.5f), Vec3f(8f, 16f, 1f)),
        )
        return Rig(RigKind.WRAITH, 0.11f, parts)
    }

    fun prop(p: Prop, x: Int, y: Int): VoxelModel = when (p) {
        Prop.OAK -> oak(x, y)
        Prop.PINE -> pine(x, y)
        Prop.DEAD_TREE -> deadTree(x, y)
        Prop.ROCK -> rock(x, y)
        Prop.LANTERN -> lantern()
        Prop.GRAVE -> grave(x, y)
        Prop.FENCE -> fence()
    }

    private fun oak(tx: Int, ty: Int): VoxelModel {
        val m = VoxelModel(11, 16, 11)
        val tall = hash(tx, ty, 1) % 3
        val bark = P.argb(0x5A3A24)
        m.fill(4, 0, 4, 2, 6 + tall, 2, bark)
        m[3, 0, 4] = bark
        m[6, 0, 5] = bark
        val shift = (hash(tx, ty, 2) % 30) / 100.0
        val leaf = P.shade(P.argb(0x3C7340), 0.85 + shift)
        val dark = P.shade(P.argb(0x2D5A2E), 0.85 + shift)
        val light = P.shade(P.argb(0x5A9A50), 0.85 + shift)
        val cy = 9.5 + tall
        m.ellipsoid(5.5, cy, 5.5, 5.2, 3.9, 5.2) { x, y, z ->
            val n = hash(x + tx * 11, y + z * 7, ty) % 100
            when {
                y > cy + 1.5 && n < 60 -> light
                n < 30 -> dark
                else -> leaf
            }
        }
        for (i in 0 until 6) {
            val x = hash(tx, ty, 10 + i) % 11
            val z = hash(tx, ty, 20 + i) % 11
            val y = (cy - 3 + hash(tx, ty, 30 + i) % 3).toInt()
            m[x, y, z] = 0
        }
        if (hash(tx, ty, 40) % 4 == 0) m[2, (cy + 1).toInt(), 9] = glow(P.argb(0xFF6A5A))
        return m
    }

    private fun pine(tx: Int, ty: Int): VoxelModel {
        val m = VoxelModel(9, 17, 9)
        m.fill(4, 0, 4, 1, 4, 1, P.argb(0x4A3020))
        val green = P.shade(P.argb(0x285A4A), 0.9 + (hash(tx, ty, 3) % 20) / 100.0)
        val tip = P.shade(green, 1.25)
        var y = 3
        for ((r, h) in listOf(4 to 3, 3 to 3, 2 to 3, 1 to 2)) {
            for (yy in y until y + h) {
                val rr = r - (yy - y) / 2
                for (z in 4 - rr..4 + rr) for (x in 4 - rr..4 + rr) {
                    if (abs(x - 4) + abs(z - 4) > rr + 1) continue
                    m[x, yy, z] = if (yy == y + h - 1) tip else jitter(green, x, yy, z)
                }
            }
            y += h
        }
        m.fill(4, y, 4, 1, 2, 1, tip)
        return m
    }

    private fun deadTree(tx: Int, ty: Int): VoxelModel {
        val m = VoxelModel(9, 14, 9)
        val bark = P.argb(0x5B4E5E)
        m.fill(4, 0, 4, 1, 10, 1, bark)
        m.fill(3, 0, 4, 1, 2, 1, bark)
        for (i in 1..3) {
            m[4 - i, 6 + i, 4] = bark
            m[4 + i, 8 + i / 2, 4 + i / 2] = bark
        }
        m[4, 10, 4 + 1] = bark
        m[4, 11, 4 + 2] = bark
        if (hash(tx, ty, 5) % 2 == 0) {
            m[4, 7, 3] = bark
            m[4, 8, 2] = bark
            m[4, 9, 1] = bark
        }
        return m
    }

    private fun rock(tx: Int, ty: Int): VoxelModel {
        val m = VoxelModel(7, 5, 7)
        m.ellipsoid(3.5, 1.2, 3.5, 3.4, 3.4, 3.0) { x, y, z -> if (y >= 3) jitter(P.argb(0x5A7A4A), x, y, z) else jitter(P.argb(0x7C7C88), x, y, z, 0.12) }
        return m
    }

    private fun lantern(): VoxelModel {
        val m = VoxelModel(5, 13, 5)
        val iron = P.argb(0x2E2A30)
        m.fill(2, 0, 2, 1, 9, 1, iron)
        m.fill(1, 0, 1, 3, 1, 3, iron)
        m.fill(0, 9, 0, 5, 1, 5, iron)
        m.fill(0, 12, 0, 5, 1, 5, iron)
        m.fill(1, 10, 1, 3, 2, 3, glow(P.GLOW))
        m.fill(0, 10, 0, 1, 2, 1, iron)
        m.fill(4, 10, 0, 1, 2, 1, iron)
        m.fill(0, 10, 4, 1, 2, 1, iron)
        m.fill(4, 10, 4, 1, 2, 1, iron)
        return m
    }

    private fun grave(tx: Int, ty: Int): VoxelModel {
        val m = VoxelModel(6, 8, 4)
        val stone = P.argb(0x7E7E8A)
        m.fill(0, 0, 0, 6, 1, 4, P.argb(0x3E2E28))
        for (y in 1 until 7) for (x in 1 until 5) m[x, y, 1] = jitter(stone, x, y, 1, 0.1)
        m.fill(2, 7, 1, 2, 1, 1, stone)
        m.fill(2, 3, 2, 2, 1, 1, P.argb(0x5A5A66))
        m.fill(2, 2, 2, 1, 3, 0, 0)
        if (hash(tx, ty, 9) % 3 == 0) m[4, 1, 2] = glow(P.argb(0xA0FFD0))
        return m
    }

    private fun fence(): VoxelModel {
        val m = VoxelModel(8, 7, 1)
        val iron = P.argb(0x3A3A44)
        for (x in listOf(0, 3, 6)) m.fill(x, 0, 0, 1, 7, 1, iron)
        m.fill(0, 2, 0, 8, 1, 1, iron)
        m.fill(0, 5, 0, 8, 1, 1, iron)
        return m
    }

    fun loot(item: ItemType?): VoxelModel {
        val canvas = if (item == null) Art.coin() else Art.item(item)
        val m = VoxelMesher.extrude(canvas, 2)
        if (item == null || item == ItemType.HEALTH_POTION || item == ItemType.GLOWCAP) {
            for (i in m.colors.indices) if (m.colors[i] != 0 && m.colors[i] != Palette.OUTLINE) m.colors[i] = (m.colors[i] and 0xFFFFFF) or (190 shl 24)
        }
        return m
    }
}
