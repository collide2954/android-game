package emberwood.client

import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

data class Ring(val y: Float, val rx: Float, val rz: Float, val ox: Float = 0f, val oz: Float = 0f)

class Sample(val t: Float, val angle: Float, val nx: Float, val ny: Float, val nz: Float)

class MeshPart(val mesh: MeshData, val offset: Vec3f)

class MeshRig(val kind: RigKind, val parts: Map<Part, MeshPart>) {
    val height: Float
        get() = parts.values.maxOf { part ->
            var top = 0f
            for (i in 0 until part.mesh.vertexCount) top = maxOf(top, part.mesh.vertices[i * MeshData.STRIDE + 1])
            part.offset.y + top
        }
}

class ProcBuilder(private val white: Region = Region(0f, 0f, 0f, 0f)) {
    private val builder = MeshBuilder()
    private var current = Matrix4()
    private val stack = ArrayDeque<Matrix4>()
    private val pos = FloatArray(12)
    private val nor = FloatArray(12)
    private val col = FloatArray(4)
    private val v = Vector3()

    fun at(x: Float, y: Float, z: Float, rotX: Float = 0f, rotY: Float = 0f, rotZ: Float = 0f, block: () -> Unit) {
        stack.addLast(current)
        current = Matrix4(current).translate(x, y, z)
        if (rotY != 0f) current.rotateRad(Vector3.Y, rotY)
        if (rotX != 0f) current.rotateRad(Vector3.X, rotX)
        if (rotZ != 0f) current.rotateRad(Vector3.Z, rotZ)
        block()
        current = stack.removeLast()
    }

    private fun corner(k: Int, x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, color: Int) {
        v.set(x, y, z).mul(current)
        pos[k * 3] = v.x
        pos[k * 3 + 1] = v.y
        pos[k * 3 + 2] = v.z
        v.set(nx, ny, nz).rot(current).nor()
        nor[k * 3] = v.x
        nor[k * 3 + 1] = v.y
        nor[k * 3 + 2] = v.z
        col[k] = Colors3.pack(color)
    }

    private fun emit() = builder.quad4(pos, nor, col, (white.u1 + white.u2) / 2, (white.v1 + white.v2) / 2)

    private class Vert(val x: Float, val y: Float, val z: Float, val nx: Float, val ny: Float, val nz: Float, val c: Int)

    private fun grid(rows: List<List<Vert>>, openFront: Float = 0f) {
        val cols = rows[0].size - 1
        for (i in 0 until rows.size - 1) for (j in 0 until cols) {
            if (openFront > 0f) {
                val mid = (-2.0 * PI * (j + 0.5) / cols).toFloat()
                val dz = sin(mid)
                val dx = cos(mid)
                val angleFromFront = kotlin.math.atan2(dx, dz)
                if (kotlin.math.abs(angleFromFront) < openFront) continue
            }
            val a = rows[i][j]
            val b = rows[i + 1][j]
            val c = rows[i + 1][j + 1]
            val d = rows[i][j + 1]
            for ((k, p) in listOf(a, d, c, b).withIndex()) corner(k, p.x, p.y, p.z, p.nx, p.ny, p.nz, p.c)
            emit()
        }
    }

    fun lathe(rings: List<Ring>, segments: Int, openFront: Float = 0f, color: (Sample) -> Int) {
        val rows = rings.mapIndexed { i, r ->
            val prev = rings[(i - 1).coerceAtLeast(0)]
            val next = rings[(i + 1).coerceAtMost(rings.size - 1)]
            val dy = (next.y - prev.y).let { if (it == 0f) 1e-4f else it }
            val dr = ((next.rx + next.rz) - (prev.rx + prev.rz)) / 2f
            val slope = -dr / dy
            (0..segments).map { j ->
                val a = (-2.0 * PI * j / segments).toFloat()
                val ca = cos(a)
                val sa = sin(a)
                var nx = ca / r.rx.coerceAtLeast(1e-4f) * (r.rx + r.rz) / 2f
                var nz = sa / r.rz.coerceAtLeast(1e-4f) * (r.rx + r.rz) / 2f
                var ny = slope
                val len = sqrt(nx * nx + ny * ny + nz * nz)
                nx /= len
                ny /= len
                nz /= len
                Vert(r.ox + r.rx * ca, r.y, r.oz + r.rz * sa, nx, ny, nz, color(Sample(i / (rings.size - 1f), a, nx, ny, nz)))
            }
        }
        grid(rows, openFront)
    }

    fun ellipsoid(cx: Float, cy: Float, cz: Float, rx: Float, ry: Float, rz: Float, segments: Int, stacks: Int, from: Float = -1f, to: Float = 1f, openFront: Float = 0f, color: (Sample) -> Int) {
        val rows = (0..stacks).map { i ->
            val t = i / stacks.toFloat()
            val phi = (PI / 2 * (from + (to - from) * t)).toFloat()
            val cp = cos(phi)
            val sp = sin(phi)
            (0..segments).map { j ->
                val a = (-2.0 * PI * j / segments).toFloat()
                val ca = cos(a)
                val sa = sin(a)
                var nx = cp * ca / rx
                var ny = sp / ry
                var nz = cp * sa / rz
                val len = sqrt(nx * nx + ny * ny + nz * nz)
                nx /= len
                ny /= len
                nz /= len
                Vert(cx + rx * cp * ca, cy + ry * sp, cz + rz * cp * sa, nx, ny, nz, color(Sample(t, a, nx, ny, nz)))
            }
        }
        grid(rows, openFront)
    }

    fun box(cx: Float, cy: Float, cz: Float, hx: Float, hy: Float, hz: Float, color: Int) {
        val faces = listOf(
            floatArrayOf(1f, 0f, 0f), floatArrayOf(-1f, 0f, 0f), floatArrayOf(0f, 1f, 0f),
            floatArrayOf(0f, -1f, 0f), floatArrayOf(0f, 0f, 1f), floatArrayOf(0f, 0f, -1f),
        )
        for (n in faces) {
            val (ux, uy, uz) = if (n[1] != 0f) Triple(1f, 0f, 0f) else Triple(0f, 1f, 0f)
            val wx = n[1] * uz - n[2] * uy
            val wy = n[2] * ux - n[0] * uz
            val wz = n[0] * uy - n[1] * ux
            val c = floatArrayOf(-1f, -1f, -1f, 1f, 1f, 1f, 1f, -1f)
            for (k in 0 until 4) {
                val a = c[k * 2]
                val b = c[k * 2 + 1]
                val x = cx + (n[0] + ux * b + wx * a) * hx
                val y = cy + (n[1] + uy * b + wy * a) * hy
                val z = cz + (n[2] + uz * b + wz * a) * hz
                corner(k, x, y, z, n[0], n[1], n[2], color)
            }
            emit()
        }
    }

    fun build(): MeshData = builder.build().firstOrNull() ?: MeshData.EMPTY
}
