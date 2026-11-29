package emberwood.client

import emberwood.Vec2

class Joystick(val radius: Double = 110.0, private val deadZone: Double = 0.12) {
    var active = false
        private set
    var origin = Vec2.ZERO
        private set
    var knobOffset = Vec2.ZERO
        private set
    private var pointer = -1

    val direction: Vec2
        get() {
            if (!active) return Vec2.ZERO
            val v = knobOffset * (1.0 / radius)
            return if (v.length < deadZone) Vec2.ZERO else v
        }

    fun owns(id: Int) = active && pointer == id

    fun press(id: Int, x: Double, y: Double) {
        if (active) return
        active = true
        pointer = id
        origin = Vec2(x, y)
        knobOffset = Vec2.ZERO
    }

    fun drag(id: Int, x: Double, y: Double) {
        if (!owns(id)) return
        val p = Vec2(x, y)
        var offset = p - origin
        if (offset.length > radius) {
            origin = p - offset.normalized() * radius
            offset = p - origin
        }
        knobOffset = offset
    }

    fun release(id: Int) {
        if (!owns(id)) return
        active = false
        pointer = -1
        knobOffset = Vec2.ZERO
    }
}
