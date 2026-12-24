package dev.efureev.sproutsquad.content.zombie

import dev.efureev.sproutsquad.fixes.finishLight
import dev.efureev.sproutsquad.registry.SquadEffects
import dev.efureev.sproutsquad.registry.SquadEntities
import joshxviii.plantz.PazEffects
import joshxviii.plantz.PazEntities
import net.minecraft.core.BlockPos
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.util.ProblemReporter
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EntitySpawnRequest
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.SpawnPlacements
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.storage.TagValueInput
import net.minecraft.world.level.storage.TagValueOutput

/** GameTests of the Bedsheet Ghost (docs/en/characters/bedsheet_ghost.md). Registered in SquadGameTests. */
object BedsheetGhostGameTests {
    private const val LANE = 1

    /** The first hit goes through it and leaves a hole in the sheet; the next one hurts. */
    fun firstHitGoesThrough(helper: GameTestHelper) {
        val ghost = helper.spawnWithNoFreeWill(SquadEntities.BEDSHEET_GHOST.get(), BlockPos(3, 1, 3))
        val plant = helper.spawnWithNoFreeWill(PazEntities.BONK_CHOY, BlockPos(2, 1, 3))
        fun hit(): Boolean {
            ghost.damageCooldownTime = 0
            return ghost.hurtServer(helper.level, helper.level.damageSources().mobAttack(plant), 3f)
        }
        helper.assertTrue(!hit() && ghost.health == ghost.maxHealth, "the first hit hurts it: ${ghost.health}")
        helper.assertTrue(!ghost.sheetWhole, "the first hit left no hole in the sheet")
        helper.assertTrue(hit() && ghost.health == ghost.maxHealth - 3f, "the second hit goes through too: ${ghost.health}")
        clear(helper)
        helper.succeed()
    }

    /** Fire, falls and the like are nobody's hits: they hurt at once and leave the sheet whole. `/kill` kills. */
    fun mishapsHurtAtOnce(helper: GameTestHelper) {
        val ghost = helper.spawnWithNoFreeWill(SquadEntities.BEDSHEET_GHOST.get(), BlockPos(3, 1, 3))
        ghost.hurtServer(helper.level, helper.level.damageSources().onFire(), 2f)
        helper.assertTrue(ghost.health < ghost.maxHealth && ghost.sheetWhole, "fire goes through the sheet: ${ghost.health}, whole ${ghost.sheetWhole}")
        ghost.kill(helper.level)
        helper.assertTrue(ghost.isDeadOrDying, "it survives /kill")
        clear(helper)
        helper.succeed()
    }

