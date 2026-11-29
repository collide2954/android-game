package emberwood.client

import emberwood.CharacterClass
import emberwood.ItemKind
import emberwood.ItemType
import emberwood.MonsterType
import emberwood.NpcType
import emberwood.SkillType
import emberwood.Tile
import emberwood.TileMap
import emberwood.Zone
import kotlin.math.abs
import kotlin.math.sqrt

class PixelCanvas(val width: Int, val height: Int, val pixels: IntArray = IntArray(width * height)) {
    operator fun get(x: Int, y: Int): Int = if (x in 0 until width && y in 0 until height) pixels[y * width + x] else 0

    operator fun set(x: Int, y: Int, c: Int) {
        if (x in 0 until width && y in 0 until height) pixels[y * width + x] = c
    }

    fun rect(x: Int, y: Int, w: Int, h: Int, c: Int) {
        for (yy in y until y + h) for (xx in x until x + w) this[xx, yy] = c
    }

    fun ellipse(cx: Double, cy: Double, rx: Double, ry: Double, c: Int) {
        for (y in (cy - ry).toInt() - 1..(cy + ry).toInt() + 1) for (x in (cx - rx).toInt() - 1..(cx + rx).toInt() + 1) {
            val dx = (x + 0.5 - cx) / rx
            val dy = (y + 0.5 - cy) / ry
            if (dx * dx + dy * dy <= 1.0) this[x, y] = c
        }
    }

    fun circle(cx: Double, cy: Double, r: Double, c: Int) = ellipse(cx, cy, r, r, c)

    fun line(x0: Int, y0: Int, x1: Int, y1: Int, c: Int) {
        val steps = maxOf(abs(x1 - x0), abs(y1 - y0)).coerceAtLeast(1)
        for (i in 0..steps) this[x0 + (x1 - x0) * i / steps, y0 + (y1 - y0) * i / steps] = c
    }

    fun blit(src: PixelCanvas, ox: Int, oy: Int) {
        for (y in 0 until src.height) for (x in 0 until src.width) {
            val c = src[x, y]
            if (c != 0) this[ox + x, oy + y] = c
        }
    }

    fun outline(c: Int): PixelCanvas {
        val copy = pixels.copyOf()
        for (y in 0 until height) for (x in 0 until width) {
            if (copy[y * width + x] != 0) continue
            val near = listOf(x - 1 to y, x + 1 to y, x to y - 1, x to y + 1).any { (nx, ny) ->
                nx in 0 until width && ny in 0 until height && copy[ny * width + nx] != 0
            }
            if (near) pixels[y * width + x] = c
        }
        return this
    }

    fun flipped(): PixelCanvas {
        val out = PixelCanvas(width, height)
        for (y in 0 until height) for (x in 0 until width) out[width - 1 - x, y] = this[x, y]
        return out
    }

    fun copy() = PixelCanvas(width, height, pixels.copyOf())
}

object Palette {
    val OUTLINE = argb(0x140C1C)
    val EYE = argb(0x1A1020)
    val SKIN = argb(0xF2C79B)
    val SKIN_PALE = argb(0xC9C2D6)
    val BONE = argb(0xE8E0C8)
    val STEEL = argb(0xB8C2D0)
    val STEEL_DARK = argb(0x7A8494)
    val GOLD = argb(0xFFD34E)
    val WOOD = argb(0x7A5232)
    val WOOD_DARK = argb(0x553621)
    val GLOW = argb(0xFFE28A)
    val GLOW_GREEN = argb(0x7CFF8A)
    val GLOW_CYAN = argb(0x6FF3FF)
    val EMBER = argb(0xFF8A3C)

    fun argb(rgb: Int, a: Int = 255): Int = (a shl 24) or (rgb and 0xFFFFFF)

    fun shade(c: Int, f: Double): Int {
        val r = (((c shr 16) and 255) * f).toInt().coerceIn(0, 255)
        val g = (((c shr 8) and 255) * f).toInt().coerceIn(0, 255)
        val b = ((c and 255) * f).toInt().coerceIn(0, 255)
        return (c and 0xFF000000.toInt()) or (r shl 16) or (g shl 8) or b
    }

    fun mix(a: Int, b: Int, t: Double): Int {
        fun ch(s: Int) = (((a shr s) and 255) * (1 - t) + ((b shr s) and 255) * t).toInt().coerceIn(0, 255)
        return (255 shl 24) or (ch(16) shl 16) or (ch(8) shl 8) or ch(0)
    }
}

enum class Headgear { NONE, HELM, HOOD, DEEP_HOOD, CIRCLET, MASK, BUN, CAP, BEARD, SKULL }
enum class Held { NONE, SWORD_SHIELD, BOW, LANTERN_STAFF, DAGGERS, BONE_STAFF, OLD_STAFF, LANTERN_POLE, HAMMER, RUSTY_SWORD }

data class Look(
    val skin: Int,
    val hair: Int,
    val tunic: Int,
    val pants: Int,
    val boots: Int,
    val accent: Int,
    val headgear: Headgear,
    val gearColor: Int,
    val held: Held,
    val robe: Boolean = false,
    val cape: Int? = null,
    val eyes: Int = Palette.EYE,
    val skeletal: Boolean = false,
)

object Art {
    const val TILE = 16
    private val P = Palette

