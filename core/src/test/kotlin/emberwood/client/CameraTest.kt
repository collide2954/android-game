package emberwood.client

import emberwood.Vec2
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class CameraTest {
    @Test
    fun easesTowardTarget() {
        val cam = CameraRig()
        cam.snap(Vec2(0.0, 0.0))
        cam.follow(Vec2(10.0, 0.0), dt = 0.1)
        assertTrue(cam.position.x > 0.0 && cam.position.x < 10.0)
        repeat(200) { cam.follow(Vec2(10.0, 0.0), 0.1) }
        assertEquals(10.0, cam.position.x, 0.01)
    }

    @Test
    fun shakeDecaysToZero() {
        val cam = CameraRig()
        cam.shake(1.0)
        cam.follow(Vec2.ZERO, 0.016)
        assertTrue(cam.shakeOffset.length > 0.0)
        repeat(100) { cam.follow(Vec2.ZERO, 0.05) }
        assertEquals(Vec2.ZERO, cam.shakeOffset)
    }
}
