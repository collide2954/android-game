package emberwood.client

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.GL20
import com.badlogic.gdx.graphics.Mesh
import com.badlogic.gdx.graphics.PerspectiveCamera
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.glutils.ShaderProgram
import com.badlogic.gdx.math.MathUtils
import com.badlogic.gdx.math.Matrix4
import com.badlogic.gdx.math.Vector3
import com.badlogic.gdx.utils.Disposable
import emberwood.CharacterClass
import emberwood.EntityKind
import emberwood.Flags
import emberwood.ItemType
import emberwood.MonsterType
import emberwood.NpcType
import emberwood.Tile
import emberwood.TileMap
import emberwood.Vec2
import emberwood.Zone
import kotlin.math.atan2
import kotlin.math.exp
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.sin
import kotlin.math.sqrt

class ActorState(
    val id: Int,
    val kind: EntityKind,
    val type: String,
    var pos: Vec2,
    var flags: Int = 0,
    var facing: Vec2? = null,
)

class Visual(val id: Int, val kind: EntityKind, val type: String, val rig: MeshRig) {
    var pos = Vec2.ZERO
    var yaw = 0f
    var targetYaw = 0f
    var walkPhase = 0.0
    var moving = false
    var attack = 0.0
    var flash = 0f
    var flags = 0
    var fall = 0f
    var seen = 0
    var time = 0.0
    var initialized = false

    fun hit() {
        flash = 1f
    }

    fun swing(toward: Vec2?) {
        attack = 0.0001
        if (toward != null) faceToward(toward)
    }

    fun faceToward(p: Vec2) {
        val d = p - pos
        if (d.length > 0.05) targetYaw = atan2(d.x, d.y).toFloat()
    }
}

class Corpse(val visual: Visual, var life: Float)

class WorldRenderer(val map: TileMap) : Disposable {
    companion object {
        const val CHUNK = 8
    }

    val camera = PerspectiveCamera(42f, Gdx.graphics.width.toFloat(), Gdx.graphics.height.toFloat()).apply {
        near = 0.3f
        far = 70f
    }
    val rig = CameraRig(maxShake = 0.25)
    val lighting = Lighting()
    val effects = Effects()
    val atlas = Atlas.build()
    private val texture: Texture = Gfx.texture(atlas.canvas)
    private val shader: ShaderProgram = Gfx.shader()
    private val batch = DynamicBatch().also { it.white = atlas.white }
    private val chunks = HashMap<Int, List<Mesh>>()
    private val rigMeshes = HashMap<String, Map<Part, Mesh>>()
    var daylight = 0f
    var zoom = 1f
    private val lootMeshes = HashMap<String, Mesh?>()
    val visuals = HashMap<Int, Visual>()
    private val corpses = ArrayList<Corpse>()
    private val tmp = Matrix4()
    private val world = Matrix4()
    private var zoneBlend = Zone.VILLAGE
    private var time = 0.0
    private val lanterns = map.lanterns().map { (x, y) -> Vector3(x + 0.5f, map.height(x, y) * TerrainMesher.LEVEL + 1.45f, y + 0.5f) }
    private val windows = buildList {
        for (y in 0 until map.height) for (x in 0 until map.width) {
            if (Art.isWindow(map, x, y) && map[x, y + 1] != Tile.WALL) add(Vector3(x + 0.5f, map.height(x, y) * TerrainMesher.LEVEL + 0.8f, y + 1.3f))
        }
    }
    var focus = Vec2.ZERO
        private set
    var playerLight = true
    var localId = 0

    fun groundY(p: Vec2): Float = (map.surfaceHeight(p) * TerrainMesher.LEVEL).toFloat()

    fun snap(p: Vec2) {
        rig.snap(p)
        focus = p
    }

