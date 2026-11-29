package emberwood.client

import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

class Particle(
    var x: Float, var y: Float, var z: Float,
    var vx: Float, var vy: Float, var vz: Float,
    var life: Float, val maxLife: Float, val size: Float, val color: Int,
    val gravity: Float, val drag: Float = 0f,
)

class FloatingText(var x: Float, var y: Float, var z: Float, val text: String, val color: Int, var life: Float, val maxLife: Float, val big: Boolean)

class Projectile(
    val fx: Float, val fy: Float, val fz: Float,
    val tx: Float, val ty: Float, val tz: Float,
    var t: Float, val duration: Float, val color: Int, val size: Float, val arc: Float,
) {
    fun position(): Triple<Float, Float, Float> {
        val k = (t / duration).coerceIn(0f, 1f)
        return Triple(fx + (tx - fx) * k, fy + (ty - fy) * k + sin(k * Math.PI.toFloat()) * arc, fz + (tz - fz) * k)
    }
}

class Shockwave(val x: Float, val y: Float, val z: Float, val r0: Float, val r1: Float, var life: Float, val maxLife: Float, val color: Int)

class FlashLight(val x: Float, val y: Float, val z: Float, val r: Float, val g: Float, val b: Float, val radius: Float, var life: Float, val maxLife: Float)

class Effects(seed: Int = 3) {
    val particles = ArrayList<Particle>()
    val texts = ArrayList<FloatingText>()
    val projectiles = ArrayList<Projectile>()
    val rings = ArrayList<Shockwave>()
    val lights = ArrayList<FlashLight>()
    private val rng = Random(seed)

    fun update(dt: Float) {
        val pit = particles.iterator()
        while (pit.hasNext()) {
            val p = pit.next()
            p.life -= dt
            if (p.life <= 0) {
                pit.remove()
                continue
            }
            p.vy -= p.gravity * dt
            val d = 1f - p.drag * dt
            p.vx *= d
            p.vy *= d
            p.vz *= d
            p.x += p.vx * dt
            p.y += p.vy * dt
            p.z += p.vz * dt
        }
        texts.removeAll { it.life -= dt; it.y += dt * 1.1f; it.life <= 0 }
        rings.removeAll { it.life -= dt; it.life <= 0 }
        lights.removeAll { it.life -= dt; it.life <= 0 }
        val prIt = projectiles.iterator()
        while (prIt.hasNext()) {
            val pr = prIt.next()
            pr.t += dt
            val (x, y, z) = pr.position()
            if (rng.nextFloat() < 0.7f) spark(x, y, z, pr.color, 1, speed = 0.3f, life = 0.25f, size = pr.size * 0.6f, gravity = 0f)
            if (pr.t >= pr.duration) prIt.remove()
        }
    }

    fun spark(x: Float, y: Float, z: Float, color: Int, count: Int, speed: Float = 2f, life: Float = 0.5f, size: Float = 0.06f, gravity: Float = 6f, up: Float = 1.5f) {
        repeat(count) {
            val a = rng.nextFloat() * Math.PI.toFloat() * 2
            val s = speed * (0.4f + rng.nextFloat() * 0.6f)
            particles += Particle(
                x, y, z, cos(a) * s, up * (0.5f + rng.nextFloat()), sin(a) * s,
                life * (0.6f + rng.nextFloat() * 0.4f), life, size * (0.7f + rng.nextFloat() * 0.6f), color, gravity, drag = 1.5f,
            )
        }
    }

    fun rise(x: Float, y: Float, z: Float, color: Int, count: Int, radius: Float, life: Float = 1.2f, size: Float = 0.05f) {
        repeat(count) {
            val a = rng.nextFloat() * Math.PI.toFloat() * 2
            val r = radius * rng.nextFloat()
            particles += Particle(x + cos(a) * r, y + rng.nextFloat() * 0.3f, z + sin(a) * r, 0f, 0.8f + rng.nextFloat(), 0f, life, life, size, color, gravity = -0.2f)
        }
    }

    fun text(x: Float, y: Float, z: Float, text: String, color: Int, big: Boolean = false) {
        val jitter = (rng.nextFloat() - 0.5f) * 0.4f
        texts += FloatingText(x + jitter, y, z, text, color, if (big) 1.6f else 1.0f, if (big) 1.6f else 1.0f, big)
    }

    fun projectile(fx: Float, fy: Float, fz: Float, tx: Float, ty: Float, tz: Float, color: Int, size: Float, speed: Float = 18f, arc: Float = 0.3f) {
        val dx = tx - fx
        val dz = tz - fz
        val dist = kotlin.math.sqrt(dx * dx + dz * dz)
        projectiles += Projectile(fx, fy, fz, tx, ty, tz, 0f, (dist / speed).coerceIn(0.06f, 0.5f), color, size, arc)
    }

    fun ring(x: Float, y: Float, z: Float, r0: Float, r1: Float, life: Float, color: Int) {
        rings += Shockwave(x, y, z, r0, r1, life, life, color)
    }

    fun flash(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, radius: Float, life: Float) {
        lights += FlashLight(x, y, z, r, g, b, radius, life, life)
    }

    fun draw(batch: DynamicBatch) {
        for (p in particles) {
            val fade = (p.life / p.maxLife).coerceIn(0f, 1f)
            batch.cube(p.x, p.y, p.z, p.size * (0.4f + 0.6f * fade), Colors3.pack((p.color and 0xFFFFFF) or ((fade * 255).toInt() shl 24)))
        }
        for (pr in projectiles) {
            val (x, y, z) = pr.position()
            batch.cube(x, y, z, pr.size, Colors3.pack(pr.color))
        }
        for (r in rings) {
            val k = 1f - r.life / r.maxLife
            val alpha = ((1f - k) * 200).toInt()
            batch.ring(r.x, r.y, r.z, r.r0 + (r.r1 - r.r0) * k, 0.12f, Colors3.pack((r.color and 0xFFFFFF) or (alpha shl 24)))
        }
    }
}
