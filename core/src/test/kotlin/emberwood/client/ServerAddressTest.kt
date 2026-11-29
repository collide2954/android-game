package emberwood.client

import kotlin.test.Test
import kotlin.test.assertEquals

class ServerAddressTest {
    @Test
    fun emptyUsesEmulatorDefault() = assertEquals(ServerAddress.DEFAULT, ServerAddress.normalize("  "))

    @Test
    fun bareHostGetsSchemePortAndPath() = assertEquals("ws://192.168.1.20:8080/ws", ServerAddress.normalize("192.168.1.20"))

    @Test
    fun keepsExplicitPort() = assertEquals("ws://example.com:9000/ws", ServerAddress.normalize("example.com:9000"))

    @Test
    fun httpBecomesWebSocket() {
        assertEquals("ws://example.com:8080/ws", ServerAddress.normalize("http://example.com"))
        assertEquals("wss://example.com/ws", ServerAddress.normalize("https://example.com"))
    }

    @Test
    fun leavesCompleteUrlsAlone() = assertEquals("wss://play.example.com/ws", ServerAddress.normalize("wss://play.example.com/ws"))

    @Test
    fun displayFormIsShort() = assertEquals("example.com:9000", ServerAddress.display("ws://example.com:9000/ws"))
}
