package emberwood.client

import emberwood.CharacterClass
import emberwood.MonsterType
import emberwood.NpcType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class ModelsTest {
    @Test
    fun everyHumanoidHasAllLimbs() {
        for (cls in CharacterClass.entries) {
            val rig = Models.hero(cls)
            for (part in listOf(Part.HEAD, Part.TORSO, Part.ARM_L, Part.ARM_R)) assertTrue(part in rig.parts, "$cls missing $part")
            assertTrue(rig.parts.values.all { it.model.count() > 0 })
        }
        for (npc in NpcType.entries) assertTrue(Part.HEAD in Models.npc(npc).parts)
    }

    @Test
    fun robedClassesWearSkirtsInsteadOfLegs() {
        assertTrue(Part.SKIRT in Models.hero(CharacterClass.MYSTIC).parts)
        assertTrue(Part.LEG_L in Models.hero(CharacterClass.WARDEN).parts)
    }

    @Test
    fun classesLookDistinct() {
        val heads = CharacterClass.entries.map { Models.hero(it).parts.getValue(Part.HEAD).model.colors.toList() }.toSet()
        assertEquals(CharacterClass.entries.size, heads.size)
    }

    @Test
    fun everyMonsterHasABodyAndTheBossIsHuge() {
        for (m in MonsterType.entries) assertTrue(Models.monster(m).parts.isNotEmpty(), "$m")
        assertTrue(Models.monster(MonsterType.HOLLOW_WRAITH).scale > Models.monster(MonsterType.WOLF).scale)
        assertTrue(Part.LEG_FL in Models.monster(MonsterType.WOLF).parts)
    }

    @Test
    fun propsAreGenerated() {
        for (p in Prop.entries) assertTrue(Models.prop(p, 3, 4).count() > 0, "$p")
        assertNotEquals(Models.prop(Prop.OAK, 1, 1).colors.toList(), Models.prop(Prop.OAK, 7, 9).colors.toList())
    }

    @Test
    fun walkCycleSwingsLimbsOppositely() {
        val pose = Animator.pose(walkPhase = Math.PI / 2, moving = true, attack = 0.0, time = 0.0)
        assertTrue(pose.legL > 0 && pose.legR < 0)
        assertTrue(pose.armL < 0 && pose.armR > 0)
        val idle = Animator.pose(0.0, moving = false, attack = 0.0, time = 0.0)
        assertEquals(0.0, idle.legL)
    }

    @Test
    fun attackRaisesWeaponArm() {
        val pose = Animator.pose(0.0, moving = false, attack = 0.3, time = 0.0)
        assertTrue(pose.armR < -0.5)
    }
}
