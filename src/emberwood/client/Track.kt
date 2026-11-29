package emberwood.client

import emberwood.Vec2

class Track(private val capacity: Int = 16) {
    private val times = ArrayDeque<Double>()
    private val points = ArrayDeque<Vec2>()

    val size get() = times.size
    val latest: Vec2? get() = points.lastOrNull()

    fun add(time: Double, p: Vec2) {
        times.addLast(time)
        points.addLast(p)
        while (times.size > capacity) {
            times.removeFirst()
            points.removeFirst()
        }
    }

    fun at(time: Double): Vec2 {
        if (points.isEmpty()) return Vec2.ZERO
        if (time <= times.first()) return points.first()
        for (i in 1 until times.size) {
            if (time <= times[i]) {
                val a = points[i - 1]
                val b = points[i]
                if (a.distanceTo(b) > SNAP_DISTANCE) return b
                val span = times[i] - times[i - 1]
                val t = if (span <= 0) 1.0 else (time - times[i - 1]) / span
                return a.lerp(b, t)
            }
        }
        return points.last()
    }

    companion object {
        const val SNAP_DISTANCE = 6.0
    }
}
