package emberwood.client

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class VoxelTest {
    private val red = Palette.argb(0xFF0000)

    @Test
    fun singleVoxelHasSixFaces() {
        val m = VoxelModel(1, 1, 1).apply { this[0, 0, 0] = red }
        val mesh = VoxelMesher.mesh(m, 1f)
        assertEquals(6 * 4, mesh.vertexCount)
        assertEquals(6 * 6, mesh.indices.size)
    }

    @Test
    fun hiddenFacesBetweenNeighborsAreCulled() {
        val m = VoxelModel(2, 1, 1).apply { this[0, 0, 0] = red; this[1, 0, 0] = red }
        assertEquals(10 * 4, VoxelMesher.mesh(m, 1f).vertexCount)
    }

    @Test
    fun scaleAndPivotPositionVertices() {
        val m = VoxelModel(2, 2, 2).apply { fill(0, 0, 0, 2, 2, 2, red) }
        val mesh = VoxelMesher.mesh(m, 0.5f, pivotX = 1f, pivotY = 0f, pivotZ = 1f)
        val xs = (0 until mesh.vertexCount).map { mesh.vertices[it * MeshData.STRIDE] }
        val ys = (0 until mesh.vertexCount).map { mesh.vertices[it * MeshData.STRIDE + 1] }
        assertEquals(-0.5f, xs.min())
        assertEquals(0.5f, xs.max())
        assertEquals(0f, ys.min())
        assertEquals(1f, ys.max())
    }

    @Test
    fun emptyModelProducesNothing() {
        assertEquals(0, VoxelMesher.mesh(VoxelModel(3, 3, 3), 1f).vertexCount)
    }

    @Test
    fun builderSplitsBeforeShortIndexOverflow() {
        val b = MeshBuilder()
        repeat(20_000) { b.quad(0f, 0f, 0f, 1f, 0f, 0f, 1f, 1f, 0f, 0f, 1f, 0f, 0f, 0f, 1f, -1f, 0f, 0f, 1f, 1f) }
        val parts = b.build()
        assertTrue(parts.size >= 2)
        assertTrue(parts.all { it.vertexCount <= MeshBuilder.MAX_VERTICES })
        assertEquals(80_000, parts.sumOf { it.vertexCount })
    }

    @Test
    fun emissiveVoxelsKeepTheirGlowInVertexAlpha() {
        val m = VoxelModel(1, 1, 1).apply { this[0, 0, 0] = Palette.argb(0xFFE28A, 128) }
        val mesh = VoxelMesher.mesh(m, 1f)
        val bits = java.lang.Float.floatToRawIntBits(mesh.vertices[6])
        val alpha = (bits ushr 24) and 0xFF
        assertTrue(alpha in 120..130, "alpha=$alpha")
    }
}
