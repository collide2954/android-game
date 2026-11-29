package emberwood.client

import emberwood.CharacterClass
import emberwood.NpcType
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

object Humanoids {
    private val P = Palette
    const val HIP = 0.9f
    const val SHOULDER = 1.41f
    const val NECK = 1.5f

    fun hero(cls: CharacterClass): MeshRig = build(Art.look(cls))

    fun npc(type: NpcType): MeshRig = build(Art.look(type))

    fun skeleton(held: Held): MeshRig = build(
        Look(P.BONE, P.BONE, P.BONE, P.BONE, P.argb(0xA89F88), P.argb(0x5E5646), Headgear.SKULL, P.BONE, held, eyes = P.argb(0xFF4A3A), skeletal = true),
    )

    private fun cloth(base: Int, s: Sample, y: Float, folds: Float = 7f): Int {
        val fold = 0.93f + 0.07f * sin(s.angle * folds + y * 23f)
        val ao = 0.82f + 0.18f * s.t
        return P.shade(base, (fold * ao).toDouble())
    }

    private fun glow(c: Int, a: Int = 90) = (c and 0xFFFFFF) or (a shl 24)

    fun build(look: Look): MeshRig {
        val parts = LinkedHashMap<Part, MeshPart>()
        parts[Part.LEG_L] = MeshPart(leg(look), Vec3f(-0.095f, HIP, 0f))
        parts[Part.LEG_R] = MeshPart(leg(look), Vec3f(0.095f, HIP, 0f))
        parts[Part.TORSO] = MeshPart(torso(look), Vec3f(0f, HIP, 0f))
        parts[Part.HEAD] = MeshPart(head(look), Vec3f(0f, NECK, 0f))
        parts[Part.ARM_L] = MeshPart(arm(look, left = true), Vec3f(-0.215f, SHOULDER, 0f))
        parts[Part.ARM_R] = MeshPart(arm(look, left = false), Vec3f(0.215f, SHOULDER, 0f))
        look.cape?.let { parts[Part.CAPE] = MeshPart(cape(it), Vec3f(0f, SHOULDER + 0.02f, -0.13f)) }
        held(look)?.let { parts[Part.HELD] = MeshPart(it, Vec3f(0.215f, SHOULDER, 0f)) }
        if (look.held == Held.SWORD_SHIELD) parts[Part.SHIELD] = MeshPart(shield(look), Vec3f(-0.215f, SHOULDER, 0f))
        return MeshRig(RigKind.HUMANOID, parts)
    }

    private fun leg(look: Look): MeshData {
        val b = ProcBuilder()
        val thin = if (look.skeletal) 0.55f else 1f
        val pants = look.pants
        b.lathe(
            listOf(
                Ring(0.04f, 0.085f * thin, 0.09f * thin), Ring(-0.12f, 0.075f * thin, 0.08f * thin), Ring(-0.3f, 0.062f * thin, 0.066f * thin),
                Ring(-0.42f, 0.052f * thin, 0.056f * thin, oz = 0.01f), Ring(-0.56f, 0.056f * thin, 0.062f * thin, oz = -0.005f), Ring(-0.72f, 0.045f * thin, 0.048f * thin),
            ),
            10,
        ) { s -> cloth(pants, s, s.t, 5f) }
        val boot = look.boots
        b.lathe(
            listOf(Ring(-0.6f, 0.06f, 0.064f), Ring(-0.66f, 0.064f, 0.068f), Ring(-0.8f, 0.056f, 0.06f), Ring(-0.84f, 0.058f, 0.07f, oz = 0.02f)),
            10,
        ) { s -> P.shade(boot, 0.85 + 0.15 * s.t) }
        b.ellipsoid(0f, -0.855f, 0.045f, 0.062f, 0.045f, 0.11f, 10, 6, from = 0f) { P.shade(boot, 0.9) }
        b.lathe(listOf(Ring(-0.6f, 0.066f, 0.07f), Ring(-0.63f, 0.068f, 0.072f)), 10) { P.shade(look.accent, 0.8) }
        return b.build()
    }