    private fun rigFor(kind: EntityKind, type: String): MeshRig = when (kind) {
        EntityKind.PLAYER -> Humanoids.hero(CharacterClass.valueOf(type))
        EntityKind.NPC -> Humanoids.npc(NpcType.valueOf(type))
        EntityKind.MONSTER -> when (val m = MonsterType.valueOf(type)) {
            MonsterType.SKELETON -> Humanoids.skeleton(Held.RUSTY_SWORD)
            MonsterType.SKELETON_ARCHER -> Humanoids.skeleton(Held.BOW)
            else -> Models.monster(m).toMeshRig()
        }
    }

    private val rigCache = HashMap<String, MeshRig>()

    fun sync(actors: Collection<ActorState>, dt: Float) {
        val alive = HashSet<Int>()
        for (a in actors) {
            alive += a.id
            val key = "${a.kind}:${a.type}"
            val v = visuals.getOrPut(a.id) { Visual(a.id, a.kind, a.type, rigCache.getOrPut(key) { rigFor(a.kind, a.type) }) }
            if (!v.initialized) {
                v.pos = a.pos
                v.initialized = true
                if (a.kind == EntityKind.NPC) {
                    v.yaw = 0f
                    v.targetYaw = 0f
                }
            }
            val delta = a.pos - v.pos
            val speed = delta.length / max(dt, 1e-3f)
            v.moving = speed > 0.4
            if (v.moving) v.targetYaw = atan2(delta.x, delta.y).toFloat()
            a.facing?.let { if (!v.moving && it.length > 0.1) v.targetYaw = atan2(it.x, it.y).toFloat() }
            v.pos = a.pos
            v.flags = a.flags
            v.walkPhase += if (v.moving) dt * (6.0 + speed * 1.4) else 0.0
        }
        visuals.keys.retainAll(alive)
    }

    fun kill(id: Int) {
        val v = visuals[id] ?: return
        corpses += Corpse(v, 0.8f)
        val y = groundY(v.pos) + v.rig.height * 0.5f
        val bits = java.lang.Float.floatToRawIntBits(v.rig.parts.values.first().mesh.vertices[6])
        val color = Palette.argb(((bits and 0xFF) shl 16) or (bits and 0xFF00) or ((bits shr 16) and 0xFF))
        effects.spark(v.pos.x.toFloat(), y, v.pos.y.toFloat(), color, 18, speed = 2.5f, life = 0.8f, size = 0.08f)
    }

    private fun dayPalette(zone: Zone) = when (zone) {
        Zone.VILLAGE -> listOf(Vector3(0.42f, 0.42f, 0.44f), Vector3(0.78f, 0.72f, 0.6f), Vector3(0.62f, 0.76f, 0.92f), Vector3(24f, 58f, 0f))
        Zone.FOREST -> listOf(Vector3(0.34f, 0.4f, 0.38f), Vector3(0.68f, 0.66f, 0.54f), Vector3(0.5f, 0.64f, 0.66f), Vector3(18f, 46f, 0f))
        Zone.GRAVEYARD -> listOf(Vector3(0.45f, 0.47f, 0.5f), Vector3(0.62f, 0.64f, 0.68f), Vector3(0.58f, 0.6f, 0.63f), Vector3(10f, 34f, 0f))
        Zone.HOLLOW -> listOf(Vector3(0.32f, 0.24f, 0.4f), Vector3(0.5f, 0.34f, 0.62f), Vector3(0.28f, 0.17f, 0.34f), Vector3(10f, 32f, 0f))
    }

