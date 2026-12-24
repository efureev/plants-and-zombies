package dev.efureev.sproutsquad.content.plant

import dev.efureev.sproutsquad.registry.SquadEffects
import dev.efureev.sproutsquad.registry.SquadEntities
import joshxviii.plantz.PazConfig
import joshxviii.plantz.PazEffects
import joshxviii.plantz.PazEntities
import net.minecraft.core.BlockPos
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.level.block.Blocks
import kotlin.math.abs

/**
 * GameTests of the Eyeblossom Watcher (docs/en/characters/eyeblossom_watcher.md). Registered in SquadGameTests; they run
 * along +x in `gametest/lane`. The Watcher sleeps by day under the open sky, so the tests put a roof over it or [night] on.
 */
object EyeblossomWatcherGameTests {
    private const val LANE = 1

    fun stats(helper: GameTestHelper) {
        val watcher = helper.spawn(SquadEntities.EYEBLOSSOM_WATCHER.get(), at(0))
        helper.assertValueEqual(watcher.maxHealth, 16f, "health")
        helper.assertValueEqual(PazConfig.getSunCost(watcher.type), 5, "sun cost")
        helper.assertTrue(watcher.sleepsDuringDay() && !watcher.sleepsDuringNight(), "it is awake by day or sleeps at night")
        watcher.discard()
        helper.succeed()
    }

    /** At night a zombie in sight is marked and glows; one behind a wall and one too far away are not. */
    fun marksZombiesInSight(helper: GameTestHelper) = lane(helper, night = true) {
        val watcher = helper.spawn(SquadEntities.EYEBLOSSOM_WATCHER.get(), at(12))
        val near = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, at(6))
        val far = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, at(25))
        wall(helper, 15)
        val hidden = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, at(17))
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(spotted(near), "the zombie in sight is not marked") }
            .thenExecuteAfter(60) {
                helper.assertTrue(near.hasEffect(MobEffects.GLOWING), "the marked zombie does not glow")
                helper.assertTrue(!spotted(hidden), "the zombie behind the wall is marked")
                helper.assertTrue(!spotted(far), "the zombie 13 blocks away is marked")
                helper.assertTrue(spotted(near), "the mark wore off in the Watcher's sight")
                helper.assertTrue(near.health == near.maxHealth, "the Watcher hurts zombies")
                helper.assertTrue(!watcher.isAsleep, "the Watcher sleeps at night")
                clear(helper)
            }
            .thenSucceed()
    }

    /** The mark is what the plants behind it live on: every hit takes a fifth more, and no more once the mark is gone. */
    fun markedTakeAFifthMore(helper: GameTestHelper) {
        val zombie = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, at(0))
        fun hit(): Float {
            zombie.health = zombie.maxHealth
            zombie.damageCooldownTime = 0
            zombie.hurtServer(helper.level, helper.level.damageSources().magic(), 5f)
            return zombie.maxHealth - zombie.health
        }
        val plain = hit()
        zombie.addEffect(MobEffectInstance(SquadEffects.SPOTTED, 100))
        val marked = hit()
        zombie.removeEffect(SquadEffects.SPOTTED)
        val after = hit()
        helper.assertTrue(abs(marked - plain * 1.2f) < 0.01f, "a marked zombie takes $marked, a plain one $plain")
        helper.assertTrue(after == plain, "the bonus stays after the mark: $after")
        zombie.addEffect(MobEffectInstance(SquadEffects.SPOTTED, 100))
        zombie.kill(helper.level)
        helper.assertTrue(zombie.isDeadOrDying && zombie.health == 0f, "a marked zombie survives /kill: ${zombie.health}")
        zombie.discard()
        helper.succeed()
    }

    /** By day it sleeps with its eyes closed and marks nobody. */
    fun sleepsByDay(helper: GameTestHelper) = lane(helper, night = false) {
        val watcher = helper.spawn(SquadEntities.EYEBLOSSOM_WATCHER.get(), at(2))
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(watcher.isAsleep, "the Watcher does not sleep by day") }
            .thenExecute { helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, at(6)) }
            .thenExecuteAfter(80) {
                val zombies = helper.level.getEntitiesOfClass(LivingEntity::class.java, helper.bounds.inflate(4.0)) { it.type == PazEntities.BROWN_COAT }
                helper.assertTrue(zombies.size == 1, "${zombies.size} zombies")
                helper.assertTrue(zombies.none(::spotted), "a sleeping Watcher marked a zombie")
                clear(helper)
            }
            .thenSucceed()
    }

    /** Coffee keeps it watching by day. */
    fun coffeeOpensItsEyes(helper: GameTestHelper) = lane(helper, night = false) {
        val watcher = helper.spawn(SquadEntities.EYEBLOSSOM_WATCHER.get(), at(2))
        val zombie = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, at(6))
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(watcher.isAsleep, "the Watcher does not sleep by day") }
            .thenExecute { watcher.applyCoffeeBuff(1200) }
            .thenWaitUntil { helper.assertTrue(spotted(zombie), "a Watcher on coffee marks nobody") }
            .thenExecute { clear(helper) }
            .thenSucceed()
    }

    /** Those who fight for the plants are left in peace: hypnotized zombies, and the plants themselves. */
    fun sparesAllies(helper: GameTestHelper) = lane(helper, night = true) {
        helper.spawn(SquadEntities.EYEBLOSSOM_WATCHER.get(), at(2))
        val plant = helper.spawnWithNoFreeWill(PazEntities.WALL_NUT, at(4))
        val ally = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, at(6))
        ally.addEffect(MobEffectInstance(PazEffects.HYPNOTIZE, 1200))
        val cow = helper.spawnWithNoFreeWill(net.minecraft.world.entity.EntityTypes.COW, at(8))
        val zombie = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, at(10))
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(spotted(zombie), "the zombie is not marked") }
            .thenExecute {
                listOf(plant, ally, cow).forEach { helper.assertTrue(!spotted(it), "${it.type} is marked") }
                clear(helper)
            }
            .thenSucceed()
    }

    /** Planted under a ceiling one block up it does not choke, and it sees from there. */
    fun underLowCeiling(helper: GameTestHelper) = lane(helper, night = true) {
        for (x in 0..2) helper.setBlock(BlockPos(x, 2, LANE), Blocks.STONE)
        val watcher = helper.spawn(SquadEntities.EYEBLOSSOM_WATCHER.get(), at(1))
        // far enough for the ceiling's edge not to be between their eyes
        val zombie = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, at(9))
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(spotted(zombie), "it sees nobody from under the ceiling") }
            .thenExecuteAfter(40) {
                helper.assertTrue(watcher.health == watcher.maxHealth, "the ceiling chokes the Watcher")
                clear(helper)
            }
            .thenSucceed()
    }

    private fun spotted(entity: LivingEntity) = entity.hasEffect(SquadEffects.SPOTTED)

    private fun at(x: Int) = BlockPos(x, 1, LANE)

    private fun wall(helper: GameTestHelper, x: Int) {
        for (y in 1..4) for (z in 0..2) helper.setBlock(BlockPos(x, y, z), Blocks.STONE)
    }

    private fun lane(helper: GameTestHelper, night: Boolean, test: () -> Unit) {
        for (x in 0..25) for (z in 0..2) helper.setBlock(BlockPos(x, 0, z), Blocks.GRASS_BLOCK)
        helper.setTime(if (night) 18000 else 6000)
        test()
    }

    private fun clear(helper: GameTestHelper) {
        helper.setTime(6000)
        helper.killAllEntities()
    }
}
