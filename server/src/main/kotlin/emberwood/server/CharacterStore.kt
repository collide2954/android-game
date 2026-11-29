package emberwood.server

import emberwood.CharacterRecord
import emberwood.Protocol
import java.sql.Connection
import java.sql.DriverManager

interface CharacterStore {
    fun load(tokenHash: String): CharacterRecord?
    fun create(tokenHash: String, record: CharacterRecord): Boolean
    fun save(tokenHash: String, record: CharacterRecord)
    fun nameTaken(name: String): Boolean
}

class InMemoryCharacterStore : CharacterStore {
    private val records = mutableMapOf<String, CharacterRecord>()

    @Synchronized
    override fun load(tokenHash: String) = records[tokenHash]

    @Synchronized
    override fun create(tokenHash: String, record: CharacterRecord): Boolean {
        if (nameTaken(record.name) || tokenHash in records) return false
        records[tokenHash] = record
        return true
    }

    @Synchronized
    override fun save(tokenHash: String, record: CharacterRecord) {
        records[tokenHash] = record
    }

    @Synchronized
    override fun nameTaken(name: String) = records.values.any { it.name.equals(name, ignoreCase = true) }
}

class SqliteCharacterStore(path: String) : CharacterStore, AutoCloseable {
    private val db: Connection = DriverManager.getConnection("jdbc:sqlite:$path")
    private val serializer = CharacterRecord.serializer()

    init {
        db.createStatement().use {
            it.executeUpdate(
                "CREATE TABLE IF NOT EXISTS characters (token_hash TEXT PRIMARY KEY, name TEXT NOT NULL UNIQUE COLLATE NOCASE, data TEXT NOT NULL, updated INTEGER NOT NULL)",
            )
        }
    }

    @Synchronized
    override fun load(tokenHash: String): CharacterRecord? =
        db.prepareStatement("SELECT data FROM characters WHERE token_hash = ?").use { st ->
            st.setString(1, tokenHash)
            st.executeQuery().use { rs -> if (rs.next()) Protocol.json.decodeFromString(serializer, rs.getString(1)) else null }
        }

    @Synchronized
    override fun create(tokenHash: String, record: CharacterRecord): Boolean {
        if (nameTaken(record.name)) return false
        return db.prepareStatement("INSERT OR IGNORE INTO characters (token_hash, name, data, updated) VALUES (?, ?, ?, ?)").use { st ->
            st.setString(1, tokenHash)
            st.setString(2, record.name)
            st.setString(3, Protocol.json.encodeToString(serializer, record))
            st.setLong(4, System.currentTimeMillis())
            st.executeUpdate() == 1
        }
    }

    @Synchronized
    override fun save(tokenHash: String, record: CharacterRecord) {
        db.prepareStatement("UPDATE characters SET data = ?, updated = ? WHERE token_hash = ?").use { st ->
            st.setString(1, Protocol.json.encodeToString(serializer, record))
            st.setLong(2, System.currentTimeMillis())
            st.setString(3, tokenHash)
            st.executeUpdate()
        }
    }

    @Synchronized
    override fun nameTaken(name: String): Boolean =
        db.prepareStatement("SELECT 1 FROM characters WHERE name = ? COLLATE NOCASE").use { st ->
            st.setString(1, name)
            st.executeQuery().use { it.next() }
        }

    override fun close() = db.close()
}
