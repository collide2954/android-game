package emberwood.client

import com.badlogic.gdx.ApplicationAdapter
import com.badlogic.gdx.Gdx
import emberwood.CharacterClass
import emberwood.EntityKind
import emberwood.MonsterType
import emberwood.NpcType
import emberwood.Vec2
import emberwood.WorldGen

class EmberwoodGame : ApplicationAdapter() {
    private lateinit var renderer: WorldRenderer
    private val screenshot = Screenshot.fromEnvironment()
    private val actors = mutableListOf<ActorState>()

    override fun create() {
        val world = WorldGen.generate()
        renderer = WorldRenderer(world.map)
        val center = world.playerSpawn
        var id = 1
        CharacterClass.entries.forEachIndexed { i, c -> actors += ActorState(id++, EntityKind.PLAYER, c.name, center + Vec2(-2.0 + i, 1.0), facing = Vec2(0.0, 1.0)) }
        world.npcs.forEach { actors += ActorState(id++, EntityKind.NPC, it.type.name, it.position, facing = Vec2(0.0, 1.0)) }
        MonsterType.entries.forEachIndexed { i, m -> actors += ActorState(id++, EntityKind.MONSTER, m.name, center + Vec2(-3.0 + i * 1.6, 3.4), facing = Vec2(0.0, 1.0)) }
        renderer.daylight = System.getenv("EMBERWOOD_DAY")?.toFloatOrNull() ?: 0f
        renderer.zoom = System.getenv("EMBERWOOD_ZOOM")?.toFloatOrNull() ?: 1f
        renderer.snap(System.getenv("EMBERWOOD_FOCUS")?.split(",")?.let { Vec2(it[0].toDouble(), it[1].toDouble()) } ?: (center + Vec2(0.0, 1.5)))
    }

    override fun render() {
        val dt = Gdx.graphics.deltaTime.coerceAtMost(0.05f)
        renderer.sync(actors, dt)
        renderer.render(dt, WorldGen.generate().playerSpawn.let { renderer.focus }, emptyList())
        screenshot.update(dt)
    }

    override fun dispose() = renderer.dispose()
}