    private fun lerpZone(zone: Zone, dt: Float) {
        val night = when (zone) {
            Zone.VILLAGE -> listOf(Vector3(0.32f, 0.28f, 0.30f), Vector3(0.38f, 0.40f, 0.58f), Vector3(0.09f, 0.08f, 0.14f), Vector3(16f, 38f, 0f))
            Zone.FOREST -> listOf(Vector3(0.15f, 0.19f, 0.26f), Vector3(0.24f, 0.30f, 0.45f), Vector3(0.04f, 0.07f, 0.10f), Vector3(10f, 28f, 0f))
            Zone.GRAVEYARD -> listOf(Vector3(0.18f, 0.20f, 0.22f), Vector3(0.26f, 0.32f, 0.36f), Vector3(0.14f, 0.16f, 0.17f), Vector3(6f, 22f, 0f))
            Zone.HOLLOW -> listOf(Vector3(0.2f, 0.14f, 0.28f), Vector3(0.3f, 0.18f, 0.45f), Vector3(0.12f, 0.05f, 0.17f), Vector3(8f, 26f, 0f))
        }
        val day = dayPalette(zone)
        val (amb, sun, fog, range) = night.indices.map { Vector3(night[it]).lerp(day[it], daylight) }
        lighting.sunDir.set(-0.45f + 0.2f * daylight, -1f, -0.35f).nor()
        val k = 1f - exp(-dt * 1.5f)
        lighting.ambient.lerp(amb, k)
        lighting.sunColor.lerp(sun, k)
        lighting.fogColor.lerp(fog, k)
        lighting.fogNear += (range.x - lighting.fogNear) * k
        lighting.fogFar += (range.y - lighting.fogFar) * k
        zoneBlend = zone
    }

    private fun chunkKey(cx: Int, cy: Int) = cy * 1000 + cx

    private fun buildChunk(cx: Int, cy: Int): List<Mesh> {
        val parts = TerrainMesher.build(map, cx * CHUNK, cy * CHUNK, CHUNK, CHUNK, atlas) { b, tx, ty -> props(b, tx, ty) }
        return parts.mapNotNull { Gfx.upload(it) }
    }

    private fun props(b: MeshBuilder, tx: Int, ty: Int) {
        val prop = when (map[tx, ty]) {
            Tile.TREE -> if (map.zoneAt(tx, ty) == Zone.FOREST && (tx > 58 || (tx * 7 + ty * 3) % 5 == 0)) Prop.PINE else Prop.OAK
            Tile.DEAD_TREE -> Prop.DEAD_TREE
            Tile.ROCK -> Prop.ROCK
            Tile.LANTERN -> Prop.LANTERN
            Tile.GRAVE -> Prop.GRAVE
            Tile.FENCE -> Prop.FENCE
            else -> return
        }
        var model = Models.prop(prop, tx, ty)
        if (prop == Prop.FENCE && (map[tx, ty - 1] == Tile.FENCE || map[tx, ty + 1] == Tile.FENCE) && map[tx - 1, ty] != Tile.FENCE) model = rotateY(model)
        val y = map.height(tx, ty) * TerrainMesher.LEVEL
        VoxelMesher.append(b, model, 0.125f, model.sx / 2f, 0f, model.sz / 2f, tx + 0.5f, y, ty + 0.5f, atlas.white)
    }

    private fun rotateY(m: VoxelModel): VoxelModel {
        val r = VoxelModel(m.sz, m.sy, m.sx)
        for (y in 0 until m.sy) for (z in 0 until m.sz) for (x in 0 until m.sx) r[z, y, x] = m[x, y, z]
        return r
    }

    fun prepareChunks(budget: Int) {
        val cx0 = floor(focus.x / CHUNK).toInt()
        val cy0 = floor(focus.y / CHUNK).toInt()
        var built = 0
        val wanted = HashSet<Int>()
        val order = mutableListOf<Pair<Int, Int>>()
        for (dy in -3..2) for (dx in -3..3) order += (cx0 + dx) to (cy0 + dy)
        order.sortBy { (x, y) -> (x - cx0) * (x - cx0) + (y - cy0) * (y - cy0) }
        for ((cx, cy) in order) {
            if (cx < 0 || cy < 0 || cx * CHUNK >= map.width || cy * CHUNK >= map.height) continue
            val k = chunkKey(cx, cy)
            wanted += k
            if (k !in chunks && built < budget) {
                chunks[k] = buildChunk(cx, cy)
                built++
            }
        }
        val drop = chunks.keys.filter { it !in wanted && chunks.size > 60 }
        for (k in drop) chunks.remove(k)?.forEach { it.dispose() }
    }

