package emberwood.client

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.Pixmap
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.VertexAttribute
import com.badlogic.gdx.graphics.VertexAttributes
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3

object Gfx {
    const val MAX_LIGHTS = 8

    private val VERTEX = """
        attribute vec3 a_position;
        attribute vec3 a_normal;
        attribute vec4 a_color;
        attribute vec2 a_texCoord0;
        uniform mat4 u_projView;
        uniform mat4 u_world;
        varying vec3 v_pos;
        varying vec3 v_normal;
        varying vec4 v_color;
        varying vec2 v_uv;
        void main() {
            vec4 wp = u_world * vec4(a_position, 1.0);
            v_pos = wp.xyz;
            v_normal = (u_world * vec4(a_normal, 0.0)).xyz;
            v_color = a_color;
            v_uv = a_texCoord0;
            gl_Position = u_projView * wp;
        }
    """.trimIndent()

    private val FRAGMENT = """
        #ifdef GL_ES
        precision mediump float;
        #endif
        uniform sampler2D u_texture;
        uniform vec3 u_ambient;
        uniform vec3 u_sunDir;
        uniform vec3 u_sunColor;
        uniform vec3 u_lightPos[$MAX_LIGHTS];
        uniform vec3 u_lightColor[$MAX_LIGHTS];
        uniform float u_lightRadius[$MAX_LIGHTS];
        uniform vec3 u_fogColor;
        uniform vec2 u_fog;
        uniform vec3 u_camPos;
        uniform vec4 u_tint;
        uniform float u_flash;
        uniform float u_unlit;
        varying vec3 v_pos;
        varying vec3 v_normal;
        varying vec4 v_color;
        varying vec2 v_uv;
        void main() {
            vec4 tex = texture2D(u_texture, v_uv);
            vec3 base = tex.rgb * v_color.rgb * u_tint.rgb;
            float dist = length(v_pos - u_camPos);
            float fog = clamp((dist - u_fog.x) / (u_fog.y - u_fog.x), 0.0, 1.0);
            if (u_unlit > 0.5) {
                gl_FragColor = vec4(mix(base, u_fogColor, fog * 0.5), v_color.a * tex.a * u_tint.a);
                return;
            }
            float emissive = max(1.0 - v_color.a, 1.0 - tex.a);
            vec3 n = normalize(v_normal);
            vec3 view = normalize(u_camPos - v_pos);
            vec3 light = mix(u_ambient * 0.55, u_ambient * 1.2, n.y * 0.5 + 0.5) + u_sunColor * max(dot(n, -u_sunDir), 0.0);
            float rim = pow(1.0 - max(dot(n, view), 0.0), 3.0);
            light += (u_ambient + u_sunColor * 0.3) * rim * 0.45;
            for (int i = 0; i < $MAX_LIGHTS; i++) {
                vec3 d = u_lightPos[i] - v_pos;
                float len = length(d);
                float att = clamp(1.0 - len / u_lightRadius[i], 0.0, 1.0);
                float lambert = max(dot(n, d / max(len, 0.001)), 0.0) * 0.7 + 0.3;
                light += u_lightColor[i] * att * att * lambert;
            }
            vec3 color = base * light;
            color = vec3(1.0) - exp(-color * 1.35);
            color = mix(color, base * 1.5, clamp(emissive * 1.6, 0.0, 1.0));
            color = mix(color, vec3(1.0, 0.96, 0.9), u_flash);
            color = mix(color, u_fogColor, fog * (1.0 - clamp(emissive * 1.5, 0.0, 0.8)));
            gl_FragColor = vec4(color, u_tint.a);
        }
    """.trimIndent()

    fun shader(): ShaderProgram {
        ShaderProgram.pedantic = false
        val s = ShaderProgram(VERTEX, FRAGMENT)
        require(s.isCompiled) { "Shader failed: ${s.log}" }
        return s
    }

