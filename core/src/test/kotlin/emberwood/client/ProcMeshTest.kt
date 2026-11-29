package emberwood.client

import emberwood.CharacterClass
import kotlin.math.abs
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ProcMeshTest {
    private fun normals(m: MeshData) = (0 until m.vertexCount).map { i ->
        val o = i * MeshData.STRIDE
        Triple(m.vertices[o + 3], m.vertices[o + 4], m.vertices[o + 5])
    }

    @Test
    fun latheBuildsSegmentQuadsBetweenRings() {
        val b = ProcBuilder()
        b.lathe(listOf(Ring(0f, 1f, 1f), Ring(1f, 0.5f, 0.5f), Ring(2f, 0.8f, 0.8f)), segments = 8) { -1 }
        assertEquals(2 * 8 * 4, b.build().vertexCount)
    }

    @Test
    fun ellipsoidNormalsAreUnitAndPointOutward() {
        val b = ProcBuilder()
        b.ellipsoid(0f, 0f, 0f, 1f, 2f, 1f, 10, 8) { -1 }
        val m = b.build()
        for ((i, n) in normals(m).withIndex()) {
            val len = sqrt(n.first * n.first + n.second * n.second + n.third * n.third)
            assertTrue(abs(len - 1f) < 1e-3f)
            val o = i * MeshData.STRIDE
            val dot = m.vertices[o] * n.first + m.vertices[o + 1] * n.second + m.vertices[o + 2] * n.third
            assertTrue(dot >= -1e-4f)
        }
    }

    @Test
    fun transformsMovePrimitives() {
        val b = ProcBuilder()
        b.at(5f, 0f, 0f) { b.ellipsoid(0f, 0f, 0f, 1f, 1f, 1f, 6, 4) { -1 } }
        val m = b.build()
        val xs = (0 until m.vertexCount).map { m.vertices[it * MeshData.STRIDE] }
        assertTrue(xs.min() > 3.9f && xs.max() < 6.1f)
    }

    @Test
    fun everyClassGetsASmoothHumanoidOfNaturalHeight() {
        for (cls in CharacterClass.entries) {
            val rig = Humanoids.hero(cls)
            assertTrue(rig.height in 1.6f..2.0f, "$cls height ${rig.height}")
            for (p in listOf(Part.HEAD, Part.TORSO, Part.ARM_L, Part.ARM_R)) assertTrue((rig.parts[p]?.mesh?.vertexCount ?: 0) > 50, "$cls $p")
        }
    }
}