    private fun meshesFor(rig: MeshRig, key: String): Map<Part, Mesh> = rigMeshes.getOrPut(key) {
        val u = (atlas.white.u1 + atlas.white.u2) / 2
        val w = (atlas.white.v1 + atlas.white.v2) / 2
        rig.parts.mapNotNull { (part, mp) ->
            val v = mp.mesh.vertices.copyOf()
            for (i in 0 until mp.mesh.vertexCount) {
                v[i * MeshData.STRIDE + 7] = u
                v[i * MeshData.STRIDE + 8] = w
            }
            Gfx.upload(MeshData(v, mp.mesh.indices))?.let { part to it }
        }.toMap()
    }

    private fun angleFor(part: Part, pose: Pose, kind: RigKind, time: Double): Float = when (part) {
        Part.LEG_L, Part.LEG_FL, Part.LEG_BR -> pose.legL
        Part.LEG_R, Part.LEG_FR, Part.LEG_BL -> pose.legR
        Part.ARM_L, Part.SHIELD -> if (kind == RigKind.WRAITH) pose.armR * 0.8 - 0.3 else pose.armL
        Part.ARM_R, Part.HELD -> if (kind == RigKind.WRAITH) pose.armR - 0.3 else pose.armR
        Part.CAPE -> pose.cape
        Part.TAIL -> -0.6 + sin(time * 9.0) * 0.25
        else -> 0.0
    }.toFloat()

    private fun drawVisual(v: Visual, dt: Float, alpha: Float, fallen: Float) {
        val meshes = meshesFor(v.rig, "${v.kind}:${v.type}")
        val pose = Animator.pose(v.walkPhase, v.moving, v.attack, v.time)
        val dead = v.flags and Flags.DEAD != 0
        val base = groundY(v.pos)
        val hover = when (v.rig.kind) {
            RigKind.WRAITH -> 0.35f + sin(v.time * 2.0).toFloat() * 0.15f
            else -> pose.bob.toFloat()
        }
        shader.setUniformf("u_flash", v.flash * 0.75f)
        val tintR = if (v.flags and Flags.POISONED != 0) 0.75f else 1f
        val tintB = if (v.flags and Flags.STUNNED != 0) 1.25f else 1f
        shader.setUniformf("u_tint", tintR, 1f, tintB, alpha)
        for ((part, mesh) in meshes) {
            val rp = v.rig.parts.getValue(part)
            world.idt().translate(v.pos.x.toFloat(), base + hover, v.pos.y.toFloat())
            world.rotateRad(Vector3.Y, v.yaw)
            if (dead || fallen > 0f) world.rotateRad(Vector3.X, -MathUtils.HALF_PI * (if (dead) 1f else fallen))
            if (v.rig.kind == RigKind.SLIME) {
                val sq = pose.squash.toFloat()
                world.scale(1f / sqrt(sq), sq, 1f / sqrt(sq))
            }
            world.translate(rp.offset.x, rp.offset.y, rp.offset.z)
            val a = angleFor(part, pose, v.rig.kind, v.time)
            if (a != 0f) world.rotateRad(Vector3.X, a)
            shader.setUniformMatrix("u_world", world)
            mesh.render(shader, GL20.GL_TRIANGLES)
        }
    }

    private fun lootMesh(item: ItemType?): Mesh? = lootMeshes.getOrPut(item?.name ?: "COIN") {
        val m = Models.loot(item)
        Gfx.upload(VoxelMesher.mesh(m, 1f, m.sx / 2f, 0f, m.sz / 2f, atlas.white))
    }

