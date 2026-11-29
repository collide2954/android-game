package emberwood.client

import emberwood.Collision
import emberwood.TileMap
import emberwood.Vec2
import emberwood.World

class LocalMover(private val map: TileMap, start: Vec2) {
    var position = start
        private set
    var facing = Vec2(1.0, 0.0)
        private set
    var moving = false
        private set

    fun step(input: Vec2, speed: Double, dt: Double) {
        val dir = input.clampLength(1.0)
        moving = dir.length > 0.0
        if (!moving) return
        facing = dir.normalized()
        position = Collision.move(map, position, dir * (speed * dt), World.PLAYER_RADIUS)
    }

    fun correct(p: Vec2) {
        position = p
    }
}

class MoveThrottle(private val intervalMs: Double = 66.0) {
    private var lastTime = Double.NEGATIVE_INFINITY
    private var lastPos: Vec2? = null
    private var lastFacing: Vec2? = null

    fun shouldSend(now: Double, pos: Vec2, facing: Vec2): Boolean {
        if (now - lastTime < intervalMs) return false
        val changed = lastPos == null || pos.distanceTo(lastPos!!) > 1e-3 || facing != lastFacing
        if (!changed) return false
        lastTime = now
        lastPos = pos
        lastFacing = facing
        return true
    }
}
