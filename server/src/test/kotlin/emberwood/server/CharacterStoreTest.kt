package emberwood.server

import emberwood.CharacterClass
import emberwood.CharacterRecord
import emberwood.ItemType
import emberwood.QuestState
import emberwood.QuestStatus
import emberwood.QuestType
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

abstract class CharacterStoreContract {
    abstract val store: CharacterStore

    private val record = CharacterRecord(
        "Ash", CharacterClass.ROGUE, level = 4, xp = 12, coins = 30, weapon = ItemType.WOLFBANE_EDGE,
        quests = mapOf(QuestType.SLIME_TROUBLE to QuestState(QuestStatus.COMPLETED, 6)), items = mapOf(ItemType.GLOWCAP to 2), x = 3.5, y = 4.5,
    )

    @Test
    fun createsAndLoadsCharacters() {
        assertTrue(store.create("h1", record))
        assertEquals(record, store.load("h1"))
        assertNull(store.load("missing"))
    }

    @Test
    fun namesAreUniqueIgnoringCase() {
        assertTrue(store.create("h1", record))
        assertFalse(store.create("h2", record.copy(name = "ASH")))
        assertTrue(store.nameTaken("ash"))
        assertFalse(store.nameTaken("Bree"))
    }

    @Test
    fun savesProgress() {
        store.create("h1", record)
        store.save("h1", record.copy(level = 9, coins = 99))
        assertEquals(9, store.load("h1")!!.level)
        assertEquals(99, store.load("h1")!!.coins)
    }
}

class InMemoryCharacterStoreTest : CharacterStoreContract() {
    override val store = InMemoryCharacterStore()
}

class SqliteCharacterStoreTest : CharacterStoreContract() {
    private val dir = Files.createTempDirectory("emberwood")
    override val store = SqliteCharacterStore(dir.resolve("test.db").toString())

    @AfterTest
    fun cleanup() {
        store.close()
        dir.toFile().deleteRecursively()
    }

    @Test
    fun survivesReopening() {
        val path = dir.resolve("reopen.db").toString()
        SqliteCharacterStore(path).use { it.create("h9", CharacterRecord("Bree", CharacterClass.WARDEN)) }
        SqliteCharacterStore(path).use { assertEquals("Bree", it.load("h9")!!.name) }
    }
}