    fun render(dt: Float, target: Vec2, loot: List<emberwood.LootView>, overlay: (DynamicBatch) -> Unit = {}) {
        time += dt
        focus = target
        rig.follow(target, dt.toDouble())
        val p = rig.position + rig.shakeOffset
        val gy = groundY(target)
        camera.viewportWidth = Gdx.graphics.width.toFloat()
        camera.viewportHeight = Gdx.graphics.height.toFloat()
        camera.position.set(p.x.toFloat(), gy + 10.5f * zoom, p.y.toFloat() + 8.2f * zoom)
        camera.lookAt(p.x.toFloat(), gy + 0.5f, p.y.toFloat())
        camera.up.set(0f, 1f, 0f)
        camera.update()
        lerpZone(map.zoneAt(target), dt)
        prepareChunks(if (chunks.isEmpty()) 99 else 2)

        for (v in visuals.values) {
            v.time += dt
            v.flash = max(0f, v.flash - dt * 5f)
            if (v.attack > 0) {
                v.attack += dt
                if (v.attack > Animator.ATTACK_TIME) v.attack = 0.0
            }
            var d = v.targetYaw - v.yaw
            while (d > Math.PI) d -= (Math.PI * 2).toFloat()
            while (d < -Math.PI) d += (Math.PI * 2).toFloat()
            v.yaw += d * (1f - exp(-dt * 14f))
        }
        corpses.removeAll { it.life -= dt; it.visual.time += dt; it.life <= 0 }
        effects.update(dt)
        selectLights(target)

        Gdx.gl.glViewport(0, 0, Gdx.graphics.backBufferWidth, Gdx.graphics.backBufferHeight)
        Gdx.gl.glClearColor(lighting.fogColor.x, lighting.fogColor.y, lighting.fogColor.z, 1f)
        Gdx.gl.glClear(GL20.GL_COLOR_BUFFER_BIT or GL20.GL_DEPTH_BUFFER_BIT)
        glEnableDepth()
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glDisable(GL20.GL_BLEND)
        texture.bind(0)
        shader.bind()
        shader.setUniformi("u_texture", 0)
        shader.setUniformMatrix("u_projView", camera.combined)
        lighting.apply(shader, camera.position)
        shader.setUniformf("u_tint", 1f, 1f, 1f, 1f)
        shader.setUniformf("u_flash", 0f)
        shader.setUniformf("u_unlit", 0f)
        shader.setUniformMatrix("u_world", tmp.idt())
        for (list in chunks.values) for (m in list) m.render(shader, GL20.GL_TRIANGLES)

        for (l in loot) {
            val mesh = lootMesh(l.item) ?: continue
            val lp = Vec2(l.x, l.y)
            world.idt().translate(l.x.toFloat(), groundY(lp) + 0.25f + sin(time * 3 + l.id).toFloat() * 0.08f, l.y.toFloat())
            world.rotateRad(Vector3.Y, (time * 2 + l.id).toFloat())
            world.scale(0.06f, 0.06f, 0.06f)
            shader.setUniformMatrix("u_world", world)
            mesh.render(shader, GL20.GL_TRIANGLES)
        }
        for (v in visuals.values) drawVisual(v, dt, 1f, 0f)
        Gdx.gl.glEnable(GL20.GL_BLEND)
        Gdx.gl.glBlendFunc(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA)
        for (c in corpses) drawVisual(c.visual, dt, (c.life / 0.8f).coerceIn(0f, 1f), 1f - c.life / 0.8f)
        shader.setUniformf("u_tint", 1f, 1f, 1f, 1f)
        shader.setUniformf("u_flash", 0f)

        Gdx.gl.glDepthMask(false)
        Gdx.gl.glDisable(GL20.GL_CULL_FACE)
        shader.setUniformf("u_unlit", 1f)
        batch.begin()
        val shadow = Colors3.pack(Palette.argb(0x000000, 90))
        for (v in visuals.values) {
            val r = if (v.rig.kind == RigKind.WRAITH) 0.9f else if (v.rig.kind == RigKind.WOLF) 0.45f else 0.32f
            batch.disc(v.pos.x.toFloat(), groundY(v.pos) + 0.02f, v.pos.y.toFloat(), r * 1.1f, r * 0.9f, shadow)
        }
        for (l in loot) {
            val lp = Vec2(l.x, l.y)
            batch.flat(l.x.toFloat(), groundY(lp) + 0.03f, l.y.toFloat(), 0.22f + sin(time * 4 + l.id).toFloat() * 0.04f, Colors3.pack(Palette.argb(0xFFD34E, 70)))
        }
        overlay(batch)
        effects.draw(batch)
        batch.end(shader)
        Gdx.gl.glDepthMask(true)
        Gdx.gl.glDisable(GL20.GL_BLEND)
    }