    val attributes = VertexAttributes(
        VertexAttribute(VertexAttributes.Usage.Position, 3, "a_position"),
        VertexAttribute(VertexAttributes.Usage.Normal, 3, "a_normal"),
        VertexAttribute(VertexAttributes.Usage.ColorPacked, 4, "a_color"),
        VertexAttribute(VertexAttributes.Usage.TextureCoordinates, 2, "a_texCoord0"),
    )

    fun upload(data: MeshData): Mesh? {
        if (data.vertexCount == 0) return null
        val mesh = Mesh(true, data.vertexCount, data.indices.size, attributes)
        mesh.setVertices(data.vertices)
        mesh.setIndices(data.indices)
        return mesh
    }

    fun texture(canvas: PixelCanvas): Texture {
        val pixmap = Pixmap(canvas.width, canvas.height, Pixmap.Format.RGBA8888)
        for (y in 0 until canvas.height) for (x in 0 until canvas.width) {
            val c = canvas[x, y]
            pixmap.drawPixel(x, y, (c shl 8) or (c ushr 24))
        }
        val t = Texture(pixmap)
        t.setFilter(Texture.TextureFilter.Nearest, Texture.TextureFilter.Nearest)
        pixmap.dispose()
        return t
    }
}

class Lighting {
    val ambient = Vector3(0.18f, 0.18f, 0.28f)
    val sunDir = Vector3(-0.4f, -1f, -0.5f).nor()
    val sunColor = Vector3(0.35f, 0.38f, 0.55f)
    val fogColor = Vector3(0.05f, 0.05f, 0.1f)
    var fogNear = 12f
    var fogFar = 30f
    val positions = FloatArray(Gfx.MAX_LIGHTS * 3)
    val colors = FloatArray(Gfx.MAX_LIGHTS * 3)
    val radii = FloatArray(Gfx.MAX_LIGHTS) { 1f }
    private var count = 0

    fun clearLights() {
        count = 0
        positions.fill(0f)
        colors.fill(0f)
        radii.fill(1f)
    }

    fun addLight(x: Float, y: Float, z: Float, r: Float, g: Float, b: Float, radius: Float): Boolean {
        if (count >= Gfx.MAX_LIGHTS) return false
        positions[count * 3] = x
        positions[count * 3 + 1] = y
        positions[count * 3 + 2] = z
        colors[count * 3] = r
        colors[count * 3 + 1] = g
        colors[count * 3 + 2] = b
        radii[count] = radius
        count++
        return true
    }

    fun apply(shader: ShaderProgram, camPos: Vector3) {
        shader.setUniformf("u_ambient", ambient)
        shader.setUniformf("u_sunDir", sunDir)
        shader.setUniformf("u_sunColor", sunColor)
        shader.setUniformf("u_fogColor", fogColor)
        shader.setUniformf("u_fog", fogNear, fogFar)
        shader.setUniformf("u_camPos", camPos)
        shader.setUniform3fv("u_lightPos", positions, 0, positions.size)
        shader.setUniform3fv("u_lightColor", colors, 0, colors.size)
        shader.setUniform1fv("u_lightRadius", radii, 0, radii.size)
    }
}

class DynamicBatch(private val maxQuads: Int = 4000) {
    private val mesh = Mesh(false, maxQuads * 4, maxQuads * 6, Gfx.attributes)
    private val builderVerts = FloatArray(maxQuads * 4 * MeshData.STRIDE)
    private var quads = 0
    lateinit var white: Region

    init {
        val idx = ShortArray(maxQuads * 6)
        for (q in 0 until maxQuads) {
            val b = q * 4
            idx[q * 6] = b.toShort()
            idx[q * 6 + 1] = (b + 1).toShort()
            idx[q * 6 + 2] = (b + 2).toShort()
            idx[q * 6 + 3] = (b + 2).toShort()
            idx[q * 6 + 4] = (b + 3).toShort()
            idx[q * 6 + 5] = b.toShort()
        }
        mesh.setIndices(idx)
    }

    fun begin() {
        quads = 0
    }

