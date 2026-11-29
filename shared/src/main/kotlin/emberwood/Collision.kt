package emberwood

import kotlin.math.ceil
import kotlin.math.floor

object Collision {
    private const val STEP = 0.2

    fun spanAt(map: TileMap, p: Vec2): IntRange = map.span(floor(p.x).toInt(), floor(p.y).toInt())

    fun blocked(map: TileMap, p: Vec2, radius: Double, reference: IntRange? = null): Boolean {
        val cx0 = floor(p.x).toInt()
        val cy0 = floor(p.y).toInt()
        if (!map.isWalkable(cx0, cy0)) return true
        val ref = reference ?: map.span(cx0, cy0)
        if (!map.connects(ref, map.span(cx0, cy0))) return true
        val minX = floor(p.x - radius).toInt()
        val maxX = floor(p.x + radius).toInt()
        val minY = floor(p.y - radius).toInt()
        val maxY = floor(p.y + radius).toInt()
        for (ty in minY..maxY) for (tx in minX..maxX) {
            if (map.isWalkable(tx, ty) && map.connects(ref, map.span(tx, ty))) continue
            val cx = p.x.coerceIn(tx.toDouble(), tx + 1.0)
            val cy = p.y.coerceIn(ty.toDouble(), ty + 1.0)
            val dx = p.x - cx
            val dy = p.y - cy
            if (dx * dx + dy * dy < radius * radius) return true
        }
        return false
    }

    fun move(map: TileMap, from: Vec2, delta: Vec2, radius: Double): Vec2 {
        val afterX = moveAxis(map, from, delta.x, radius, horizontal = true)
        return moveAxis(map, afterX, delta.y, radius, horizontal = false)
    }

    private fun moveAxis(map: TileMap, from: Vec2, amount: Double, radius: Double, horizontal: Boolean): Vec2 {
        if (amount == 0.0) return from
        fun at(t: Double) = if (horizontal) Vec2(from.x + amount * t, from.y) else Vec2(from.x, from.y + amount * t)
        val steps = ceil(kotlin.math.abs(amount) / STEP).toInt().coerceAtLeast(1)
        var safe = 0.0
        for (i in 1..steps) {
            val t = i.toDouble() / steps
            val ref = spanAt(map, at(safe))
            if (blocked(map, at(t), radius, ref)) {
                var lo = safe
                var hi = t
                repeat(10) {
                    val mid = (lo + hi) / 2
                    if (blocked(map, at(mid), radius, ref)) hi = mid else lo = mid
                }
                return at(lo)
            }
            safe = t
        }
        return at(1.0)
    }
}