    private fun torso(look: Look): MeshData {
        val b = ProcBuilder()
        val t = look.tunic
        if (look.skeletal) {
            b.lathe(listOf(Ring(-0.02f, 0.11f, 0.07f), Ring(0.08f, 0.12f, 0.075f), Ring(0.12f, 0.05f, 0.04f)), 10) { P.shade(t, 0.9) }
            b.lathe(listOf(Ring(0.1f, 0.025f, 0.025f, oz = -0.03f), Ring(0.6f, 0.025f, 0.025f, oz = -0.04f)), 6) { P.shade(t, 0.85) }
            for (i in 0 until 5) {
                val y = 0.28f + i * 0.055f
                val w = 0.1f + 0.012f * (if (i < 3) i else 5 - i)
                b.lathe(listOf(Ring(y, w, w * 0.62f, oz = 0.01f), Ring(y + 0.022f, w, w * 0.62f, oz = 0.01f)), 12) { P.shade(t, 0.95) }
            }
            b.lathe(listOf(Ring(0.5f, 0.17f, 0.06f), Ring(0.53f, 0.17f, 0.06f)), 10) { P.shade(t, 0.9) }
            b.lathe(listOf(Ring(0.52f, 0.035f, 0.035f), Ring(0.64f, 0.03f, 0.03f)), 6) { t }
            return b.build()
        }
        val hemBottom = if (look.robe) -0.86f else -0.16f
        val flare = if (look.robe) 0.27f else 0.17f
        b.lathe(
            listOf(
                Ring(hemBottom, flare, flare * 0.85f), Ring(hemBottom + 0.04f, flare * 0.97f, flare * 0.82f),
                Ring(0f, 0.155f, 0.11f), Ring(0.12f, 0.14f, 0.1f), Ring(0.22f, 0.15f, 0.105f),
                Ring(0.36f, 0.175f, 0.115f, oz = 0.005f), Ring(0.47f, 0.19f, 0.11f), Ring(0.53f, 0.15f, 0.09f), Ring(0.57f, 0.07f, 0.06f),
            ),
            14,
        ) { s -> cloth(t, s, s.t, if (look.robe) 9f else 6f) }
        b.lathe(listOf(Ring(0.07f, 0.16f, 0.115f), Ring(0.12f, 0.16f, 0.115f)), 14) { P.shade(look.accent, 0.9) }
        b.box(0f, 0.095f, 0.113f, 0.03f, 0.024f, 0.008f, P.GOLD)
        if (look.robe) b.lathe(listOf(Ring(hemBottom - 0.002f, flare + 0.005f, flare * 0.86f), Ring(hemBottom + 0.05f, flare * 0.98f + 0.005f, flare * 0.84f)), 14) { look.accent }
        b.lathe(listOf(Ring(0.52f, 0.12f, 0.085f), Ring(0.56f, 0.09f, 0.075f), Ring(0.58f, 0.065f, 0.06f)), 12) { P.shade(look.accent, 0.85) }
        b.lathe(listOf(Ring(0.55f, 0.048f, 0.048f), Ring(0.66f, 0.044f, 0.044f)), 10) { look.skin }
        when (look.held) {
            Held.SWORD_SHIELD -> {
                b.box(0f, 0.2f, 0.118f, 0.085f, 0.24f, 0.01f, look.cape ?: look.accent)
                b.box(0f, 0.28f, 0.13f, 0.03f, 0.03f, 0.005f, P.GOLD)
                for (side in listOf(-1f, 1f)) b.ellipsoid(side * 0.17f, 0.49f, 0f, 0.085f, 0.06f, 0.09f, 10, 6, from = -0.2f) { s -> P.shade(P.STEEL, 0.85 + 0.15 * s.t) }
            }
            Held.BOW -> {
                b.at(0.07f, 0.3f, -0.13f, rotZ = -0.35f) {
                    b.lathe(listOf(Ring(-0.2f, 0.045f, 0.045f), Ring(0.18f, 0.05f, 0.05f)), 8) { P.WOOD_DARK }
                    for (i in -1..1) b.box(i * 0.02f, 0.25f, 0f, 0.004f, 0.08f, 0.004f, P.argb(0xE8E0C8))
                }
                b.box(0f, 0.3f, 0.112f, 0.012f, 0.22f, 0.006f, P.WOOD_DARK)
            }
            Held.DAGGERS -> for (side in listOf(-1f, 1f)) b.box(side * 0.11f, 0.06f, 0.06f, 0.01f, 0.05f, 0.02f, P.STEEL)
            Held.BONE_STAFF -> b.ellipsoid(0f, 0.3f, 0.118f, 0.03f, 0.035f, 0.012f, 8, 4) { glow(P.GLOW_GREEN) }
            Held.HAMMER -> b.box(0f, -0.05f, 0.125f, 0.12f, 0.2f, 0.01f, P.argb(0x5A3E2A))
            else -> Unit
        }
        return b.build()
    }