    private fun put(i: Int, x: Float, y: Float, z: Float, c: Float) {
        val o = i * MeshData.STRIDE
        builderVerts[o] = x
        builderVerts[o + 1] = y
        builderVerts[o + 2] = z
        builderVerts[o + 3] = 0f
        builderVerts[o + 4] = 1f
        builderVerts[o + 5] = 0f
        builderVerts[o + 6] = c
        builderVerts[o + 7] = (white.u1 + white.u2) / 2
        builderVerts[o + 8] = (white.v1 + white.v2) / 2
    }

    fun quad(x0: Float, y0: Float, z0: Float, x1: Float, y1: Float, z1: Float, x2: Float, y2: Float, z2: Float, x3: Float, y3: Float, z3: Float, color: Float) {
        if (quads >= maxQuads) return
        val v = quads * 4
        put(v, x0, y0, z0, color)
        put(v + 1, x1, y1, z1, color)
        put(v + 2, x2, y2, z2, color)
        put(v + 3, x3, y3, z3, color)
        quads++
    }

    fun disc(x: Float, y: Float, z: Float, rx: Float, rz: Float, color: Float, segments: Int = 14) {
        for (i in 0 until segments) {
            val a0 = (i * Math.PI * 2 / segments).toFloat()
            val a1 = ((i + 1) * Math.PI * 2 / segments).toFloat()
            quad(x, y, z, x + kotlin.math.cos(a1) * rx, y, z + kotlin.math.sin(a1) * rz, x + kotlin.math.cos(a0) * rx, y, z + kotlin.math.sin(a0) * rz, x, y, z, color)
        }
    }

    fun flat(x: Float, y: Float, z: Float, half: Float, color: Float) =
        quad(x - half, y, z + half, x + half, y, z + half, x + half, y, z - half, x - half, y, z - half, color)

    fun cube(x: Float, y: Float, z: Float, half: Float, color: Float) {
        val a = x - half
        val b = x + half
        val c = y - half
        val d = y + half
        val e = z - half
        val f = z + half
        quad(a, d, f, b, d, f, b, d, e, a, d, e, color)
        quad(a, c, f, b, c, f, b, d, f, a, d, f, color)
        quad(b, c, e, a, c, e, a, d, e, b, d, e, color)
        quad(b, c, f, b, c, e, b, d, e, b, d, f, color)
        quad(a, c, e, a, c, f, a, d, f, a, d, e, color)
    }

    fun ring(x: Float, y: Float, z: Float, radius: Float, thickness: Float, color: Float, segments: Int = 24) {
        for (i in 0 until segments) {
            val a0 = (i * Math.PI * 2 / segments).toFloat()
            val a1 = ((i + 1) * Math.PI * 2 / segments).toFloat()
            val r0 = radius - thickness
            val c0 = kotlin.math.cos(a0)
            val s0 = kotlin.math.sin(a0)
            val c1 = kotlin.math.cos(a1)
            val s1 = kotlin.math.sin(a1)
            quad(x + c0 * r0, y, z + s0 * r0, x + c1 * r0, y, z + s1 * r0, x + c1 * radius, y, z + s1 * radius, x + c0 * radius, y, z + s0 * radius, color)
        }
    }

    fun end(shader: ShaderProgram) {
        if (quads == 0) return
        mesh.setVertices(builderVerts, 0, quads * 4 * MeshData.STRIDE)
        shader.setUniformMatrix("u_world", IDENTITY)
        mesh.render(shader, GL20.GL_TRIANGLES, 0, quads * 6)
    }

    fun dispose() = mesh.dispose()

    companion object {
        private val IDENTITY = Matrix4()
    }
}

fun glEnableDepth() {
    Gdx.gl.glEnable(GL20.GL_DEPTH_TEST)
    Gdx.gl.glDepthFunc(GL20.GL_LEQUAL)
    Gdx.gl.glEnable(GL20.GL_CULL_FACE)
    Gdx.gl.glCullFace(GL20.GL_BACK)
}
