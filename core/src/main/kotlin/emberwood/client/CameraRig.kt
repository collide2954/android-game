package emberwood.client

import emberwood.Vec2
import kotlin.math.exp
import kotlin.random.Random

class CameraRig(private val maxShake: Double = 0.35) {
    var position = Vec2.ZERO
        private set
    var shakeOffset = Vec2.ZERO
        private set
    private var trauma = 0.0
    private val random = Random(42)

    fun snap(p: Vec2) {
        position = p
    }

    fun shake(amount: Double) {
        trauma = (trauma + amount).coerceAtMost(1.0)
    }

    fun follow(target: Vec2, dt: Double) {
        position = position.lerp(target, 1.0 - exp(-dt * 7.0))
        trauma = (trauma - dt * 1.6).coerceAtLeast(0.0)
        shakeOffset = if (trauma <= 0.0) Vec2.ZERO else {
            val power = trauma * trauma * maxShake
            Vec2((random.nextDouble() * 2 - 1) * power, (random.nextDouble() * 2 - 1) * power)
        }
    }
}
