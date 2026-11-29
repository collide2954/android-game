package emberwood.client

class VoxelModel(val sx: Int, val sy: Int, val sz: Int) {
    val colors = IntArray(sx * sy * sz)

    fun inside(x: Int, y: Int, z: Int) = x in 0 until sx && y in 0 until sy && z in 0 until sz

    operator fun get(x: Int, y: Int, z: Int): Int = if (inside(x, y, z)) colors[(y * sz + z) * sx + x] else 0

    operator fun set(x: Int, y: Int, z: Int, c: Int) {
        if (inside(x, y, z)) colors[(y * sz + z) * sx + x] = c
    }

    fun fill(x: Int, y: Int, z: Int, w: Int, h: Int, d: Int, c: Int) {
        for (yy in y until y + h) for (zz in z until z + d) for (xx in x until x + w) this[xx, yy, zz] = c
    }

    fun ellipsoid(cx: Double, cy: Double, cz: Double, rx: Double, ry: Double, rz: Double, color: (Int, Int, Int) -> Int) {
        for (y in 0 until sy) for (z in 0 until sz) for (x in 0 until sx) {
            val dx = (x + 0.5 - cx) / rx
            val dy = (y + 0.5 - cy) / ry
            val dz = (z + 0.5 - cz) / rz
            if (dx * dx + dy * dy + dz * dz <= 1.0) this[x, y, z] = color(x, y, z)
        }
    }

    fun count() = colors.count { it != 0 }
}

class MeshData(val vertices: FloatArray, val indices: ShortArray) {
    val vertexCount get() = vertices.size / STRIDE

    companion object {
        const val STRIDE = 9
        val EMPTY = MeshData(FloatArray(0), ShortArray(0))
    }
}

object Colors3 {
    fun pack(argb: Int, shade: Float = 1f): Float {
        val a = (argb ushr 24) and 0xFF
        val r = (((argb shr 16) and 0xFF) * shade).toInt().coerceIn(0, 255)
        val g = (((argb shr 8) and 0xFF) * shade).toInt().coerceIn(0, 255)
        val b = ((argb and 0xFF) * shade).toInt().coerceIn(0, 255)
        val abgr = (a shl 24) or (b shl 16) or (g shl 8) or r
        return java.lang.Float.intBitsToFloat(abgr and 0xFEFFFFFF.toInt())
    }

    val WHITE = pack(-1)
}

class MeshBuilder {
    companion object {
        const val MAX_VERTICES = 60_000
    }

    private val done = mutableListOf<MeshData>()
    private var verts = FloatArray(4096)
    private var vCount = 0
    private var idx = ShortArray(6144)
    private var iCount = 0

    val isEmpty get() = vCount == 0 && done.isEmpty()

    private fun flush() {
        if (vCount == 0) return
        done += MeshData(verts.copyOf(vCount * MeshData.STRIDE), idx.copyOf(iCount))
        vCount = 0
        iCount = 0
    }

    private fun vertex(x: Float, y: Float, z: Float, nx: Float, ny: Float, nz: Float, c: Float, u: Float, v: Float) {
        val o = vCount * MeshData.STRIDE
        if (o + MeshData.STRIDE > verts.size) verts = verts.copyOf(verts.size * 2)
        verts[o] = x
        verts[o + 1] = y
        verts[o + 2] = z
        verts[o + 3] = nx
        verts[o + 4] = ny
        verts[o + 5] = nz
        verts[o + 6] = c
        verts[o + 7] = u
        verts[o + 8] = v
        vCount++
    }

    fun quad(
        x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float,
        x2: Float, y2: Float, z2: Float, x3: Float, y3: Float, z3: Float,
        nx: Float, ny: Float, nz: Float, color: Float,
        u1: Float, v1: Float, u2: Float, v2: Float, rotate: Int = 0,
    ) {
        if (vCount + 4 > MAX_VERTICES) flush()
        if (iCount + 6 > idx.size) idx = idx.copyOf(idx.size * 2)
        val us = floatArrayOf(u1, u2, u2, u1)
        val vs = floatArrayOf(v2, v2, v1, v1)
        val r = ((rotate % 4) + 4) % 4
        val base = vCount
        vertex(x0, y0, z0, nx, ny, nz, color, us[r % 4], vs[r % 4])
        vertex(x1, y1, z1, nx, ny, nz, color, us[(r + 1) % 4], vs[(r + 1) % 4])
        vertex(x2, y2, z2, nx, ny, nz, color, us[(r + 2) % 4], vs[(r + 2) % 4])
        vertex(x3, y3, z3, nx, ny, nz, color, us[(r + 3) % 4], vs[(r + 3) % 4])
        idx[iCount++] = base.toShort()
        idx[iCount++] = (base + 1).toShort()
        idx[iCount++] = (base + 2).toShort()
        idx[iCount++] = (base + 2).toShort()
        idx[iCount++] = (base + 3).toShort()
        idx[iCount++] = base.toShort()
    }