    private fun hash(x: Int, y: Int, salt: Int = 0): Int {
        var h = x * 374761393 + y * 668265263 + salt * 1274126177
        h = (h xor (h ushr 13)) * 1103515245
        return (h xor (h ushr 16)) and 0x7FFFFFFF
    }

    private fun chance(x: Int, y: Int, salt: Int, p: Double) = (hash(x, y, salt) % 1000) < p * 1000

    fun look(cls: CharacterClass): Look = when (cls) {
        CharacterClass.WARDEN -> Look(P.SKIN, P.argb(0x6B4226), P.argb(0x2F5DA8), P.argb(0x3A3F4E), P.argb(0x3A2A20), P.GOLD, Headgear.HELM, P.STEEL, Held.SWORD_SHIELD, cape = P.argb(0x9E2B2B))
        CharacterClass.RANGER -> Look(P.SKIN, P.argb(0xB5651D), P.argb(0x4E7A3A), P.argb(0x5A4632), P.argb(0x3A2A20), P.argb(0x8B5A2B), Headgear.HOOD, P.argb(0x3E6B2E), Held.BOW)
        CharacterClass.MYSTIC -> Look(P.SKIN, P.argb(0xF4E2A1), P.argb(0xEDE6D6), P.argb(0xD8CFBC), P.argb(0x8C7A5A), P.GOLD, Headgear.CIRCLET, P.GOLD, Held.LANTERN_STAFF, robe = true)
        CharacterClass.ROGUE -> Look(P.SKIN, P.argb(0x2A2030), P.argb(0x3B2E4A), P.argb(0x2A2433), P.argb(0x1E1824), P.argb(0xA04A6A), Headgear.MASK, P.argb(0x4A3A5E), Held.DAGGERS, cape = P.argb(0x2A2036))
        CharacterClass.NECROMANCER -> Look(P.SKIN_PALE, P.argb(0x1E1A24), P.argb(0x2B1E3A), P.argb(0x22182E), P.argb(0x18121F), P.GLOW_GREEN, Headgear.DEEP_HOOD, P.argb(0x22182E), Held.BONE_STAFF, robe = true, eyes = P.GLOW_GREEN)
    }

    fun look(npc: NpcType): Look = when (npc) {
        NpcType.ELDER_MARA -> Look(P.SKIN, P.argb(0xC9C9D2), P.argb(0x7A2E3E), P.argb(0x5A2230), P.argb(0x3A2A20), P.GOLD, Headgear.BUN, P.argb(0xC9C9D2), Held.OLD_STAFF, robe = true)
        NpcType.WICK -> Look(P.SKIN, P.argb(0x8B4A22), P.argb(0x7A5A3A), P.argb(0x4A3A2A), P.argb(0x2A1E16), P.EMBER, Headgear.CAP, P.EMBER, Held.LANTERN_POLE)
        NpcType.BRAM -> Look(P.argb(0xD9A27A), P.argb(0x8A4A2A), P.argb(0x6A4E36), P.argb(0x3A3A40), P.argb(0x2A2020), P.argb(0x9A6A3A), Headgear.BEARD, P.argb(0xB0642E), Held.HAMMER)
    }

    private val skeletonLook = Look(P.BONE, P.BONE, P.BONE, P.BONE, P.argb(0xA89F88), P.argb(0x5E5646), Headgear.SKULL, P.BONE, Held.RUSTY_SWORD, eyes = P.argb(0xFF4A3A), skeletal = true)

    fun humanoid(look: Look, frame: Int): PixelCanvas {
        val c = PixelCanvas(16, 16)
        val tunicShade = P.shade(look.tunic, 0.72)
        look.cape?.let {
            c.rect(4, 8, 6, 6, it)
            c.rect(4, 13, 5, 1, P.shade(it, 0.75))
        }
        if (look.held == Held.SWORD_SHIELD) {
            c.rect(2, 8, 4, 5, P.argb(0x6E4A2E))
            c.rect(3, 9, 2, 3, look.cape ?: P.STEEL)
            c[3, 10] = P.GOLD
        }
        if (look.held == Held.BOW) c.rect(3, 7, 2, 4, P.WOOD_DARK)
        if (look.robe) {
            c.rect(5, 11, 6, 3, look.tunic)
            c.rect(4, 13, 8, 2, look.tunic)
            c.rect(10, 11, 1, 4, tunicShade)
            if (frame == 0) {
                c.rect(5, 15, 2, 1, look.boots)
                c.rect(9, 15, 2, 1, look.boots)
            } else {
                c.rect(6, 15, 4, 1, look.boots)
            }
        } else {
            val legs = if (frame == 0) listOf(5, 9) else listOf(6, 8)
            for ((i, lx) in legs.withIndex()) {
                val top = if (frame == 1 && i == 1) 12 else 12
                val lift = if (frame == 1 && i == 0) 1 else 0
                c.rect(lx, top, 2, 3 - lift, if (look.skeletal) P.shade(look.pants, 0.9) else look.pants)
                c.rect(lx, 15 - lift, 2, 1, look.boots)
            }
        }
        c.rect(5, 8, 6, 4, look.tunic)
        c.rect(10, 8, 1, 4, tunicShade)
        c.rect(5, 11, 6, 1, look.accent)
        if (look.skeletal) {
            for (x in 6..9 step 2) c.rect(x, 9, 1, 2, P.argb(0x5E5646))
            c.rect(6, 8, 4, 1, P.shade(look.tunic, 0.85))
        }
        val armSwing = if (frame == 1) 1 else 0
        c.rect(4, 8, 1, 3, tunicShade)
        c.rect(11, 8 + armSwing, 1, 3, look.tunic)
        c[4, 11] = look.skin
        c[11, 11 + armSwing] = look.skin
        c.rect(5, 2, 6, 6, look.skin)
        c.rect(5, 2, 6, 2, look.hair)
        c.rect(5, 4, 1, 3, look.hair)
        c[6, 4] = look.hair
        c[8, 5] = look.eyes
        c[10, 5] = look.eyes
        if (!look.skeletal) c[10, 6] = P.shade(look.skin, 0.88)
        headgear(c, look)
        held(c, look, frame)
        return c.outline(P.OUTLINE)
    }

