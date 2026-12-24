package dev.efureev.sproutsquad.content.plant

import dev.efureev.sproutsquad.registry.SquadEntities
import joshxviii.plantz.PazConfig
import joshxviii.plantz.PazEntities
import joshxviii.plantz.entity.plant.Plant
import joshxviii.plantz.entity.projectile.PazProjectile
import joshxviii.plantz.entity.projectile.Pea
import joshxviii.plantz.entity.projectile.PeaElectric
import joshxviii.plantz.entity.projectile.PeaFire
import joshxviii.plantz.entity.projectile.PeaIce
import net.minecraft.core.BlockPos
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.player.Player
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import kotlin.math.abs

/**
 * GameTests of the Torchwood (docs/en/characters/torchwood.md). Registered in SquadGameTests; they run along +x in
 * `gametest/lane`, an empty 26x6x3 template whose every chunk ticks.
 */
object TorchwoodGameTests {
    private const val LANE = 1
    private const val LENGTH = 14

    fun stats(helper: GameTestHelper) {
        val torchwood = helper.spawn(SquadEntities.TORCHWOOD.get(), BlockPos(LANE, 1, LANE))
        helper.assertValueEqual(torchwood.maxHealth, 30f, "health")
        helper.assertValueEqual(PazConfig.getSunCost(torchwood.type), 9, "sun cost")
        helper.assertTrue(torchwood.fireImmune(), "a burning stump is hurt by fire")
        torchwood.discard()
        helper.succeed()
    }

    /** The whole way of a player: a Peashooter behind a Torchwood, a zombie in front of them. */
    fun peashooterBehindIt(helper: GameTestHelper) = shootOut(helper, torchwoodAt = 3, zombieAt = 8)

    /** At the end of the Peashooter's range peas fly in an arc, over the stump itself: the fire above it lights them. */
    fun farZombie(helper: GameTestHelper) = shootOut(helper, torchwoodAt = 3, zombieAt = 13)

    /** The same with the Torchwood under the top of the arc. */
    fun farZombieMidway(helper: GameTestHelper) = shootOut(helper, torchwoodAt = 6, zombieAt = 13)

