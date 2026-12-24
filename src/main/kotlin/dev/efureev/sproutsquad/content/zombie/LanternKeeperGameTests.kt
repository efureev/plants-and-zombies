package dev.efureev.sproutsquad.content.zombie

import dev.efureev.sproutsquad.registry.SquadEntities
import joshxviii.plantz.PazEffects
import joshxviii.plantz.PazEntities
import joshxviii.plantz.raid.CompletedWave
import joshxviii.plantz.raid.WaveType
import joshxviii.plantz.raid.ZombieRaid
import net.minecraft.core.BlockPos
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.util.ProblemReporter
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EntitySpawnRequest
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.storage.TagValueInput
import net.minecraft.world.level.storage.TagValueOutput

/** GameTests of the Lantern Keeper (docs/en/characters/lantern_keeper.md). Registered in SquadGameTests. */
object LanternKeeperGameTests {
    private const val LANE = 1

    /** While the lantern burns, zombies near it are faster: not far ones, not the Keeper, not those who fight for the plants. */
    fun speedsUpNeighbours(helper: GameTestHelper) = lane(helper) {
        val keeper = helper.spawnWithNoFreeWill(SquadEntities.LANTERN_KEEPER.get(), at(5))
        val near = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, at(9))
        val vanilla = helper.spawnWithNoFreeWill(EntityTypes.HUSK, at(2))
        val far = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, at(20))
        val turned = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, at(7))
        turned.addEffect(MobEffectInstance(PazEffects.HYPNOTIZE, 1200))
        val cow = helper.spawnWithNoFreeWill(EntityTypes.COW, at(4))
        val before = listOf<LivingEntity>(near, vanilla, far, turned, cow, keeper).associateWith(::speed)
        fun faster(mob: LivingEntity) = speed(mob) > before.getValue(mob) * 1.2
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(faster(near) && faster(vanilla), "the zombies by the lantern are not faster") }
            .thenExecuteAfter(40) {
                helper.assertTrue(faster(near), "the zombie by the lantern slowed down again")
                helper.assertTrue(listOf(far, turned, cow, keeper).none(::faster), "the lantern speeds up somebody it should not")
                keeper.discard()
            }
            .thenWaitUntil { helper.assertTrue(!faster(near) && !faster(vanilla), "they are still fast without the Keeper") }
            .thenExecute { clear(helper) }
            .thenSucceed()
    }

    /** Four hits knock the lantern out; then the Keeper is slow, does not see far, and the others slow down. */
    fun losesTheLantern(helper: GameTestHelper) = lane(helper) {
        val keeper = helper.spawnWithNoFreeWill(SquadEntities.LANTERN_KEEPER.get(), at(5))
        val near = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, at(8))
        val plant = helper.spawnWithNoFreeWill(PazEntities.BONK_CHOY, at(3))
        val speed = speed(keeper)
        val sight = keeper.getAttributeValue(Attributes.FOLLOW_RANGE)
        val plain = speed(near)
        fun hit() {
            keeper.damageCooldownTime = 0
            keeper.hurtServer(helper.level, helper.level.damageSources().mobAttack(plant), 1f)
        }
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(speed(near) > plain, "the zombie by the lantern is not faster") }
            .thenExecute {
                repeat(LanternKeeper.HITS_TO_LOSE_LANTERN - 1) { hit() }
                keeper.damageCooldownTime = 0
                keeper.hurtServer(helper.level, helper.level.damageSources().onFire(), 1f)
                helper.assertTrue(keeper.hasLantern, "it lost the lantern too early, or to a fire")
                hit()
                helper.assertTrue(!keeper.hasLantern, "four hits did not knock the lantern out")
                keeper.target = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, at(20))
            }
            .thenExecuteAfter(5) {
                helper.assertTrue(speed(keeper) < speed * 0.6, "without the lantern its speed is ${speed(keeper)}, was $speed")
                helper.assertTrue(keeper.getAttributeValue(Attributes.FOLLOW_RANGE) < 10 && sight > 20, "it sees ${keeper.getAttributeValue(Attributes.FOLLOW_RANGE)} blocks far, saw $sight")
            }
            .thenWaitUntil { helper.assertTrue(speed(near) <= plain, "the zombie is still fast without the lantern") }
            .thenExecute { clear(helper) }
            .thenSucceed()
    }

    /** In the dark it forgets whom it was after, unless it stands right in front of it. */
    fun lostWithoutLantern(helper: GameTestHelper) = lane(helper) {
        val keeper = helper.spawn(SquadEntities.LANTERN_KEEPER.get(), at(2))
        val villager = helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, at(22))
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(keeper.target == villager, "with the lantern it does not see the villager") }
            .thenExecute { keeper.loseLantern(helper.level) }
            .thenExecuteAfter(20) { helper.assertTrue(keeper.target == null, "without the lantern it still goes for a villager ${keeper.distanceTo(villager)} blocks away") }
            .thenExecute { villager.discard(); helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, helper.relativePos(keeper.blockPosition()).east(3).atY(1)) }
            .thenWaitUntil { helper.assertTrue(keeper.target != null, "it does not notice a villager right in front of it") }
            .thenExecute { clear(helper) }
            .thenSucceed()
    }

    /** What happened to the lantern is saved: the hits it took and that it is gone. */
    fun lanternIsSaved(helper: GameTestHelper) {
        fun reloaded(keeper: LanternKeeper): LanternKeeper {
            val output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.level.registryAccess())
            keeper.save(output)
            return EntityType.create(TagValueInput.create(ProblemReporter.DISCARDING, helper.level.registryAccess(), output.buildResult()),
                helper.level, EntitySpawnRequest(EntitySpawnReason.LOAD, false)).orElseThrow() as LanternKeeper
        }
        val keeper = helper.spawnWithNoFreeWill(SquadEntities.LANTERN_KEEPER.get(), BlockPos(3, 1, 3))
        val plant = helper.spawnWithNoFreeWill(PazEntities.BONK_CHOY, BlockPos(2, 1, 3))
        fun hit(target: LanternKeeper) {
            target.damageCooldownTime = 0
            target.hurtServer(helper.level, helper.level.damageSources().mobAttack(plant), 1f)
        }
        repeat(LanternKeeper.HITS_TO_LOSE_LANTERN - 1) { hit(keeper) }
        val later = reloaded(keeper)
        helper.assertTrue(later.hasLantern, "the lantern is gone after a reload")
        hit(later)
        helper.assertTrue(!later.hasLantern, "a reload forgets the hits the lantern took")
        helper.assertTrue(!reloaded(later).hasLantern, "a lost lantern is back after a reload")
        clear(helper)
        helper.succeed()
    }

    /** Raids bring one from the fourth wave on, and never a crowd of them. */
    fun raidsFromTheFourthWave(helper: GameTestHelper) {
        fun keepers(wave: Int): List<Int> {
            val raid = ZombieRaid(helper.absolutePos(BlockPos.ZERO), numWaves = 20, waves = MutableList(wave) { CompletedWave(WaveType.DEFAULT) })
            helper.assertValueEqual(raid.currentWaveNumber(), wave, "wave number")
            return List(30) { WaveType.DEFAULT.spawnEntries(raid, false).filter { it.entityType == SquadEntities.LANTERN_KEEPER.get() }.sumOf { it.count } }
        }
        (1..3).forEach { wave -> helper.assertTrue(keepers(wave).all { it == 0 }, "a Lantern Keeper in wave $wave") }
        (4..20).forEach { wave -> helper.assertTrue(keepers(wave).all { it in 1..2 }, "wave $wave brings ${keepers(wave)}") }
        helper.succeed()
    }

    private fun speed(mob: LivingEntity) = mob.getAttributeValue(Attributes.MOVEMENT_SPEED)

    private fun at(x: Int) = BlockPos(x, 1, LANE)

    private fun lane(helper: GameTestHelper, test: () -> Unit) {
        for (x in 0..25) for (z in 0..2) helper.setBlock(BlockPos(x, 0, z), Blocks.GRASS_BLOCK)
        test()
    }

    private fun clear(helper: GameTestHelper) = helper.killAllEntities()
}