    private fun headgear(c: PixelCanvas, look: Look) {
        val g = look.gearColor
        when (look.headgear) {
            Headgear.NONE -> Unit
            Headgear.HELM -> {
                c.rect(5, 1, 6, 3, g)
                c.rect(5, 4, 2, 3, g)
                c.rect(5, 1, 6, 1, P.shade(g, 1.15))
                c.rect(7, 0, 2, 1, look.cape ?: P.GOLD)
                c[10, 4] = P.shade(g, 0.7)
            }
            Headgear.HOOD -> {
                c.rect(4, 1, 7, 3, g)
                c.rect(4, 4, 2, 4, g)
                c[5, 0] = g
                c.rect(4, 7, 3, 1, P.shade(g, 0.8))
            }
            Headgear.DEEP_HOOD -> {
                c.rect(4, 1, 8, 3, g)
                c.rect(4, 4, 3, 5, g)
                c.rect(11, 3, 1, 4, g)
                c.rect(7, 4, 4, 3, P.shade(look.skin, 0.55))
                c[8, 5] = look.eyes
                c[10, 5] = look.eyes
                c[6, 0] = g
            }
            Headgear.CIRCLET -> {
                c.rect(5, 3, 6, 1, g)
                c[9, 3] = P.argb(0x6FC8FF)
                c.rect(4, 3, 2, 5, look.hair)
            }
            Headgear.MASK -> {
                c.rect(4, 1, 7, 3, g)
                c.rect(4, 4, 2, 4, g)
                c.rect(7, 6, 4, 2, P.shade(g, 0.8))
                c[11, 2] = look.accent
            }
            Headgear.BUN -> {
                c.rect(3, 1, 3, 3, look.hair)
                c.rect(5, 2, 6, 1, look.hair)
            }
            Headgear.CAP -> {
                c.rect(5, 1, 6, 2, g)
                c.rect(9, 3, 3, 1, P.shade(g, 0.8))
            }
            Headgear.BEARD -> {
                c.rect(5, 2, 6, 2, look.skin)
                c[6, 2] = P.shade(look.skin, 1.1)
                c.rect(7, 6, 4, 2, look.hair)
                c[6, 6] = look.hair
            }
            Headgear.SKULL -> {
                c.rect(5, 2, 6, 2, look.skin)
                c.rect(8, 4, 1, 2, P.argb(0x2A2420))
                c.rect(10, 4, 1, 2, P.argb(0x2A2420))
                c[8, 5] = look.eyes
                c[10, 5] = look.eyes
                c.rect(7, 7, 4, 1, P.argb(0x6E6656))
            }
        }
    }

    private fun held(c: PixelCanvas, look: Look, frame: Int) {
        val dy = if (frame == 1) 1 else 0
        when (look.held) {
            Held.NONE -> Unit
            Held.SWORD_SHIELD -> {
                c.rect(12, 3 + dy, 1, 7, P.STEEL)
                c[13, 3 + dy] = P.shade(P.STEEL, 1.1)
                c.rect(11, 10 + dy, 3, 1, P.GOLD)
                c[12, 11 + dy] = P.WOOD_DARK
            }
            Held.RUSTY_SWORD -> {
                c.rect(12, 4 + dy, 1, 6, P.argb(0x9A8A7A))
                c.rect(11, 10 + dy, 3, 1, P.argb(0x5E4A3A))
            }
            Held.BOW -> {
                c.rect(13, 5, 1, 7, P.WOOD)
                c[12, 4] = P.WOOD
                c[12, 12] = P.WOOD
                c.rect(12, 5, 1, 7, P.argb(0xE8E0C8))
            }
            Held.LANTERN_STAFF -> {
                c.rect(12, 4, 1, 11, P.WOOD)
                c.rect(11, 1, 3, 3, P.GLOW)
                c[12, 2] = P.argb(0xFFFFFF)
            }
            Held.DAGGERS -> {
                c.rect(12, 8 + dy, 1, 3, P.STEEL)
                c[12, 11 + dy] = P.WOOD_DARK
                c.rect(3, 9, 1, 3, P.STEEL)
            }
            Held.BONE_STAFF -> {
                c.rect(12, 4, 1, 11, P.argb(0x3A2E2A))
                c.rect(11, 1, 3, 3, P.BONE)
                c[11, 2] = P.GLOW_GREEN
                c[13, 2] = P.GLOW_GREEN
            }
            Held.OLD_STAFF -> {
                c.rect(12, 4, 1, 11, P.WOOD)
                c.rect(11, 3, 2, 2, P.WOOD_DARK)
            }
            Held.LANTERN_POLE -> {
                c.rect(12, 2, 1, 13, P.WOOD_DARK)
                c.rect(13, 3, 2, 1, P.WOOD_DARK)
                c.rect(13, 4, 2, 3, P.GLOW)
            }
            Held.HAMMER -> {
                c.rect(12, 7 + dy, 1, 5, P.WOOD)
                c.rect(11, 5 + dy, 3, 2, P.STEEL_DARK)
            }
        }
    }

