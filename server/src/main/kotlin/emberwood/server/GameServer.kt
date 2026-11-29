package emberwood.server

import emberwood.CharacterRecord
import emberwood.ClientMessage
import emberwood.NameRules
import emberwood.Protocol
import emberwood.ServerMessage
import emberwood.Vec2
import emberwood.World
import emberwood.WorldGen

class Connection internal constructor(
    val id: Int,
    internal val send: (ServerMessage) -> Unit,
    internal val close: () -> Unit,
) {
    internal var playerId: Int? = null
    internal var tokenHash: String? = null
    internal var name: String = ""
}

class GameServer(
    private val store: CharacterStore,
    val world: World,
    private val seed: Long = WorldGen.DEFAULT_SEED,
    private val chat: ChatFilter = ChatFilter(),
) {
    private val lock = Any()
    private var nextConnection = 1
    private val online = LinkedHashMap<Int, Connection>()
    private var ticks = 0L

    val onlineCount: Int get() = synchronized(lock) { online.size }

    fun connect(send: (ServerMessage) -> Unit, close: () -> Unit = {}): Connection =
        synchronized(lock) { Connection(nextConnection++, send, close) }

    fun receiveText(conn: Connection, text: String) {
        Protocol.decodeClientOrNull(text)?.let { receive(conn, it) }
    }

    fun receive(conn: Connection, msg: ClientMessage) = synchronized(lock) {
        if (msg is ClientMessage.Hello) return@synchronized hello(conn, msg)
        val id = conn.playerId ?: return@synchronized
        when (msg) {
            is ClientMessage.Move -> world.submitMove(id, Vec2(msg.x, msg.y), Vec2(msg.fx, msg.fy))
            is ClientMessage.Attack -> world.setAttacking(id, msg.on)
            is ClientMessage.Cast -> world.cast(id, msg.slot)
            is ClientMessage.UsePotion -> world.usePotion(id)
            is ClientMessage.Chat -> chat.accept(conn.id, msg.text)?.let { broadcast(ServerMessage.ChatLine(conn.name, it)) }
            is ClientMessage.Talk -> world.talk(id, msg.npcId)?.let { conn.send(ServerMessage.DialogOpen(it)) }
            is ClientMessage.Accept -> if (world.acceptQuest(id, msg.quest)) refreshDialog(conn, msg.quest.giver)
            is ClientMessage.TurnIn -> if (world.turnIn(id, msg.quest)) refreshDialog(conn, msg.quest.giver)
            is ClientMessage.BuyPotion -> world.buyPotion(id)
            is ClientMessage.Ping -> conn.send(ServerMessage.Pong(msg.time))
            is ClientMessage.Hello -> Unit
        }
    }

    private fun refreshDialog(conn: Connection, npc: emberwood.NpcType) {
        val id = conn.playerId ?: return
        val n = world.npcs().firstOrNull { it.type == npc } ?: return
        world.talk(id, n.id)?.let { conn.send(ServerMessage.DialogOpen(it)) }
    }

    private fun reject(conn: Connection, reason: String) = conn.send(ServerMessage.Rejected(reason))

    private fun hello(conn: Connection, msg: ClientMessage.Hello) {
        if (conn.playerId != null) return
        if (msg.version != Protocol.VERSION) return reject(conn, "Please update Emberwood to keep playing")
        val token: String
        val record: CharacterRecord
        val given = msg.token
        if (given != null) {
            token = given
            record = store.load(Tokens.hash(token)) ?: return reject(conn, "Character not found")
        } else {
            val name = NameRules.normalize(msg.name ?: "")
            NameRules.problem(name)?.let { return reject(conn, it) }
            val cls = msg.cls ?: return reject(conn, "Choose a class")
            token = Tokens.generate()
            record = CharacterRecord(name, cls)
            if (!store.create(Tokens.hash(token), record)) return reject(conn, "That name is taken")
        }
        val hash = Tokens.hash(token)
        online.values.firstOrNull { it.tokenHash == hash }?.let { old ->
            reject(old, "Logged in elsewhere")
            leave(old)
            old.close()
        }
        val playerId = world.join(record)
        conn.playerId = playerId
        conn.tokenHash = hash
        conn.name = record.name
        online[conn.id] = conn
        conn.send(ServerMessage.Welcome(playerId, token, seed, world.selfState(playerId)!!))
        broadcast(ServerMessage.ChatLine("", "${record.name} has entered Emberwood.", system = true))
    }

    private fun leave(conn: Connection) {
        val id = conn.playerId ?: return
        val hash = conn.tokenHash ?: return
        store.save(hash, world.leave(id))
        online.remove(conn.id)
        chat.forget(conn.id)
        conn.playerId = null
    }

    fun disconnect(conn: Connection) = synchronized(lock) {
        val name = conn.name
        if (conn.playerId != null) {
            leave(conn)
            broadcast(ServerMessage.ChatLine("", "$name has left.", system = true))
        }
    }

    private fun broadcast(m: ServerMessage) {
        for (c in online.values) c.send(m)
    }

    fun tick() = synchronized(lock) {
        val events = world.tick(World.TICK)
        ticks++
        for (c in online.values) {
            val id = c.playerId ?: continue
            val mine = events.filter { it.privateTo == null || it.privateTo == id }
            if (mine.isNotEmpty()) c.send(ServerMessage.Events(mine))
            if (ticks % 2 == 0L) c.send(ServerMessage.State(world.snapshot(id), world.selfState(id)!!))
        }
    }

    fun saveAll() = synchronized(lock) {
        for (c in online.values) {
            val id = c.playerId ?: continue
            val hash = c.tokenHash ?: continue
            world.record(id)?.let { store.save(hash, it) }
        }
    }
}
