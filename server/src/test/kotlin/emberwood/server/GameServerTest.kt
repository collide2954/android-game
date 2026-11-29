package emberwood.server

import emberwood.CharacterClass
import emberwood.ClientMessage
import emberwood.EntityKind
import emberwood.NpcType
import emberwood.Protocol
import emberwood.ServerMessage
import emberwood.Vec2
import emberwood.World
import emberwood.WorldGen
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertTrue

class GameServerTest {
    private val store = InMemoryCharacterStore()
    private val server = GameServer(store, World(WorldGen.generate()))

    private class Client(server: GameServer) {
        val inbox = mutableListOf<ServerMessage>()
        var closed = false
        val conn = server.connect(send = { inbox += it }, close = { closed = true })
        inline fun <reified T : ServerMessage> last(): T = inbox.filterIsInstance<T>().last()
    }

    private fun newPlayer(name: String = "Ash", cls: CharacterClass = CharacterClass.WARDEN): Client {
        val c = Client(server)
        server.receive(c.conn, ClientMessage.Hello(null, name, cls, Protocol.VERSION))
        return c
    }

    @Test
    fun newPlayerGetsWelcomeAndToken() {
        val c = newPlayer()
        val welcome = c.last<ServerMessage.Welcome>()
        assertEquals(64, welcome.token.length)
        assertEquals(WorldGen.DEFAULT_SEED, welcome.seed)
        assertEquals("Ash", welcome.self.name)
        assertEquals(1, server.onlineCount)
    }

    @Test
    fun rejectsBadNamesTakenNamesAndOldClients() {
        assertEquals("Name must be 3-16 characters", newPlayer("A").last<ServerMessage.Rejected>().reason)
        newPlayer("Ash")
        assertEquals("That name is taken", newPlayer("ash").last<ServerMessage.Rejected>().reason)
        val old = Client(server)
        server.receive(old.conn, ClientMessage.Hello(null, "Bree", CharacterClass.RANGER, Protocol.VERSION - 1))
        assertTrue(old.last<ServerMessage.Rejected>().reason.contains("update", ignoreCase = true))
    }

    @Test
    fun returningPlayerResumesCharacter() {
        val first = newPlayer("Ash", CharacterClass.NECROMANCER)
        val token = first.last<ServerMessage.Welcome>().token
        server.disconnect(first.conn)
        assertEquals(0, server.onlineCount)
        val again = Client(server)
        server.receive(again.conn, ClientMessage.Hello(token, null, null, Protocol.VERSION))
        val welcome = again.last<ServerMessage.Welcome>()
        assertEquals("Ash", welcome.self.name)
        assertEquals(CharacterClass.NECROMANCER, welcome.self.cls)
    }

    @Test
    fun unknownTokenIsRejected() {
        val c = Client(server)
        server.receive(c.conn, ClientMessage.Hello("bogus", null, null, Protocol.VERSION))
        assertIs<ServerMessage.Rejected>(c.inbox.last())
    }

    @Test
    fun loggingInTwiceKicksOlderSession() {
        val first = newPlayer()
        val token = first.last<ServerMessage.Welcome>().token
        val second = Client(server)
        server.receive(second.conn, ClientMessage.Hello(token, null, null, Protocol.VERSION))
        assertTrue(first.closed)
        assertTrue(second.inbox.any { it is ServerMessage.Welcome })
        assertEquals(1, server.onlineCount)
    }

    @Test
    fun ignoresActionsBeforeHello() {
        val c = Client(server)
        server.receive(c.conn, ClientMessage.Chat("hi"))
        server.receive(c.conn, ClientMessage.Cast(0))
        assertTrue(c.inbox.isEmpty())
    }

    @Test
    fun ticksBroadcastWorldState() {
        val a = newPlayer("Ash")
        newPlayer("Bree")
        repeat(4) { server.tick() }
        val state = a.last<ServerMessage.State>()
        assertEquals(2, state.snapshot.entities.count { it.kind == EntityKind.PLAYER })
        assertEquals("Ash", state.self.name)
    }

    @Test
    fun chatIsSanitizedAndBroadcast() {
        val a = newPlayer("Ash")
        val b = newPlayer("Bree")
        server.receive(a.conn, ClientMessage.Chat("  hello lanterns  "))
        val line = b.inbox.filterIsInstance<ServerMessage.ChatLine>().last()
        assertEquals("Ash", line.from)
        assertEquals("hello lanterns", line.text)
    }

    @Test
    fun announcesArrivals() {
        val a = newPlayer("Ash")
        newPlayer("Bree")
        assertTrue(a.inbox.filterIsInstance<ServerMessage.ChatLine>().any { it.system && it.text.contains("Bree") })
    }

    @Test
    fun disconnectSavesProgress() {
        val c = newPlayer("Ash")
        val token = c.last<ServerMessage.Welcome>().token
        val id = c.last<ServerMessage.Welcome>().playerId
        server.world.grantXp(id, 5)
        server.disconnect(c.conn)
        assertEquals(5, store.load(Tokens.hash(token))!!.xp)
    }

    @Test
    fun talkingToNpcOpensDialog() {
        val c = newPlayer("Ash")
        val mara = server.world.npcs().first { it.type == NpcType.ELDER_MARA }
        server.world.place(c.last<ServerMessage.Welcome>().playerId, mara.position + Vec2(0.0, 1.0))
        server.receive(c.conn, ClientMessage.Talk(mara.id))
        assertEquals(NpcType.ELDER_MARA, c.last<ServerMessage.DialogOpen>().dialog.npc)
    }

    @Test
    fun answersPings() {
        val c = newPlayer()
        server.receive(c.conn, ClientMessage.Ping(123))
        assertEquals(123, c.last<ServerMessage.Pong>().time)
    }

    @Test
    fun privateEventsOnlyReachTheirOwner() {
        val a = newPlayer("Ash")
        val b = newPlayer("Bree")
        val aId = a.last<ServerMessage.Welcome>().playerId
        server.world.grantXp(aId, 10_000)
        server.tick()
        val aEvents = a.inbox.filterIsInstance<ServerMessage.Events>().flatMap { it.events }
        val bEvents = b.inbox.filterIsInstance<ServerMessage.Events>().flatMap { it.events }
        assertTrue(aEvents.any { it.privateTo == aId })
        assertTrue(bEvents.none { it.privateTo == aId })
    }
}