    private fun arm(look: Look, left: Boolean): MeshData {
        val b = ProcBuilder()
        val thin = if (look.skeletal) 0.5f else 1f
        val sleeve = P.shade(look.tunic, 0.95)
        b.ellipsoid(0f, -0.02f, 0f, 0.07f * thin + 0.005f, 0.065f, 0.07f * thin + 0.005f, 10, 6) { s -> cloth(sleeve, s, s.t) }
        b.lathe(listOf(Ring(-0.02f, 0.062f * thin, 0.062f * thin), Ring(-0.16f, 0.052f * thin, 0.054f * thin), Ring(-0.28f, 0.045f * thin, 0.047f * thin)), 10) { s -> cloth(sleeve, s, s.t) }
        b.at(0f, -0.28f, 0f, rotX = -0.3f) {
            val cuff = if (look.robe) look.tunic else P.shade(look.accent, 0.8)
            b.lathe(listOf(Ring(0f, 0.046f * thin, 0.048f * thin), Ring(-0.14f, 0.043f * thin, 0.044f * thin), Ring(-0.25f, 0.036f * thin, 0.038f * thin)), 10) { s ->
                if (s.t > 0.6f && !look.skeletal) cuff else cloth(if (look.skeletal) look.skin else sleeve, s, s.t)
            }
            b.ellipsoid(0f, -0.29f, 0.01f, 0.036f, 0.05f, 0.03f, 8, 6) { look.skin }
            b.ellipsoid(if (left) 0.03f else -0.03f, -0.27f, 0.025f, 0.012f, 0.024f, 0.012f, 6, 4) { look.skin }
            if (look.held == Held.SWORD_SHIELD) b.lathe(listOf(Ring(-0.1f, 0.05f, 0.052f), Ring(-0.22f, 0.044f, 0.046f)), 10) { s -> P.shade(P.STEEL, 0.8 + 0.2 * s.t) }
        }
        return b.build()
    }