    fun hero(cls: CharacterClass): List<PixelCanvas> = listOf(humanoid(look(cls), 0), humanoid(look(cls), 1))

    fun npc(type: NpcType): List<PixelCanvas> = listOf(humanoid(look(type), 0), humanoid(look(type), 1))

    fun monster(type: MonsterType): List<PixelCanvas> = when (type) {
        MonsterType.SLIME -> listOf(slime(0), slime(1))
        MonsterType.WOLF -> listOf(wolf(0), wolf(1))
        MonsterType.SKELETON -> listOf(humanoid(skeletonLook, 0), humanoid(skeletonLook, 1))
        MonsterType.SKELETON_ARCHER -> skeletonLook.copy(held = Held.BOW, headgear = Headgear.SKULL).let { listOf(humanoid(it, 0), humanoid(it, 1)) }
        MonsterType.HOLLOW_WRAITH -> listOf(wraith(0), wraith(1))
    }

    private fun slime(frame: Int): PixelCanvas {
        val c = PixelCanvas(16, 16)
        val body = P.argb(0x5FB04A)
        val (rx, ry, cy) = if (frame == 0) Triple(6.5, 4.0, 11.5) else Triple(5.5, 5.0, 10.5)
        c.ellipse(8.0, cy, rx, ry, P.shade(body, 0.75))
        c.ellipse(8.0, cy - 0.6, rx - 0.8, ry - 0.9, body)
        c.ellipse(6.5, cy - ry * 0.45, 1.5, 1.0, P.argb(0xA6E68A))
        c[5, (cy - ry * 0.5).toInt()] = P.argb(0xFFFFFF)
        val ey = cy.toInt()
        c[9, ey] = P.EYE
        c[11, ey] = P.EYE
        val top = (cy - ry).toInt()
        c.rect(7, top - 1, 1, 2, P.argb(0xF2E6C8))
        c.rect(6, top - 2, 3, 1, P.EMBER)
        return c.outline(P.OUTLINE)
    }

    private fun wolf(frame: Int): PixelCanvas {
        val c = PixelCanvas(16, 16)
        val fur = P.argb(0x4A5468)
        val light = P.argb(0x76829A)
        val legs = if (frame == 0) listOf(4, 6, 9, 11) else listOf(3, 7, 8, 12)
        for (x in legs) c.rect(x, 11, 1, 4, P.shade(fur, 0.8))
        c.ellipse(7.5, 9.5, 5.5, 2.8, fur)
        c.rect(4, 11, 7, 1, light)
        c.rect(11, 6, 3, 4, fur)
        c.rect(14, 7, 2, 2, light)
        c[15, 7] = P.EYE
        c[11, 5] = fur
        c[12, 4] = fur
        c[12, 5] = light
        c[13, 7] = P.argb(0xFFE14A)
        c[2, 8] = fur
        c[1, 7 - frame] = fur
        c[2, 7] = light
        return c.outline(P.OUTLINE)
    }

    private fun wraith(frame: Int): PixelCanvas {
        val c = PixelCanvas(32, 32)
        val robe = P.argb(0x3A2450)
        val robeLight = P.argb(0x5A3A78)
        for (y in 14..27) {
            val half = 5 + (y - 14) / 2
            c.rect(16 - half, y, half * 2, 1, if (y % 5 == 0) robeLight else robe)
        }
        for (x in 6..26) {
            val len = 1 + hash(x, frame, 7) % 4
            if ((x + frame) % 2 == 0) c.rect(x, 28, 1, len, robe)
        }
        c.circle(16.0, 9.0, 7.0, robe)
        c.circle(15.0, 7.5, 5.0, robeLight)
        c.ellipse(17.0, 10.5, 4.0, 4.0, P.argb(0x0A0610))
        c.rect(15, 9, 1, 2, P.GLOW_CYAN)
        c.rect(19, 9, 1, 2, P.GLOW_CYAN)
        val ay = 15 - frame
        c.rect(22, ay, 5, 2, robe)
        c.rect(27, ay - 1, 1, 1, P.BONE)
        c.rect(28, ay, 1, 2, P.BONE)
        c.rect(27, ay + 2, 1, 1, P.BONE)
        c.rect(5, ay + 1, 5, 2, robe)
        c.rect(4, ay + 3, 1, 1, P.BONE)
        for (i in 0 until 5) c[12 + hash(i, 1) % 9, 17 + hash(i, 2) % 9] = P.GLOW_CYAN
        return c.outline(P.OUTLINE)
    }

    fun coin(): PixelCanvas {
        val c = PixelCanvas(12, 12)
        c.circle(6.0, 6.0, 4.5, P.shade(P.GOLD, 0.75))
        c.circle(5.6, 5.6, 3.6, P.GOLD)
        c.rect(6, 4, 1, 4, P.shade(P.GOLD, 0.7))
        c[4, 3] = P.argb(0xFFFFFF)
        return c.outline(P.OUTLINE)
    }

    private fun tierColor(tier: Int) = when (tier) {
        1 -> P.argb(0xA0A0A8)
        2 -> P.argb(0x8FB8E8)
        3 -> P.argb(0xB8E8A0)
        else -> P.argb(0xB89CFF)
    }