    /** The pea that goes through it flies on and hits whoever walks behind; the next one hits the ghost. */
    fun peaFliesOn(helper: GameTestHelper) = lane(helper) {
        helper.spawn(PazEntities.PEA_SHOOTER, at(1))
        val ghost = helper.spawnWithNoFreeWill(SquadEntities.BEDSHEET_GHOST.get(), at(5))
        val behind = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, at(8))
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(behind.health < behind.maxHealth, "no pea got through the ghost") }
            .thenExecute { helper.assertTrue(ghost.health == ghost.maxHealth && !ghost.sheetWhole, "the pea hurt the ghost on its way: ${ghost.health}, whole ${ghost.sheetWhole}, at ${helper.relativeVec(ghost.position())}, behind ${behind.health}/${behind.maxHealth} at ${helper.relativeVec(behind.position())} by ${behind.lastDamageSource} ${behind.lastDamageSource?.directEntity}") }
            .thenWaitUntil { helper.assertTrue(ghost.health < ghost.maxHealth, "later peas go through it too") }
            .thenExecute { clear(helper) }
            .thenSucceed()
    }

    /** A row of Wall-nuts does not stop it, and it leaves them alone. */
    fun walksThroughPlants(helper: GameTestHelper) = lane(helper) {
        val nuts = (0..2).map { helper.spawn(PazEntities.WALL_NUT, BlockPos(9, 1, it)) }
        val ghost = helper.spawn(SquadEntities.BEDSHEET_GHOST.get(), at(3))
        helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, at(20))
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(x(helper, ghost) > 11, "the ghost is at ${x(helper, ghost)}, the Wall-nuts at 9.5") }
            .thenExecute {
                helper.assertTrue(nuts.all { it.health == it.maxHealth }, "it bit the Wall-nuts")
                clear(helper)
            }
            .thenSucceed()
    }

    /** In the sight of an Eyeblossom Watcher it is a zombie like any other: hits land, Wall-nuts stop it and it bites them. */
    fun spottedIsOrdinary(helper: GameTestHelper) = lane(helper) {
        val nuts = (0..2).map { helper.spawn(PazEntities.WALL_NUT, BlockPos(9, 1, it)) }
        val ghost = helper.spawn(SquadEntities.BEDSHEET_GHOST.get(), at(5))
        ghost.addEffect(MobEffectInstance(SquadEffects.SPOTTED, 6000))
        ghost.hurtServer(helper.level, helper.level.damageSources().mobAttack(nuts[1]), 2f)
        helper.assertTrue(ghost.health < ghost.maxHealth, "the first hit goes through a spotted ghost")
        helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, at(20))
        helper.startSequence()
            .thenWaitUntil {
                helper.assertTrue(x(helper, ghost) < 9.5, "a spotted ghost got through the Wall-nuts: ${x(helper, ghost)}")
                helper.assertTrue(nuts.any { it.health < it.maxHealth }, "a spotted ghost does not bite the Wall-nuts in its way")
            }
            .thenExecute { clear(helper) }
            .thenSucceed()
    }

    /** It does not go for plants, not even with nobody else around; for villagers and players it does. */
    fun leavesPlantsAlone(helper: GameTestHelper) = lane(helper) {
        val flower = helper.spawn(PazEntities.SUNFLOWER, at(6))
        val ghost = helper.spawn(SquadEntities.BEDSHEET_GHOST.get(), at(3))
        helper.startSequence()
            .thenExecuteFor(100) { helper.assertTrue(ghost.target == null && flower.health == flower.maxHealth, "it goes for the Sunflower") }
            .thenExecute { helper.spawnWithNoFreeWill(EntityTypes.VILLAGER, at(12)) }
            .thenWaitUntil { helper.assertTrue(ghost.target?.type == EntityTypes.VILLAGER, "it does not go for the villager") }
            .thenExecute { clear(helper) }
            .thenSucceed()
    }

    /** The hole in the sheet is still there after the world was saved and loaded, and a whole sheet is still whole. */
    fun holeIsSaved(helper: GameTestHelper) {
        fun reloaded(ghost: BedsheetGhost): BedsheetGhost {
            val output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.level.registryAccess())
            ghost.save(output)
            return EntityType.create(TagValueInput.create(ProblemReporter.DISCARDING, helper.level.registryAccess(), output.buildResult()),
                helper.level, EntitySpawnRequest(EntitySpawnReason.LOAD, false)).orElseThrow() as BedsheetGhost
        }
        val ghost = helper.spawnWithNoFreeWill(SquadEntities.BEDSHEET_GHOST.get(), BlockPos(3, 1, 3))
        helper.assertTrue(reloaded(ghost).sheetWhole, "a whole sheet has a hole after a reload")
        ghost.hurtServer(helper.level, helper.level.damageSources().mobAttack(ghost.also { it.addEffect(MobEffectInstance(PazEffects.HYPNOTIZE, 20)) }), 1f)
        ghost.sheetWhole = false
        helper.assertTrue(!reloaded(ghost).sheetWhole, "the hole in the sheet is gone after a reload")
        clear(helper)
        helper.succeed()
    }

    /** Both night zombies come out in the wild only at night, though the graveyard spawns zombies by day too. */
    fun onlyAtNight(helper: GameTestHelper) {
        // a dark hole: daylight itself must not be what keeps them away
        for (x in 1..5) for (y in 1..5) for (z in 1..5) helper.setBlock(BlockPos(x, y, z), Blocks.STONE)
        for (y in 2..4) helper.setBlock(BlockPos(3, y, 3), Blocks.AIR)
        val spot = helper.absolutePos(BlockPos(3, 2, 3))
        fun count(type: EntityType<*>, reason: EntitySpawnReason = EntitySpawnReason.NATURAL) = (1..100).count {
            SpawnPlacements.checkSpawnRules(type, helper.level, reason, spot, helper.level.random)
        }
        val types = listOf(SquadEntities.BEDSHEET_GHOST.get(), SquadEntities.LANTERN_KEEPER.get())
        helper.setTime(6000)
        helper.startSequence()
            .thenIdle(5)
            .thenWaitUntil {
                helper.finishLight() // the light in the hole goes out a while after it was closed
                val browncoats = count(PazEntities.BROWN_COAT)
                helper.assertTrue(browncoats > 50, "only $browncoats of 100 Browncoats come out in the dark, light ${helper.level.getMaxLocalRawBrightness(spot)}: the test says nothing")
            }
            .thenExecute {
                types.forEach { helper.assertTrue(count(it) == 0, "$it comes out by day") }
                types.forEach { helper.assertTrue(count(it, EntitySpawnReason.TRIAL_SPAWNER) > 0, "$it does not come out of a spawner by day") }
                helper.setTime(18000)
            }
            .thenExecuteAfter(5) {
                val counts = types.map { count(it) }
                helper.setTime(6000)
                helper.assertTrue(counts.all { it > 50 }, "at night they come out $counts times of 100")
            }
            .thenSucceed()
    }

    private fun x(helper: GameTestHelper, entity: Entity): Double = helper.relativeVec(entity.position()).x

    private fun at(x: Int) = BlockPos(x, 1, LANE)

    private fun lane(helper: GameTestHelper, test: () -> Unit) {
        for (x in 0..25) for (z in 0..2) helper.setBlock(BlockPos(x, 0, z), Blocks.GRASS_BLOCK)
        test()
    }

    private fun clear(helper: GameTestHelper) = helper.killAllEntities()
}