    private fun head(look: Look): MeshData {
        val b = ProcBuilder()
        val skin = if (look.headgear == Headgear.DEEP_HOOD) P.shade(look.skin, 0.5) else look.skin
        if (look.headgear == Headgear.SKULL) {
            b.ellipsoid(0f, 0.15f, 0f, 0.1f, 0.11f, 0.11f, 14, 10) { s -> P.shade(look.skin, 0.88 + 0.12 * s.t) }
            b.ellipsoid(0f, 0.06f, 0.035f, 0.07f, 0.04f, 0.07f, 12, 6) { P.shade(look.skin, 0.85) }
            for (side in listOf(-1f, 1f)) {
                b.ellipsoid(side * 0.04f, 0.15f, 0.085f, 0.028f, 0.03f, 0.02f, 8, 6) { P.argb(0x1A1410) }
                b.ellipsoid(side * 0.04f, 0.15f, 0.098f, 0.009f, 0.009f, 0.006f, 6, 4) { glow(look.eyes, 40) }
            }
            for (i in -2..2) b.box(i * 0.014f, 0.045f, 0.1f, 0.005f, 0.012f, 0.004f, P.shade(look.skin, 1.05))
            return b.build()
        }
        b.ellipsoid(0f, 0.14f, 0f, 0.1f, 0.125f, 0.11f, 16, 12) { s -> P.shade(skin, 0.86 + 0.14 * s.t) }
        b.ellipsoid(0f, 0.06f, 0.035f, 0.07f, 0.055f, 0.07f, 12, 8) { P.shade(skin, 0.95) }
        b.ellipsoid(0f, 0.12f, 0.108f, 0.016f, 0.026f, 0.02f, 8, 6) { P.shade(skin, 0.97) }
        for (side in listOf(-1f, 1f)) {
            b.ellipsoid(side * 0.098f, 0.13f, -0.005f, 0.014f, 0.03f, 0.02f, 8, 6) { P.shade(skin, 0.9) }
            b.ellipsoid(side * 0.038f, 0.145f, 0.094f, 0.017f, 0.012f, 0.012f, 8, 6) { P.argb(0xF4F0E8) }
            b.ellipsoid(side * 0.038f, 0.145f, 0.103f, 0.009f, 0.01f, 0.006f, 8, 4) { if (look.headgear == Headgear.DEEP_HOOD) glow(look.eyes, 30) else look.eyes }
            b.box(side * 0.04f, 0.175f, 0.1f, 0.022f, 0.005f, 0.006f, P.shade(look.hair, 0.85))
        }
        b.box(0f, 0.075f, 0.104f, 0.022f, 0.004f, 0.004f, P.shade(skin, 0.7))
        val hair = look.hair
        val bald = look.headgear == Headgear.BEARD
        if (!bald) {
            b.ellipsoid(0f, 0.15f, -0.012f, 0.108f, 0.135f, 0.12f, 16, 6, from = 0.35f) { s -> P.shade(hair, 0.85 + 0.2 * s.t + 0.05 * sin(s.angle * 11.0)) }
            b.ellipsoid(0f, 0.15f, -0.012f, 0.108f, 0.135f, 0.12f, 16, 6, from = -0.45f, to = 0.36f, openFront = 1.05f) { s -> P.shade(hair, 0.82 + 0.1 * s.t + 0.05 * sin(s.angle * 11.0)) }
            b.box(0f, 0.205f, 0.095f, 0.07f, 0.018f, 0.012f, P.shade(hair, 0.9))
        }
        val g = look.gearColor
        when (look.headgear) {
            Headgear.HELM -> {
                b.ellipsoid(0f, 0.15f, -0.005f, 0.122f, 0.145f, 0.128f, 16, 6, from = 0.3f) { s -> P.shade(g, 0.8 + 0.25 * s.t) }
                b.ellipsoid(0f, 0.15f, -0.005f, 0.122f, 0.145f, 0.128f, 16, 6, from = -0.4f, to = 0.31f, openFront = 0.95f) { s -> P.shade(g, 0.75 + 0.2 * s.t) }
                b.lathe(listOf(Ring(0.19f, 0.124f, 0.13f), Ring(0.21f, 0.126f, 0.132f)), 16) { P.shade(g, 0.7) }
                b.box(0f, 0.165f, 0.125f, 0.011f, 0.04f, 0.01f, P.shade(g, 0.9))
                b.at(0f, 0.28f, -0.02f, rotX = -0.5f) { b.lathe(listOf(Ring(0f, 0.02f, 0.05f), Ring(0.08f, 0.025f, 0.07f), Ring(0.14f, 0.005f, 0.02f)), 8) { look.cape ?: P.GOLD } }
            }
            Headgear.HOOD, Headgear.MASK, Headgear.DEEP_HOOD -> {
                val forward = if (look.headgear == Headgear.DEEP_HOOD) 0.035f else 0f
                b.ellipsoid(0f, 0.16f, -0.02f + forward, 0.128f, 0.148f, 0.135f, 16, 10, from = -0.35f, openFront = if (look.headgear == Headgear.DEEP_HOOD) 0.75f else 0.95f) { s -> cloth(g, s, s.t) }
                b.ellipsoid(0f, 0.16f, -0.02f + forward, 0.128f, 0.148f, 0.135f, 16, 3, from = 0.62f) { s -> cloth(g, s, s.t) }
                b.lathe(listOf(Ring(-0.02f, 0.15f, 0.12f, oz = -0.03f), Ring(0.08f, 0.13f, 0.12f, oz = -0.03f), Ring(0.16f, 0.1f, 0.1f, oz = -0.04f)), 14) { s -> cloth(P.shade(g, 0.92), s, s.t) }
                b.at(0f, 0.27f, -0.1f, rotX = -1.0f) { b.lathe(listOf(Ring(0f, 0.04f, 0.04f), Ring(0.09f, 0.005f, 0.005f)), 8) { g } }
                if (look.headgear == Headgear.MASK) b.ellipsoid(0f, 0.07f, 0.05f, 0.085f, 0.05f, 0.075f, 12, 8) { P.shade(g, 0.8) }
            }
            Headgear.CIRCLET -> {
                b.lathe(listOf(Ring(0.17f, 0.106f, 0.116f), Ring(0.185f, 0.107f, 0.117f)), 16) { P.GOLD }
                b.ellipsoid(0f, 0.178f, 0.118f, 0.012f, 0.012f, 0.008f, 6, 4) { glow(P.argb(0x6FC8FF)) }
                b.lathe(listOf(Ring(0.16f, 0.1f, 0.06f, oz = -0.06f), Ring(-0.2f, 0.12f, 0.06f, oz = -0.08f)), 12) { s -> P.shade(hair, 0.85 + 0.15 * sin(s.angle * 13.0)) }
            }
            Headgear.BUN -> b.ellipsoid(0f, 0.25f, -0.09f, 0.055f, 0.05f, 0.05f, 10, 8) { s -> P.shade(hair, 0.85 + 0.15 * s.t) }
            Headgear.CAP -> {
                b.ellipsoid(0f, 0.2f, -0.01f, 0.118f, 0.08f, 0.124f, 14, 8, from = 0f) { s -> cloth(g, s, s.t) }
                b.box(0f, 0.2f, 0.13f, 0.09f, 0.008f, 0.04f, P.shade(g, 0.8))
            }
            Headgear.BEARD -> {
                b.ellipsoid(0f, 0.04f, 0.06f, 0.09f, 0.08f, 0.06f, 12, 8) { s -> P.shade(hair, 0.85 + 0.15 * s.t) }
                b.box(0f, 0.09f, 0.108f, 0.04f, 0.008f, 0.008f, P.shade(hair, 0.9))
            }
            else -> Unit
        }
        return b.build()
    }