    private fun shootOut(helper: GameTestHelper, torchwoodAt: Int, zombieAt: Int) = lane(helper) {
        val shooter = helper.spawn(PazEntities.PEA_SHOOTER, at(0))
        val torchwood = helper.spawn(SquadEntities.TORCHWOOD.get(), at(torchwoodAt))
        val zombie = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, at(zombieAt))
        val hits = mutableListOf<Float>()
        var health = zombie.health
        helper.startSequence()
            .thenWaitUntil {
                if (zombie.health < health) hits += health - zombie.health
                health = zombie.health
                helper.assertTrue(zombie.isOnFire, "the zombie is not on fire")
            }
            .thenExecute {
                helper.assertTrue(hits.size == 1, "the zombie burns after ${hits.size} hits")
                helper.assertTrue(torchwood.health == torchwood.maxHealth, "the peas hurt the Torchwood")
                helper.assertTrue(shooter.isAlive, "the Peashooter is gone")
                clear(helper)
            }
            .thenSucceed()
    }

    /** A lit pea hits half as hard again and flies on as the pea did; exactly one comes out. */
    fun litPeaIsStronger(helper: GameTestHelper) = lane(helper) {
        val shooter = helper.spawnWithNoFreeWill(PazEntities.PEA_SHOOTER, at(0))
        helper.spawnWithNoFreeWill(SquadEntities.TORCHWOOD.get(), at(3))
        val pea = Pea(helper.level, shooter)
        val damage = pea.damage
        val height = pea.y
        fly(helper, pea)
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(peas(helper).any { it.x > helper.absoluteVec(Vec3(6.5, 0.0, 0.0)).x }, "no pea came out") }
            .thenExecute {
                val lit = peas(helper).single()
                helper.assertTrue(lit is PeaFire, "a ${EntityType.getKey(lit.type)} came out of the Torchwood")
                helper.assertTrue(abs(lit.damage - damage * 1.5f) < 0.001f, "the lit pea's damage is ${lit.damage}, the pea's was $damage")
                helper.assertTrue(lit.entityOwner === shooter, "the lit pea is nobody's")
                helper.assertTrue(abs(lit.y - height) < 0.75 && lit.deltaMovement.x > 0.7, "the lit pea left its way: ${lit.position()}, ${lit.deltaMovement}")
                clear(helper)
            }
            .thenSucceed()
    }

    /** A zombie that has come right up to the Torchwood is hit by a lit pea too. */
    fun zombieAtTheTorchwood(helper: GameTestHelper) = lane(helper) {
        val shooter = helper.spawnWithNoFreeWill(PazEntities.PEA_SHOOTER, at(0))
        helper.spawnWithNoFreeWill(SquadEntities.TORCHWOOD.get(), at(2))
        val zombie = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, at(3))
        fly(helper, Pea(helper.level, shooter))
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(zombie.health < zombie.maxHealth, "the zombie was not hit") }
            .thenExecute {
                helper.assertTrue(zombie.isOnFire, "the zombie next to the Torchwood was hit by a plain pea")
                clear(helper)
            }
            .thenSucceed()
    }

    /** A pea that hits something before the Torchwood was never in the fire. */
    fun zombieBeforeTheTorchwood(helper: GameTestHelper) = lane(helper) {
        val shooter = helper.spawnWithNoFreeWill(PazEntities.PEA_SHOOTER, at(0))
        val zombie = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, at(2))
        helper.spawnWithNoFreeWill(SquadEntities.TORCHWOOD.get(), at(3))
        fly(helper, Pea(helper.level, shooter))
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(zombie.health < zombie.maxHealth, "the zombie was not hit") }
            .thenExecute {
                helper.assertTrue(!zombie.isOnFire, "a pea was lit by a Torchwood behind the zombie it hit")
                clear(helper)
            }
            .thenSucceed()
    }

    /** An ice pea thaws into a plain one, and the next Torchwood lights that. */
    fun icePeaThaws(helper: GameTestHelper) = lane(helper) {
        val shooter = helper.spawnWithNoFreeWill(PazEntities.ICE_PEA_SHOOTER, at(0))
        helper.spawnWithNoFreeWill(SquadEntities.TORCHWOOD.get(), at(3))
        fly(helper, PeaIce(helper.level, shooter))
        val seen = mutableListOf<PazProjectile>()
        fun past(x: Double) = helper.absoluteVec(Vec3(x, 0.0, 0.0)).x
        helper.startSequence()
            .thenWaitUntil {
                peas(helper).firstOrNull { it.x > past(5.7) }?.let(seen::add)
                helper.assertTrue(seen.isNotEmpty(), "no pea came out")
            }
            .thenExecute {
                val thawed = peas(helper).single()
                helper.assertTrue(thawed is Pea, "an ice pea came out as ${EntityType.getKey(thawed.type)}")
                clear(helper)
                helper.spawnWithNoFreeWill(SquadEntities.TORCHWOOD.get(), at(2))
                helper.spawnWithNoFreeWill(SquadEntities.TORCHWOOD.get(), at(4))
                fly(helper, PeaIce(helper.level, helper.spawnWithNoFreeWill(PazEntities.ICE_PEA_SHOOTER, at(0))))
            }
            .thenWaitUntil { helper.assertTrue(peas(helper).any { it.x > past(6.7) }, "no pea came out of the second Torchwood") }
            .thenExecute {
                val lit = peas(helper).single()
                helper.assertTrue(lit is PeaFire, "after two Torchwoods an ice pea is ${EntityType.getKey(lit.type)}")
                clear(helper)
            }
            .thenSucceed()
    }

    /** Fire and electric peas fly through as they are, however many Torchwoods stand in a row. */
    fun otherPeasPass(helper: GameTestHelper) = lane(helper) {
        val shooter = helper.spawnWithNoFreeWill(PazEntities.PEA_SHOOTER, at(0))
        listOf(2, 4).forEach { helper.spawnWithNoFreeWill(SquadEntities.TORCHWOOD.get(), at(it)) }
        val passing = listOf(PeaFire(helper.level, shooter), PeaElectric(helper.level, shooter))
        val damage = passing.map { it.damage }
        passing.forEach { fly(helper, it) }
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(passing.all { it.x > helper.absoluteVec(Vec3(6.7, 0.0, 0.0)).x }, "the peas did not fly through") }
            .thenExecute {
                helper.assertTrue(passing.none { it.isRemoved } && passing.map { it.damage } == damage, "a fire or electric pea changed")
                clear(helper)
            }
            .thenSucceed()
    }

    /** Standing in water its fire is out: peas fly through as they are. */
    fun outInWater(helper: GameTestHelper) = lane(helper) {
        val shooter = helper.spawnWithNoFreeWill(PazEntities.PEA_SHOOTER, at(0))
        val torchwood = helper.spawnWithNoFreeWill(SquadEntities.TORCHWOOD.get(), at(3))
        helper.assertTrue(torchwood.isBurning, "it does not burn on dry land")
        helper.setBlock(at(3), Blocks.WATER)
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(torchwood.isInWater, "the Torchwood is not in water") }
            .thenExecute {
                helper.assertTrue(!torchwood.isBurning, "it burns in water")
                fly(helper, Pea(helper.level, shooter))
            }
            .thenWaitUntil { helper.assertTrue(peas(helper).any { it.x > helper.absoluteVec(Vec3(5.7, 0.0, 0.0)).x }, "no pea came out") }
            .thenExecute {
                helper.assertTrue(peas(helper).single() is Pea, "a Torchwood in water lit a pea")
                helper.setBlock(at(3), Blocks.AIR)
                clear(helper)
            }
            .thenSucceed()
    }

    /** Planted under a ceiling one block up (a tunnel, leaves) it does not choke. */
    fun underLowCeiling(helper: GameTestHelper) = lane(helper) {
        helper.setBlock(at(2).above(), Blocks.STONE)
        val torchwood = helper.spawn(SquadEntities.TORCHWOOD.get(), at(2))
        helper.assertFalse(torchwood.isInWall, "eyes inside the ceiling")
        helper.startSequence()
            .thenIdle(40)
            .thenExecute {
                helper.assertValueEqual(torchwood.health, torchwood.maxHealth, "health under the ceiling")
                clear(helper)
            }
            .thenSucceed()
    }

    // region the lane

    private fun at(x: Int) = BlockPos(LANE + x, 1, LANE)

    /** A grass floor with four blocks of air above it, a wall at the far end; [test] starts once all of it ticks. */
    private fun lane(helper: GameTestHelper, test: () -> Unit) {
        for (x in -1..LENGTH) {
            helper.setBlock(at(x).below(), Blocks.GRASS_BLOCK)
            for (y in 0..4) helper.setBlock(at(x).above(y), if (x == LENGTH) Blocks.STONE else Blocks.AIR)
        }
        clear(helper)
        test()
    }

    private fun area(helper: GameTestHelper) =
        AABB.encapsulatingFullBlocks(helper.absolutePos(at(-1)), helper.absolutePos(at(LENGTH).above(3))).inflate(2.0)

    private fun clear(helper: GameTestHelper) =
        helper.level.getEntities(null as Entity?, area(helper)) { it !is Player }.forEach { it.discard() }

    private fun peas(helper: GameTestHelper): List<PazProjectile> =
        helper.level.getEntitiesOfClass(PazProjectile::class.java, area(helper))

    /** Sends a pea straight along the lane at the speed plants shoot with. */
    private fun fly(helper: GameTestHelper, pea: PazProjectile) {
        val shooter = pea.entityOwner as Plant
        pea.setPos(shooter.x, shooter.eyeY, shooter.z)
        pea.deltaMovement = helper.absoluteVec(Vec3(1.0, 0.0, 0.0)).subtract(helper.absoluteVec(Vec3.ZERO)).scale(0.9)
        helper.level.addFreshEntity(pea)
    }

    // endregion
}