    fun item(type: ItemType): PixelCanvas {
        val c = PixelCanvas(12, 12)
        when {
            type == ItemType.HEALTH_POTION -> {
                c.rect(5, 1, 2, 1, P.WOOD)
                c.rect(5, 2, 2, 2, P.argb(0xC8E8F0))
                c.circle(6.0, 7.5, 4.0, P.argb(0xE8502A))
                c.circle(6.0, 8.5, 2.5, P.EMBER)
                c[4, 6] = P.argb(0xFFFFFF)
            }
            type == ItemType.GLOWCAP -> {
                c.rect(5, 7, 2, 4, P.argb(0xF2E6C8))
                c.ellipse(6.0, 6.0, 4.5, 2.5, P.EMBER)
                c[4, 5] = P.GLOW
                c[7, 5] = P.GLOW
            }
            type == ItemType.BONE_DUST -> {
                c.ellipse(6.0, 8.0, 4.5, 3.0, P.BONE)
                c[4, 7] = P.argb(0xA89F88)
                c[7, 9] = P.argb(0xA89F88)
                c.rect(5, 3, 2, 3, P.BONE)
            }
            type.kind == ItemKind.WEAPON -> {
                val blade = tierColor(type.tier)
                c.line(3, 8, 9, 2, blade)
                c.line(4, 8, 10, 2, P.shade(blade, 0.8))
                c.line(2, 7, 5, 10, P.GOLD)
                c.line(1, 10, 2, 9, P.WOOD_DARK)
            }
            else -> {
                val col = tierColor(type.tier)
                c.rect(3, 3, 6, 7, col)
                c.rect(1, 3, 2, 3, P.shade(col, 0.8))
                c.rect(9, 3, 2, 3, P.shade(col, 0.8))
                c.rect(5, 3, 2, 2, P.shade(col, 0.6))
                c.rect(3, 8, 6, 1, P.shade(col, 0.75))
            }
        }
        return c.outline(P.OUTLINE)
    }

    fun skillIcon(skill: SkillType): PixelCanvas {
        val c = PixelCanvas(16, 16)
        when (skill) {
            SkillType.SHIELD_BASH -> {
                c.rect(4, 3, 8, 8, P.argb(0x2F5DA8))
                c.ellipse(8.0, 11.0, 4.0, 3.0, P.argb(0x2F5DA8))
                c.rect(7, 5, 2, 6, P.GOLD)
                c.line(12, 2, 14, 0, P.GLOW)
            }
            SkillType.BULWARK -> {
                c.circle(8.0, 8.0, 7.0, P.argb(0x6FA8FF, 160))
                c.rect(5, 4, 6, 7, P.STEEL)
                c.rect(7, 6, 2, 3, P.GOLD)
            }
            SkillType.VOLLEY -> for (i in 0..2) {
                c.line(2, 4 + i * 4, 12, 2 + i * 4, P.WOOD)
                c.rect(12, 1 + i * 4, 2, 2, P.STEEL)
            }
            SkillType.ROLL -> {
                c.circle(8.0, 8.0, 6.0, P.argb(0x4E7A3A))
                c.circle(8.0, 8.0, 4.0, 0)
                c.rect(11, 2, 4, 3, P.GLOW)
            }
            SkillType.MEND -> {
                c.rect(6, 2, 4, 12, P.argb(0x7CFF8A))
                c.rect(2, 6, 12, 4, P.argb(0x7CFF8A))
                c.rect(7, 3, 2, 10, P.argb(0xE8FFE8))
            }
            SkillType.SMITE -> {
                c.circle(8.0, 8.0, 4.0, P.GLOW)
                for (i in 0 until 8) {
                    val dx = listOf(0, 1, 1, 1, 0, -1, -1, -1)[i]
                    val dy = listOf(-1, -1, 0, 1, 1, 1, 0, -1)[i]
                    c.line(8 + dx * 5, 8 + dy * 5, 8 + dx * 7, 8 + dy * 7, P.GOLD)
                }
            }
            SkillType.SHADOWSTEP -> {
                c.ellipse(5.0, 10.0, 2.5, 3.5, P.argb(0x8A5AC8))
                c.ellipse(11.0, 5.0, 2.5, 3.5, P.argb(0xB48AFF))
            }
            SkillType.POISON_BLADE -> {
                c.line(3, 12, 11, 4, P.STEEL)
                c.circle(11.0, 11.0, 2.5, P.argb(0x7CDF4A))
                c[11, 7] = P.argb(0x7CDF4A)
            }
            SkillType.SOUL_DRAIN -> {
                c.circle(8.0, 7.0, 5.0, P.BONE)
                c.rect(5, 6, 2, 2, P.GLOW_GREEN)
                c.rect(9, 6, 2, 2, P.GLOW_GREEN)
                c.rect(6, 11, 4, 3, P.BONE)
            }
            SkillType.WITHER -> {
                c.circle(8.0, 8.0, 7.0, P.argb(0x3A2450))
                c.circle(8.0, 8.0, 4.5, P.argb(0x7CFF8A, 200))
                c.circle(8.0, 8.0, 2.0, P.argb(0x1A1020))
            }
        }
        return c.outline(P.OUTLINE)
    }