    private fun cape(color: Int): MeshData {
        val b = ProcBuilder()
        val rows = 8
        for (side in listOf(1f, -1f)) {
            for (i in 0 until rows) {
                val y0 = -i * 0.125f
                val y1 = -(i + 1) * 0.125f
                val w0 = 0.16f + i * 0.012f
                val w1 = 0.16f + (i + 1) * 0.012f
                val c0 = P.shade(color, 0.75 + 0.25 * (1 - i / rows.toDouble()))
                b.box(0f, (y0 + y1) / 2, side * 0.004f - 0.01f * sin(i * 0.6f), (w0 + w1) / 2, 0.0625f, 0.004f, c0)
            }
        }
        return b.build()
    }

    private fun held(look: Look): MeshData? {
        val b = ProcBuilder()
        val hand = { block: () -> Unit -> b.at(0f, -0.28f, 0f, rotX = -0.3f) { b.at(0f, -0.29f, 0.015f, block = block) } }
        when (look.held) {
            Held.NONE -> return null
            Held.SWORD_SHIELD, Held.RUSTY_SWORD -> hand {
                val blade = if (look.held == Held.RUSTY_SWORD) P.argb(0x9A8A7A) else P.STEEL
                b.at(0f, 0f, 0f, rotX = 1.2f) {
                    b.lathe(listOf(Ring(-0.06f, 0.014f, 0.014f), Ring(0.05f, 0.014f, 0.014f)), 8) { P.WOOD_DARK }
                    b.ellipsoid(0f, -0.07f, 0f, 0.02f, 0.02f, 0.02f, 8, 6) { P.GOLD }
                    b.box(0f, 0.06f, 0f, 0.07f, 0.012f, 0.016f, if (look.held == Held.RUSTY_SWORD) P.argb(0x5E4A3A) else P.GOLD)
                    b.lathe(listOf(Ring(0.07f, 0.03f, 0.007f), Ring(0.52f, 0.024f, 0.006f), Ring(0.6f, 0.002f, 0.002f)), 4) { s -> P.shade(blade, 0.85 + 0.25 * abs(sin(s.angle.toDouble()))) }
                }
            }
            Held.BOW -> hand {
                b.at(0f, 0f, 0.02f) {
                    for (i in -5 until 5) {
                        val a0 = i / 5f * 0.9f
                        val y0 = sin(a0) * 0.42f
                        val z0 = (1 - kotlin.math.cos(a0)) * 0.25f
                        b.ellipsoid(0f, y0, z0, 0.016f, 0.05f, 0.016f, 6, 4) { P.WOOD }
                    }
                    b.box(0f, 0f, 0.13f, 0.003f, 0.34f, 0.003f, P.argb(0xE8E0C8))
                }
            }
            Held.LANTERN_STAFF, Held.OLD_STAFF, Held.BONE_STAFF, Held.LANTERN_POLE -> hand {
                val wood = if (look.held == Held.BONE_STAFF) P.argb(0x3A2E2A) else P.WOOD
                b.lathe(listOf(Ring(-0.5f, 0.014f, 0.014f), Ring(0.85f, 0.018f, 0.018f)), 8) { s -> P.shade(wood, 0.85 + 0.15 * sin(s.t * 40.0)) }
                when (look.held) {
                    Held.LANTERN_STAFF -> {
                        b.lathe(listOf(Ring(0.82f, 0.02f, 0.02f), Ring(0.9f, 0.05f, 0.05f), Ring(0.96f, 0.02f, 0.02f)), 8) { P.GOLD }
                        b.ellipsoid(0f, 0.96f, 0f, 0.045f, 0.045f, 0.045f, 10, 8) { glow(P.GLOW, 40) }
                    }
                    Held.BONE_STAFF -> {
                        b.ellipsoid(0f, 0.9f, 0f, 0.06f, 0.06f, 0.06f, 10, 8) { P.BONE }
                        for (side in listOf(-1f, 1f)) b.ellipsoid(side * 0.022f, 0.91f, 0.05f, 0.012f, 0.012f, 0.008f, 6, 4) { glow(P.GLOW_GREEN, 30) }
                    }
                    Held.LANTERN_POLE -> {
                        b.box(0.06f, 0.84f, 0f, 0.06f, 0.008f, 0.008f, P.WOOD_DARK)
                        b.box(0.12f, 0.74f, 0f, 0.035f, 0.05f, 0.035f, P.argb(0x2E2A30))
                        b.ellipsoid(0.12f, 0.74f, 0f, 0.03f, 0.04f, 0.03f, 8, 6) { glow(P.GLOW, 30) }
                    }
                    else -> b.ellipsoid(0f, 0.86f, 0f, 0.035f, 0.03f, 0.035f, 8, 6) { P.WOOD_DARK }
                }
            }
            Held.DAGGERS -> hand {
                b.at(0f, 0f, 0f, rotX = 1.3f) {
                    b.lathe(listOf(Ring(-0.04f, 0.012f, 0.012f), Ring(0.04f, 0.012f, 0.012f)), 6) { P.WOOD_DARK }
                    b.box(0f, 0.045f, 0f, 0.035f, 0.008f, 0.012f, P.GOLD)
                    b.lathe(listOf(Ring(0.05f, 0.02f, 0.005f), Ring(0.24f, 0.002f, 0.002f)), 4) { P.STEEL }
                }
            }
            Held.HAMMER -> hand {
                b.lathe(listOf(Ring(-0.1f, 0.015f, 0.015f), Ring(0.35f, 0.015f, 0.015f)), 8) { P.WOOD }
                b.box(0f, 0.36f, 0.02f, 0.035f, 0.05f, 0.08f, P.STEEL_DARK)
            }
        }
        return b.build()
    }

    private fun shield(look: Look): MeshData {
        val b = ProcBuilder()
        b.at(-0.06f, -0.4f, 0.06f, rotZ = (PI / 2).toFloat()) {
            b.lathe(listOf(Ring(-0.015f, 0.17f, 0.2f), Ring(0.01f, 0.175f, 0.205f), Ring(0.03f, 0.16f, 0.19f)), 18) { P.shade(P.STEEL, 0.9) }
            b.lathe(listOf(Ring(0.025f, 0.15f, 0.18f), Ring(0.04f, 0.12f, 0.15f), Ring(0.045f, 0.001f, 0.001f)), 18) { s -> if (s.angle.toDouble() % (PI / 2) < PI / 4) look.cape ?: P.STEEL else P.argb(0xE8E0D0) }
            b.ellipsoid(0f, 0.045f, 0f, 0.035f, 0.025f, 0.035f, 10, 6, from = 0f) { P.GOLD }
        }
        return b.build()
    }
}
