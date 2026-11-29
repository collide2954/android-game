package emberwood

import kotlinx.serialization.Serializable
import kotlin.math.acos
import kotlin.math.sqrt

@Serializable
data class Vec2(val x: Double, val y: Double) {
    operator fun plus(o: Vec2) = Vec2(x + o.x, y + o.y)
    operator fun minus(o: Vec2) = Vec2(x - o.x, y - o.y)
    operator fun times(s: Double) = Vec2(x * s, y * s)

    val length: Double get() = sqrt(x * x + y * y)

    fun distanceTo(o: Vec2): Double = (this - o).length

    fun dot(o: Vec2): Double = x * o.x + y * o.y

    fun normalized(): Vec2 {
        val l = length
        return if (l < 1e-9) ZERO else Vec2(x / l, y / l)
    }

    fun clampLength(max: Double): Vec2 = if (length > max) normalized() * max else this

    fun angleTo(o: Vec2): Double {
        val a = normalized()
        val b = o.normalized()
        if (a == ZERO || b == ZERO) return 0.0
        return acos(a.dot(b).coerceIn(-1.0, 1.0))
    }

    fun lerp(o: Vec2, t: Double) = Vec2(x + (o.x - x) * t, y + (o.y - y) * t)

    companion object {
        val ZERO = Vec2(0.0, 0.0)
    }
}