    fun sword(): PixelCanvas {
        val c = PixelCanvas(16, 16)
        c.line(3, 12, 12, 3, P.STEEL)
        c.line(4, 12, 13, 3, P.shade(P.STEEL, 0.8))
        c.line(2, 10, 6, 14, P.GOLD)
        c.line(1, 14, 2, 13, P.WOOD_DARK)
        return c.outline(P.OUTLINE)
    }

    fun light(size: Int): PixelCanvas {
        val c = PixelCanvas(size, size)
        val r = size / 2.0
        for (y in 0 until size) for (x in 0 until size) {
            val d = sqrt((x + 0.5 - r) * (x + 0.5 - r) + (y + 0.5 - r) * (y + 0.5 - r)) / r
            if (d < 1) {
                val a = ((1 - d) * (1 - d) * 255).toInt().coerceIn(0, 255)
                c[x, y] = (a shl 24) or 0xFFFFFF
            }
        }
        val center = size / 2
        c[center, center] = (255 shl 24) or 0xFFFFFF
        return c
    }

    fun vignette(size: Int): PixelCanvas {
        val c = PixelCanvas(size, size)
        val r = size / 2.0
        for (y in 0 until size) for (x in 0 until size) {
            val d = sqrt((x + 0.5 - r) * (x + 0.5 - r) + (y + 0.5 - r) * (y + 0.5 - r)) / r
            val t = ((d - 0.18) / 0.82).coerceIn(0.0, 1.0)
            val a = (t * t * (3 - 2 * t) * 255).toInt()
            c[x, y] = (a shl 24) or 0x060410
        }
        return c
    }

    fun groundFor(t: Tile, zone: Zone): Tile = when (t) {
        Tile.TREE, Tile.ROCK, Tile.LANTERN -> if (zone == Zone.HOLLOW) Tile.DARK_GRASS else Tile.GRASS
        Tile.GRAVE, Tile.FENCE -> Tile.DIRT
        Tile.DEAD_TREE -> if (zone == Zone.GRAVEYARD) Tile.DIRT else Tile.DARK_GRASS
        else -> t
    }

    fun ground(t: Tile, x: Int, y: Int): PixelCanvas {
        val c = PixelCanvas(TILE, TILE)
        fun noise(base: Int, dark: Int, light: Int, salt: Int, pd: Double, pl: Double) {
            for (py in 0 until TILE) for (px in 0 until TILE) {
                val h = hash(x * TILE + px, y * TILE + py, salt) % 1000
                c[px, py] = when {
                    h < pd * 1000 -> dark
                    h < (pd + pl) * 1000 -> light
                    else -> base
                }
            }
        }
        when (t) {
            Tile.GRASS, Tile.FLOWERS, Tile.MUSHROOMS -> {
                noise(P.argb(0x4C7A3D), P.argb(0x3F6634), P.argb(0x5A8C46), 1, 0.12, 0.08)
                for (i in 0 until 3) {
                    val bx = hash(x, y, 20 + i) % 15
                    val by = 2 + hash(x, y, 30 + i) % 12
                    c[bx, by] = P.argb(0x6FA455)
                    c[bx, by + 1] = P.argb(0x5A8C46)
                }
                if (t == Tile.FLOWERS) {
                    val colors = listOf(P.argb(0xF08CB4), P.argb(0xFFE14A), P.argb(0x8CC8FF), P.argb(0xFFFFFF))
                    for (i in 0 until 4) {
                        val fx = 1 + hash(x, y, 40 + i) % 13
                        val fy = 1 + hash(x, y, 50 + i) % 13
                        val col = colors[hash(x, y, 60 + i) % colors.size]
                        c[fx, fy] = col
                        c[fx + 1, fy] = P.shade(col, 0.8)
                        c[fx, fy + 1] = P.argb(0x3F6634)
                    }
                }
                if (t == Tile.MUSHROOMS) {
                    for (i in 0 until 2) {
                        val mx = 2 + hash(x, y, 70 + i) % 10
                        val my = 4 + hash(x, y, 80 + i) % 8
                        val cap = if (i == 0) P.argb(0x6FE8D0) else P.EMBER
                        c.rect(mx + 1, my + 2, 1, 2, P.argb(0xF2E6C8))
                        c.rect(mx, my + 1, 3, 1, cap)
                        c[mx + 1, my] = P.shade(cap, 1.2)
                    }
                }
            }
            Tile.DARK_GRASS -> noise(P.argb(0x34503A), P.argb(0x2A4230), P.argb(0x3E5E44), 2, 0.14, 0.08)
            Tile.PATH -> {
                noise(P.argb(0x8B6B4A), P.argb(0x6E5238), P.argb(0x9E8060), 3, 0.1, 0.1)
                for (i in 0 until 2) c.rect(hash(x, y, 90 + i) % 14, hash(x, y, 95 + i) % 14, 2, 1, P.argb(0xA89A88))
            }
            Tile.COBBLE -> {
                c.rect(0, 0, TILE, TILE, P.argb(0x4E4E58))
                for (row in 0 until 4) {
                    val off = if ((row + y) % 2 == 0) 0 else 2
                    for (col in -1 until 4) {
                        val sx = col * 4 + off
                        val shade = 0.9 + (hash(x * 4 + col, y * 4 + row, 5) % 20) / 100.0
                        c.rect(sx, row * 4, 3, 3, P.shade(P.argb(0x7E7C88), shade))
                        c[sx, row * 4] = P.argb(0x9A98A6)
                    }
                }
            }
            Tile.DIRT -> noise(P.argb(0x4E3B34), P.argb(0x3E2E28), P.argb(0x5E4A40), 4, 0.12, 0.1)
            Tile.WATER -> {
                c.rect(0, 0, TILE, TILE, P.argb(0x2F5C8F))
                for (i in 0 until 3) {
                    val wy = hash(x, y, 100 + i) % 15
                    val wx = hash(x, y, 110 + i) % 10
                    c.rect(wx, wy, 4, 1, P.argb(0x4A7DB0))
                }
                if (chance(x, y, 120, 0.3)) c[hash(x, y, 121) % 16, hash(x, y, 122) % 16] = P.argb(0xCFE8FF)
            }
            Tile.WALL -> {
                c.rect(0, 0, TILE, TILE, P.argb(0x6B4A32))
                for (px in 0 until TILE step 4) c.rect(px, 0, 1, TILE, P.argb(0x553A26))
                c.rect(0, 15, TILE, 1, P.argb(0x3A281A))
            }
            Tile.ROOF -> {
                c.rect(0, 0, TILE, TILE, P.argb(0x8A3B32))
                for (row in 0 until TILE step 4) {
                    c.rect(0, row + 3, TILE, 1, P.argb(0x6A2A24))
                    val off = if ((row / 4) % 2 == 0) 0 else 3
                    for (px in off until TILE step 6) c.rect(px, row, 1, 3, P.argb(0x6A2A24))
                    c.rect(0, row, TILE, 1, P.argb(0xA04A3E))
                }
            }
            else -> c.rect(0, 0, TILE, TILE, P.argb(0x4C7A3D))
        }
        return c
    }

