package emberwood

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ProtocolTest {
    @Test
    fun clientMessagesRoundTrip() {
        val messages = listOf(
            ClientMessage.Hello(token = null, name = "Ash", cls = CharacterClass.MYSTIC, version = Protocol.VERSION),
            ClientMessage.Move(1.5, 2.5, 1.0, 0.0),
            ClientMessage.Attack(true),
            ClientMessage.Cast(1),
            ClientMessage.UsePotion,
            ClientMessage.Chat("hello"),
            ClientMessage.Talk(3),
            ClientMessage.Accept(QuestType.SLIME_TROUBLE),
            ClientMessage.TurnIn(QuestType.SLIME_TROUBLE),
            ClientMessage.BuyPotion,
            ClientMessage.Ping(42),
        )
        for (m in messages) assertEquals(m, Protocol.decodeClient(Protocol.encode(m)))
    }

    @Test
    fun serverMessagesRoundTrip() {
        val world = TestWorlds.world()
        val id = world.joinAs(CharacterClass.RANGER)
        val self = world.selfState(id)!!
        val messages = listOf(
            ServerMessage.Welcome(id, "tok", 7L, self),
            ServerMessage.Rejected("nope"),
            ServerMessage.State(world.snapshot(id), self),
            ServerMessage.Events(listOf(WorldEvent.Hit(1, 2, 3, true, HitStyle.ARROW), WorldEvent.Notice(id, "hi"))),
            ServerMessage.ChatLine("Ash", "hey", system = false),
            ServerMessage.DialogOpen(world.talk(id, world.npcs().first().id)!!),
            ServerMessage.Pong(9),
        )
        for (m in messages) assertEquals(m, Protocol.decodeServer(Protocol.encode(m)))
    }

    @Test
    fun usesCompactTypeDiscriminator() {
        val text = Protocol.encode(ClientMessage.Cast(0))
        assertTrue(text.startsWith("{\"t\":\"cast\""), text)
    }

    @Test
    fun ignoresUnknownFields() {
        assertEquals(ClientMessage.Cast(1), Protocol.decodeClient("{\"t\":\"cast\",\"slot\":1,\"extra\":true}"))
    }

    @Test
    fun malformedInputDecodesToNull() {
        assertEquals(null, Protocol.decodeClientOrNull("{garbage"))
        assertEquals(null, Protocol.decodeClientOrNull("{\"t\":\"unknown\"}"))
    }
}