    private fun selectLights(target: Vec2) {
        lighting.clearLights()
        val tx = target.x.toFloat()
        val tz = target.y.toFloat()
        val dim = 1f - daylight * 0.8f
        if (playerLight) lighting.addLight(tx, groundY(target) + 1.7f, tz + 0.3f, 0.95f * dim, 0.68f * dim, 0.40f * dim, 6.5f)
        class Candidate(val x: Float, val y: Float, val z: Float, val r: Float, val g: Float, val b: Float, val radius: Float) {
            val d = (x - tx) * (x - tx) + (z - tz) * (z - tz)
        }
        val list = ArrayList<Candidate>()
        val flicker = 0.92f + sin(time * 11).toFloat() * 0.04f + sin(time * 7.3).toFloat() * 0.04f
        for (l in lanterns) list += Candidate(l.x, l.y, l.z, 1.0f * flicker * dim, 0.68f * flicker * dim, 0.32f * flicker * dim, 7.5f)
        for (w in windows) list += Candidate(w.x, w.y, w.z, 0.8f * dim, 0.5f * dim, 0.22f * dim, 4.5f)
        for (f in effects.lights) {
            val k = f.life / f.maxLife
            list += Candidate(f.x, f.y, f.z, f.r * k, f.g * k, f.b * k, f.radius)
        }
        for (v in visuals.values) {
            if (v.id == localId) continue
            val y = groundY(v.pos) + 1.2f
            when (v.type) {
                "MYSTIC" -> list += Candidate(v.pos.x.toFloat(), y + 0.4f, v.pos.y.toFloat(), 0.9f, 0.85f, 0.5f, 4.5f)
                "NECROMANCER" -> list += Candidate(v.pos.x.toFloat(), y + 0.4f, v.pos.y.toFloat(), 0.3f, 0.9f, 0.45f, 4f)
                "HOLLOW_WRAITH" -> list += Candidate(v.pos.x.toFloat(), y + 1f, v.pos.y.toFloat(), 0.35f, 0.8f, 1.1f, 9f)
                "WICK" -> list += Candidate(v.pos.x.toFloat(), y + 0.3f, v.pos.y.toFloat(), 1f, 0.7f, 0.35f, 5f)
                else -> if (v.kind == EntityKind.PLAYER) list += Candidate(v.pos.x.toFloat(), y + 0.5f, v.pos.y.toFloat(), 0.7f, 0.5f, 0.3f, 4.5f)
            }
        }
        list.sortBy { it.d }
        for (c in list) if (c.d < 26f * 26f && !lighting.addLight(c.x, c.y, c.z, c.r, c.g, c.b, c.radius)) break
    }

    fun project(x: Float, y: Float, z: Float, out: Vector3): Boolean {
        out.set(x, y, z)
        camera.project(out)
        val toPoint = Vector3(x, y, z).sub(camera.position)
        return toPoint.dot(camera.direction) > 0
    }

    override fun dispose() {
        chunks.values.forEach { l -> l.forEach { it.dispose() } }
        rigMeshes.values.forEach { m -> m.values.forEach { it.dispose() } }
        lootMeshes.values.forEach { it?.dispose() }
        texture.dispose()
        shader.dispose()
        batch.dispose()
    }
}