    private fun tree(x: Int, y: Int): PixelCanvas {
        val c = PixelCanvas(TILE, TILE + 8)
        val hueShift = (hash(x, y, 200) % 30) / 100.0
        val dark = P.shade(P.argb(0x2D5A2E), 0.85 + hueShift)
        val mid = P.shade(P.argb(0x3C7340), 0.85 + hueShift)
        val light = P.shade(P.argb(0x529150), 0.85 + hueShift)
        c.rect(7, 16, 2, 8, P.argb(0x5A3A24))
        c[6, 23] = P.argb(0x5A3A24)
        c[9, 23] = P.argb(0x5A3A24)
        c.circle(8.0, 10.0, 7.2, dark)
        c.circle(6.5, 8.5, 5.0, mid)
        c.circle(10.0, 7.0, 3.5, mid)
        c.circle(6.0, 6.5, 2.5, light)
        c[5, 5] = P.shade(light, 1.15)
        return c.outline(P.OUTLINE)
    }

    private fun deadTree(x: Int, y: Int): PixelCanvas {
        val c = PixelCanvas(TILE, TILE + 8)
        val bark = P.argb(0x5B4E5E)
        c.rect(7, 6, 2, 18, bark)
        c.line(7, 12, 3, 7, bark)
        c.line(8, 10, 13, 5, bark)
        c.line(4, 8, 3, 4, bark)
        c.line(12, 6, 13, 2, bark)
        if (hash(x, y, 210) % 2 == 0) c.line(8, 16, 12, 13, bark)
        c[8, 8] = P.shade(bark, 1.3)
        return c.outline(P.OUTLINE)
    }

    private fun overlay(t: Tile, map: TileMap?, x: Int, y: Int): PixelCanvas? {
        val c = PixelCanvas(TILE, TILE)
        when (t) {
            Tile.ROCK -> {
                c.ellipse(8.0, 10.5, 5.5, 4.5, P.argb(0x6C6C78))
                c.ellipse(7.0, 9.0, 4.0, 3.0, P.argb(0x8A8A96))
                c[5, 7] = P.argb(0xB0B0BC)
                c.rect(9, 13, 3, 1, P.argb(0x4E7A3D))
            }
            Tile.LANTERN -> {
                c.rect(7, 7, 2, 9, P.argb(0x2E2A30))
                c.rect(5, 14, 6, 2, P.argb(0x2E2A30))
                c.rect(5, 1, 6, 6, P.argb(0x2E2A30))
                c.rect(6, 2, 4, 4, P.GLOW)
                c[7, 3] = P.argb(0xFFFFFF)
                c.rect(4, 0, 8, 1, P.argb(0x2E2A30))
            }
            Tile.GRAVE -> {
                c.rect(4, 5, 8, 9, P.argb(0x7E7E8A))
                c.ellipse(8.0, 5.5, 4.0, 3.0, P.argb(0x7E7E8A))
                c.rect(7, 5, 2, 6, P.argb(0x5A5A66))
                c.rect(6, 7, 4, 1, P.argb(0x5A5A66))
                c.rect(4, 5, 1, 9, P.argb(0x9A9AA6))
                c.rect(3, 13, 10, 3, P.argb(0x3E2E28))
            }
            Tile.FENCE -> {
                val iron = P.argb(0x3A3A44)
                for (px in listOf(1, 7, 13)) {
                    c.rect(px, 2, 2, 13, iron)
                    c[px, 1] = iron
                }
                c.rect(0, 5, TILE, 1, iron)
                c.rect(0, 11, TILE, 1, iron)
            }
            Tile.WALL -> {
                if (map == null) return null
                val door = map[x - 1, y] == Tile.WALL && map[x + 1, y] == Tile.WALL && map[x - 2, y] == Tile.WALL &&
                    map[x + 2, y] == Tile.WALL && map[x, y + 1] != Tile.WALL
                if (door) {
                    c.rect(5, 4, 6, 12, P.argb(0x3A2416))
                    c.rect(6, 5, 4, 11, P.argb(0x5A3A22))
                    c[9, 10] = P.GOLD
                } else if (hash(x, y, 300) % 2 == 0) {
                    c.rect(4, 4, 8, 7, P.argb(0x2A1C12))
                    c.rect(5, 5, 6, 5, P.GLOW)
                    c.rect(7, 5, 1, 5, P.argb(0x2A1C12))
                    c.rect(5, 7, 6, 1, P.argb(0x2A1C12))
                } else return null
            }
            else -> return null
        }
        return if (t == Tile.WALL) c else c.outline(P.OUTLINE)
    }

