package emberwood

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class QuestTest {
    private val world = TestWorlds.world()

    private fun npc(type: NpcType) = world.npcs().first { it.type == type }.id

    @Test
    fun questChainIsWellFormed() {
        assertEquals(5, QuestType.entries.size)
        for (q in QuestType.entries) {
            assertTrue((q.killTarget == null) != (q.collectItem == null), "$q needs exactly one objective")
            q.prerequisite?.let { assertTrue(it.ordinal < q.ordinal) }
        }
        assertEquals(MonsterType.HOLLOW_WRAITH, QuestType.entries.last().killTarget)
    }

    @Test
    fun talkingRequiresBeingNearNpc() {
        val id = world.joinAs(CharacterClass.WARDEN)
        assertNotNull(world.talk(id, npc(NpcType.ELDER_MARA)))
        world.place(id, Vec2(20.5, 20.5))
        assertNull(world.talk(id, npc(NpcType.ELDER_MARA)))
    }

    @Test
    fun npcsOfferOnlyQuestsWithMetPrerequisites() {
        val id = world.joinAs(CharacterClass.WARDEN)
        val dialog = world.talk(id, npc(NpcType.ELDER_MARA))!!
        assertEquals(listOf(QuestType.SLIME_TROUBLE), dialog.offers)
        assertFalse(world.acceptQuest(id, QuestType.HOWLS_IN_THE_DARK))
    }

    @Test
    fun killQuestTracksProgressAndRewards() {
        val id = world.joinAs(CharacterClass.ROGUE)
        assertTrue(world.acceptQuest(id, QuestType.SLIME_TROUBLE))
        assertFalse(world.turnIn(id, QuestType.SLIME_TROUBLE))
        world.place(id, Vec2(15.5, 15.5))
        world.setAttacking(id, true)
        repeat(QuestType.SLIME_TROUBLE.needed) {
            world.spawnMonster(MonsterType.SLIME, Vec2(16.5, 15.5))
            world.step(4.0)
        }
        val progress = world.player(id)!!.record.quests.getValue(QuestType.SLIME_TROUBLE)
        assertEquals(QuestType.SLIME_TROUBLE.needed, progress.count)
        world.place(id, TestWorlds.spawn)
        val coins = world.player(id)!!.record.coins
        assertTrue(world.turnIn(id, QuestType.SLIME_TROUBLE))
        val record = world.player(id)!!.record
        assertEquals(QuestStatus.COMPLETED, record.quests.getValue(QuestType.SLIME_TROUBLE).status)
        assertEquals(coins + QuestType.SLIME_TROUBLE.rewardCoins, record.coins)
        assertTrue(QuestType.HOWLS_IN_THE_DARK in world.talk(id, npc(NpcType.ELDER_MARA))!!.offers)
    }

    @Test
    fun questItemsOnlyDropWhileQuestIsActive() {
        val id = world.joinAs(CharacterClass.ROGUE, level = 5)
        world.place(id, Vec2(15.5, 15.5))
        world.setAttacking(id, true)
        repeat(6) {
            world.spawnMonster(MonsterType.SLIME, Vec2(16.5, 15.5))
            world.step(3.0)
        }
        assertTrue(world.loot().none { it.item == ItemType.GLOWCAP })
        assertEquals(0, world.player(id)!!.record.items[ItemType.GLOWCAP] ?: 0)
        world.place(id, TestWorlds.spawn)
        assertTrue(world.acceptQuest(id, QuestType.LANTERN_OIL))
        world.place(id, Vec2(15.5, 15.5))
        repeat(20) {
            world.spawnMonster(MonsterType.SLIME, Vec2(16.5, 15.5))
            world.step(3.0)
        }
        assertEquals(QuestType.LANTERN_OIL.needed, world.player(id)!!.record.items[ItemType.GLOWCAP])
        world.place(id, TestWorlds.spawn)
        assertTrue(world.turnIn(id, QuestType.LANTERN_OIL))
        assertEquals(0, world.player(id)!!.record.items[ItemType.GLOWCAP] ?: 0)
    }

    @Test
    fun smithSellsPotions() {
        val id = world.join(CharacterRecord("Ash", CharacterClass.WARDEN, coins = 15, potions = 0))
        assertTrue(world.talk(id, npc(NpcType.BRAM))!!.shop)
        assertTrue(world.buyPotion(id))
        assertFalse(world.buyPotion(id))
        assertEquals(1, world.player(id)!!.record.potions)
        assertEquals(5, world.player(id)!!.record.coins)
    }

    @Test
    fun potionsHealAndAreConsumed() {
        val id = world.join(CharacterRecord("Ash", CharacterClass.WARDEN, potions = 1))
        world.place(id, Vec2(20.5, 20.5))
        world.damagePlayer(id, 60)
        val hurt = world.player(id)!!.hp
        assertTrue(world.usePotion(id))
        assertTrue(world.player(id)!!.hp > hurt)
        assertEquals(0, world.player(id)!!.record.potions)
        assertFalse(world.usePotion(id))
    }

    @Test
    fun betterGearAutoEquipsAndWorseIsSalvaged() {
        val id = world.join(CharacterRecord("Ash", CharacterClass.WARDEN, weapon = ItemType.WOLFBANE_EDGE))
        world.place(id, Vec2(20.5, 20.5))
        world.dropLoot(ItemType.WORN_BLADE, 0, Vec2(20.5, 20.5))
        world.step(0.1)
        assertEquals(ItemType.WOLFBANE_EDGE, world.player(id)!!.record.weapon)
        assertEquals(ItemType.WORN_BLADE.value, world.player(id)!!.record.coins)
        world.dropLoot(ItemType.BONE_PLATE, 0, Vec2(20.5, 20.5))
        world.step(0.1)
        assertEquals(ItemType.BONE_PLATE, world.player(id)!!.record.armor)
        assertEquals(world.player(id)!!.stats.maxHp, Stats.of(CharacterClass.WARDEN, 1, ItemType.WOLFBANE_EDGE, ItemType.BONE_PLATE).maxHp)
    }
}
