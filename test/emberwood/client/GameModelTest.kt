package emberwood.client

import emberwood.CharacterClass
import emberwood.CharacterRecord
import emberwood.EntityKind
import emberwood.HitStyle
import emberwood.ServerMessage
import emberwood.Vec2
import emberwood.World
import emberwood.WorldEvent
import emberwood.WorldGen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GameModelTest {
    private val world = World(WorldGen.generate())
    private val me = world.join(CharacterRecord("Ash", CharacterClass.RANGER))
    private val model = GameModel()

    private fun welcome() = model.apply(ServerMessage.Welcome(me, "tok", WorldGen.DEFAULT_SEED, world.selfState(me)!!), 0.0)

    private fun state(now: Double) = model.apply(ServerMessage.State(world.snapshot(me), world.selfState(me)!!), now)

    @Test
    fun welcomeSetsIdentity() {
        welcome()
        assertEquals(me, model.playerId)
        assertEquals("Ash", model.self!!.name)
        assertEquals("tok", model.token)
    }

    @Test
    fun stateTracksEntitiesAndDropsVanishedOnes() {
        welcome()
        val other = world.join(CharacterRecord("Bree", CharacterClass.WARDEN))
        state(100.0)
        assertTrue(other in model.entities)
        assertEquals(EntityKind.PLAYER, model.entities.getValue(other).view.kind)
        world.leave(other)
        state(200.0)
        assertTrue(other !in model.entities)
    }

    @Test
    fun eventsBecomeEffects() {
        welcome()
        model.apply(ServerMessage.Events(listOf(WorldEvent.Hit(me, 99, 12, true, HitStyle.ARROW), WorldEvent.Notice(me, "Hello"))), 0.0)
        val effects = model.drainEffects()
        assertIs<Effect.Damage>(effects[0])
        assertEquals("Hello", (effects[1] as Effect.Toast).text)
        assertTrue(model.drainEffects().isEmpty())
    }

    @Test
    fun selfTeleportRequestsCorrection() {
        welcome()
        model.apply(ServerMessage.Events(listOf(WorldEvent.Teleport(me, 3.0, 4.0), WorldEvent.Teleport(12345, 1.0, 1.0))), 0.0)
        assertEquals(Vec2(3.0, 4.0), model.takeCorrection())
        assertNull(model.takeCorrection())
    }

    @Test
    fun chatHistoryIsBounded() {
        repeat(GameModel.CHAT_LIMIT + 10) { model.apply(ServerMessage.ChatLine("Ash", "line $it"), 0.0) }
        assertEquals(GameModel.CHAT_LIMIT, model.chat.size)
        assertEquals("line ${GameModel.CHAT_LIMIT + 9}", model.chat.last().text)
    }

    @Test
    fun rejectionIsSurfaced() {
        model.apply(ServerMessage.Rejected("That name is taken"), 0.0)
        assertEquals("That name is taken", model.rejection)
    }

    @Test
    fun findsNearbyNpc() {
        welcome()
        state(0.0)
        val npc = model.nearestNpc(world.player(me)!!.position, World.TALK_RANGE)
        assertTrue(npc != null)
    }
}