    fun quad4(p: FloatArray, n: FloatArray, c: FloatArray, u: Float, v: Float) {
        if (vCount + 4 > MAX_VERTICES) flush()
        if (iCount + 6 > idx.size) idx = idx.copyOf(idx.size * 2)
        val base = vCount
        for (k in 0 until 4) vertex(p[k * 3], p[k * 3 + 1], p[k * 3 + 2], n[k * 3], n[k * 3 + 1], n[k * 3 + 2], c[k], u, v)
        idx[iCount++] = base.toShort()
        idx[iCount++] = (base + 1).toShort()
        idx[iCount++] = (base + 2).toShort()
        idx[iCount++] = (base + 2).toShort()
        idx[iCount++] = (base + 3).toShort()
        idx[iCount++] = base.toShort()
    }

    fun build(): List<MeshData> {
        flush()
        return done.toList()
    }
}

class Region(val u1: Float, val v1: Float, val u2: Float, val v2: Float)

object VoxelMesher {
    private val faces = listOf(
        intArrayOf(1, 0, 0, 1, 0, 1, 0, 0, -1, 0, 1, 0),
        intArrayOf(-1, 0, 0, 0, 0, 0, 0, 0, 1, 0, 1, 0),
        intArrayOf(0, 0, 1, 0, 0, 1, 1, 0, 0, 0, 1, 0),
        intArrayOf(0, 0, -1, 1, 0, 0, -1, 0, 0, 0, 1, 0),
        intArrayOf(0, 1, 0, 0, 1, 1, 1, 0, 0, 0, 0, -1),
        intArrayOf(0, -1, 0, 0, 0, 0, 1, 0, 0, 0, 0, 1),
    )
    private val shades = floatArrayOf(0.84f, 0.84f, 0.92f, 0.92f, 1f, 0.62f)

    fun append(
        builder: MeshBuilder, model: VoxelModel, size: Float,
        pivotX: Float = 0f, pivotY: Float = 0f, pivotZ: Float = 0f,
        ox: Float = 0f, oy: Float = 0f, oz: Float = 0f, white: Region = Region(0f, 0f, 0f, 0f),
    ) {
        for (y in 0 until model.sy) for (z in 0 until model.sz) for (x in 0 until model.sx) {
            val c = model[x, y, z]
            if (c == 0) continue
            for ((f, d) in faces.withIndex()) {
                if (model[x + d[0], y + d[1], z + d[2]] != 0) continue
                val bx = x + d[3]
                val by = y + d[4]
                val bz = z + d[5]
                fun px(vx: Int) = (vx - pivotX) * size + ox
                fun py(vy: Int) = (vy - pivotY) * size + oy
                fun pz(vz: Int) = (vz - pivotZ) * size + oz
                val ux = d[6]
                val uy = d[7]
                val uz = d[8]
                val vx = d[9]
                val vy = d[10]
                val vz = d[11]
                builder.quad(
                    px(bx), py(by), pz(bz),
                    px(bx + ux), py(by + uy), pz(bz + uz),
                    px(bx + ux + vx), py(by + uy + vy), pz(bz + uz + vz),
                    px(bx + vx), py(by + vy), pz(bz + vz),
                    d[0].toFloat(), d[1].toFloat(), d[2].toFloat(),
                    Colors3.pack(c, shades[f]), white.u1, white.v1, white.u2, white.v2,
                )
            }
        }
    }

    fun mesh(model: VoxelModel, size: Float, pivotX: Float = 0f, pivotY: Float = 0f, pivotZ: Float = 0f, white: Region = Region(0f, 0f, 0f, 0f)): MeshData {
        val b = MeshBuilder()
        append(b, model, size, pivotX, pivotY, pivotZ, white = white)
        return b.build().firstOrNull() ?: MeshData.EMPTY
    }

    fun extrude(canvas: PixelCanvas, depth: Int): VoxelModel {
        val m = VoxelModel(canvas.width, canvas.height, depth)
        for (y in 0 until canvas.height) for (x in 0 until canvas.width) {
            val c = canvas[x, canvas.height - 1 - y]
            if (c != 0) for (z in 0 until depth) m[x, y, z] = c
        }
        return m
    }
}
