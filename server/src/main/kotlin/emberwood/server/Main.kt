package emberwood.server

import emberwood.Protocol
import emberwood.World
import emberwood.WorldGen
import io.ktor.server.application.Application
import io.ktor.server.application.ApplicationStopping
import io.ktor.server.application.call
import io.ktor.server.application.install
import io.ktor.server.engine.embeddedServer
import io.ktor.server.netty.Netty
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.websocket.WebSockets
import io.ktor.server.websocket.pingPeriod
import io.ktor.server.websocket.timeout
import io.ktor.server.websocket.webSocket
import io.ktor.websocket.Frame
import io.ktor.websocket.close
import io.ktor.websocket.readText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.time.Duration

fun Application.emberwood(game: GameServer) {
    install(WebSockets) {
        pingPeriod = Duration.ofSeconds(15)
        timeout = Duration.ofSeconds(30)
        maxFrameSize = 64 * 1024
    }
    routing {
        get("/") { call.respondText("Emberwood server - ${game.onlineCount} online") }
        webSocket("/ws") {
            val outgoing = Channel<String>(capacity = 256)
            val conn = game.connect(
                send = { outgoing.trySend(Protocol.encode(it)) },
                close = { outgoing.close() },
            )
            val writer = launch {
                for (text in outgoing) send(Frame.Text(text))
                close()
            }
            try {
                for (frame in incoming) {
                    if (frame is Frame.Text) game.receiveText(conn, frame.readText())
                }
            } finally {
                game.disconnect(conn)
                outgoing.close()
                writer.cancel()
            }
        }
    }
}

fun main() {
    val port = System.getenv("PORT")?.toIntOrNull() ?: 8080
    val dbPath = System.getenv("EMBERWOOD_DB") ?: "emberwood.db"
    val store = SqliteCharacterStore(dbPath)
    val game = GameServer(store, World(WorldGen.generate(WorldGen.DEFAULT_SEED)))
    embeddedServer(Netty, port = port) {
        emberwood(game)
        launch(Dispatchers.Default) {
            var last = System.nanoTime()
            var accumulator = 0.0
            var sinceSave = 0.0
            while (isActive) {
                val now = System.nanoTime()
                accumulator += (now - last) / 1e9
                last = now
                while (accumulator >= World.TICK) {
                    game.tick()
                    accumulator -= World.TICK
                    sinceSave += World.TICK
                }
                if (sinceSave >= 30.0) {
                    game.saveAll()
                    sinceSave = 0.0
                }
                delay(5)
            }
        }
        environment.monitor.subscribe(ApplicationStopping) { game.saveAll() }
    }.start(wait = true)
}
