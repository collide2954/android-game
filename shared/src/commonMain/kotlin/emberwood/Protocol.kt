package emberwood

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
sealed class ClientMessage {
    @Serializable @SerialName("hello")
    data class Hello(val token: String? = null, val name: String? = null, val cls: CharacterClass? = null, val version: Int) : ClientMessage()

    @Serializable @SerialName("move")
    data class Move(val x: Double, val y: Double, val fx: Double, val fy: Double) : ClientMessage()

    @Serializable @SerialName("attack")
    data class Attack(val on: Boolean) : ClientMessage()

    @Serializable @SerialName("cast")
    data class Cast(val slot: Int) : ClientMessage()

    @Serializable @SerialName("potion")
    data object UsePotion : ClientMessage()

    @Serializable @SerialName("chat")
    data class Chat(val text: String) : ClientMessage()

    @Serializable @SerialName("talk")
    data class Talk(val npcId: Int) : ClientMessage()

    @Serializable @SerialName("accept")
    data class Accept(val quest: QuestType) : ClientMessage()

    @Serializable @SerialName("turnin")
    data class TurnIn(val quest: QuestType) : ClientMessage()

    @Serializable @SerialName("buy")
    data object BuyPotion : ClientMessage()

    @Serializable @SerialName("ping")
    data class Ping(val time: Long) : ClientMessage()
}

@Serializable
sealed class ServerMessage {
    @Serializable @SerialName("welcome")
    data class Welcome(val playerId: Int, val token: String, val seed: Long, val self: SelfState) : ServerMessage()

    @Serializable @SerialName("rejected")
    data class Rejected(val reason: String) : ServerMessage()

    @Serializable @SerialName("state")
    data class State(val snapshot: Snapshot, val self: SelfState) : ServerMessage()

    @Serializable @SerialName("events")
    data class Events(val events: List<WorldEvent>) : ServerMessage()

    @Serializable @SerialName("chat")
    data class ChatLine(val from: String, val text: String, val system: Boolean = false) : ServerMessage()

    @Serializable @SerialName("dialog")
    data class DialogOpen(val dialog: Dialog) : ServerMessage()

    @Serializable @SerialName("pong")
    data class Pong(val time: Long) : ServerMessage()
}

object Protocol {
    const val VERSION = 1

    val json = Json {
        classDiscriminator = "t"
        ignoreUnknownKeys = true
        encodeDefaults = false
    }

    fun encode(m: ClientMessage): String = json.encodeToString(ClientMessage.serializer(), m)
    fun encode(m: ServerMessage): String = json.encodeToString(ServerMessage.serializer(), m)
    fun decodeClient(text: String): ClientMessage = json.decodeFromString(ClientMessage.serializer(), text)
    fun decodeServer(text: String): ServerMessage = json.decodeFromString(ServerMessage.serializer(), text)
    fun decodeClientOrNull(text: String): ClientMessage? = runCatching { decodeClient(text) }.getOrNull()
    fun decodeServerOrNull(text: String): ServerMessage? = runCatching { decodeServer(text) }.getOrNull()
}
