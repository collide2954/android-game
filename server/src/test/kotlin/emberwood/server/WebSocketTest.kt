package emberwood.server

import emberwood.CharacterClass
import emberwood.ClientMessage
import emberwood.Protocol
import emberwood.ServerMessage
import emberwood.World
import emberwood.WorldGen
import io.ktor.client.plugins.websocket.WebSockets
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.server.testing.testApplication
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlin.test.Test
import kotlin.test.assertIs
import kotlin.test.assertTrue

class WebSocketTest {
    @Test
    fun playerCanConnectOverWebSocket() = testApplication {
        val game = GameServer(InMemoryCharacterStore(), World(WorldGen.generate()))
        application { emberwood(game) }
        val client = createClient { install(WebSockets) }
        assertTrue(client.get("/").bodyAsText().contains("Emberwood"))
        client.webSocket("/ws") {
            send(Frame.Text(Protocol.encode(ClientMessage.Hello(null, "Ash", CharacterClass.RANGER, Protocol.VERSION))))
            var welcome: ServerMessage? = null
            while (welcome == null) {
                val frame = incoming.receive()
                if (frame is Frame.Text) welcome = Protocol.decodeServer(frame.readText()).takeIf { it is ServerMessage.Welcome }
            }
            assertIs<ServerMessage.Welcome>(welcome)
        }
    }
}