    fun cliff(variant: Int, stone: Boolean): PixelCanvas {
        val c = PixelCanvas(TILE, TILE)
        val base = if (stone) P.argb(0x6A6670) else P.argb(0x5E4636)
        for (py in 0 until TILE) for (px in 0 until TILE) {
            val band = (py + hash(px / 4, variant, 77) % 3) / 4
            val n = hash(px, py, 400 + variant) % 100
            var col = P.shade(base, 0.85 + (band % 2) * 0.12)
            if (n < 10) col = P.shade(col, 0.75)
            if (n > 94) col = P.shade(col, 1.2)
            c[px, py] = col
        }
        if (!stone) for (px in 0 until TILE) {
            c[px, 0] = P.argb(0x4C7A3D)
            if (hash(px, variant, 9) % 3 == 0) c[px, 1] = P.argb(0x3F6634)
        }
        return c
    }

    fun steps(variant: Int): PixelCanvas {
        val c = ground(Tile.PATH, variant, 3)
        for (row in 0 until TILE step 4) {
            c.rect(0, row, TILE, 1, P.argb(0x5E4632))
            c.rect(0, row + 1, TILE, 1, P.argb(0xA88A66))
        }
        return c
    }

    fun wallFace(kind: Int): PixelCanvas {
        val c = PixelCanvas(TILE, TILE)
        c.rect(0, 0, TILE, TILE, P.argb(0x6B4A32))
        for (px in 0 until TILE step 4) c.rect(px, 0, 1, TILE, P.argb(0x553A26))
        c.rect(0, 0, TILE, 1, P.argb(0x3A281A))
        c.rect(0, 15, TILE, 1, P.argb(0x3A281A))
        when (kind) {
            1 -> {
                c.rect(4, 4, 8, 7, P.argb(0x2A1C12))
                c.rect(5, 5, 6, 5, P.argb(0xFFD27A, 140))
                c.rect(7, 5, 1, 5, P.argb(0x2A1C12))
                c.rect(5, 7, 6, 1, P.argb(0x2A1C12))
            }
            2 -> {
                c.rect(4, 3, 8, 13, P.argb(0x3A2416))
                c.rect(5, 4, 6, 12, P.argb(0x5A3A22))
                c[9, 10] = P.GOLD
            }
        }
        return c
    }

    fun tile(t: Tile, x: Int, y: Int, zone: Zone = Zone.FOREST): PixelCanvas {
        val c = ground(groundFor(t, zone), x, y)
        overlay(t, null, x, y)?.let { c.blit(it, 0, 0) }
        return c
    }

    fun isWindow(map: TileMap, x: Int, y: Int): Boolean {
        if (map[x, y] != Tile.WALL) return false
        val door = map[x - 1, y] == Tile.WALL && map[x + 1, y] == Tile.WALL && map[x - 2, y] == Tile.WALL &&
            map[x + 2, y] == Tile.WALL && map[x, y + 1] != Tile.WALL
        return !door && hash(x, y, 300) % 2 == 0
    }

    fun renderMap(map: TileMap): PixelCanvas {
        val canvas = PixelCanvas(map.width * TILE, map.height * TILE)
        for (y in 0 until map.height) for (x in 0 until map.width) {
            canvas.blit(ground(groundFor(map[x, y], map.zoneAt(x, y)), x, y), x * TILE, y * TILE)
        }
        for (y in 0 until map.height) for (x in 0 until map.width) {
            if (map[x, y] != Tile.WATER) continue
            if (map[x, y - 1] != Tile.WATER) canvas.rect(x * TILE, y * TILE, TILE, 2, P.argb(0x9CC8E8))
            if (map[x, y + 1] != Tile.WATER) canvas.rect(x * TILE, y * TILE + TILE - 2, TILE, 2, P.argb(0x23466E))
            if (map[x - 1, y] != Tile.WATER) canvas.rect(x * TILE, y * TILE, 1, TILE, P.argb(0x7CA8D0))
            if (map[x + 1, y] != Tile.WATER) canvas.rect(x * TILE + TILE - 1, y * TILE, 1, TILE, P.argb(0x7CA8D0))
        }
        for (y in 0 until map.height) for (x in 0 until map.width) {
            when (val t = map[x, y]) {
                Tile.TREE -> canvas.blit(tree(x, y), x * TILE, y * TILE - 8)
                Tile.DEAD_TREE -> canvas.blit(deadTree(x, y), x * TILE, y * TILE - 8)
                else -> overlay(t, map, x, y)?.let { canvas.blit(it, x * TILE, y * TILE) }
            }
        }
        return canvas
    }
}
