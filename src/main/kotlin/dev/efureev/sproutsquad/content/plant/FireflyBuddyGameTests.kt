package dev.efureev.sproutsquad.content.plant

import dev.efureev.sproutsquad.fixes.finishLight
import dev.efureev.sproutsquad.registry.SquadBlocks
import dev.efureev.sproutsquad.registry.SquadEntities
import joshxviii.plantz.PazConfig
import joshxviii.plantz.PazEntities
import joshxviii.plantz.PazItems
import joshxviii.plantz.entity.Sun
import joshxviii.plantz.entity.plant.Plant
import net.minecraft.core.BlockPos
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.LightLayer
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.Vec3

/**
 * GameTests of the Firefly Buddy (docs/en/characters/firefly_buddy.md). Registered in SquadGameTests; they run along +x in
 * `gametest/lane`, at night unless said otherwise.
 */
object FireflyBuddyGameTests {
    private const val LANE = 1

    fun stats(helper: GameTestHelper) {
        val buddy = helper.spawn(SquadEntities.FIREFLY_BUDDY.get(), at(0))
        helper.assertValueEqual(buddy.maxHealth, 14f, "health")
        helper.assertValueEqual(PazConfig.getSunCost(buddy.type), 4, "sun cost")
        helper.assertTrue(!buddy.sleepsDuringDay() && !buddy.sleepsDuringNight(), "it sleeps")
        buddy.discard()
        helper.succeed()
    }

    /** It lights the place it stands in, and the light goes with it. */
    fun lightsUp(helper: GameTestHelper) = lane(helper) {
        val buddy = helper.spawn(SquadEntities.FIREFLY_BUDDY.get(), at(5))
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(light(helper, 5) == 13 && light(helper, 8) == 10, "the light is ${light(helper, 5)} at it, ${light(helper, 8)} three blocks away") }
            .thenExecute { buddy.kill(helper.level) }
            .thenWaitUntil { helper.assertTrue(light(helper, 5) == 0 && helper.getBlockState(at(5)).isAir, "the light stays without it: ${light(helper, 5)}, ${helper.getBlockState(at(5))}") }
            .thenExecute { clear(helper) }
            .thenSucceed()
    }

    /** Whatever stands in its block is never replaced: on a carpet of moss it lights the block above. */
    fun keepsTheBlockItStandsIn(helper: GameTestHelper) = lane(helper) {
        helper.setBlock(at(5), Blocks.MOSS_CARPET)
        helper.setBlock(at(9), Blocks.DIRT_PATH)
        helper.spawn(SquadEntities.FIREFLY_BUDDY.get(), at(5))
        helper.spawn(SquadEntities.FIREFLY_BUDDY.get(), at(9).above())
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(light(helper, 5) >= 12 && light(helper, 10) >= 12, "no light: ${light(helper, 5)}, ${light(helper, 10)}") }
            .thenExecute {
                helper.assertBlockPresent(Blocks.MOSS_CARPET, at(5))
                helper.assertBlockPresent(Blocks.DIRT_PATH, at(9))
                clear(helper)
            }
            .thenSucceed()
    }

    /** A left-over light without a Firefly Buddy (a crash, a command) goes out by itself. */
    fun strayLightGoesOut(helper: GameTestHelper) = lane(helper) {
        helper.setBlock(at(5), SquadBlocks.FIREFLY_GLOW.get())
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(helper.getBlockState(at(5)).isAir, "the light stays") }
            .thenExecute { clear(helper) }
            .thenSucceed()
    }

    /** Day plants near it stay awake at night; the ones further off go to sleep as always. */
    fun keepsDayPlantsAwake(helper: GameTestHelper) = lane(helper) {
        helper.spawn(SquadEntities.FIREFLY_BUDDY.get(), at(5))
        val near = listOf(helper.spawn(PazEntities.SUNFLOWER, at(8)), helper.spawn(SquadEntities.POTLING.get(), at(2)))
        val far = helper.spawn(PazEntities.SUNFLOWER, at(14))
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(far.isAsleep, "the far Sunflower does not sleep at night") }
            .thenExecuteAfter(100) {
                near.forEach { helper.assertTrue(!it.isAsleep, "${it.type} sleeps in the light") }
                helper.assertTrue(far.isAsleep, "the far Sunflower woke up")
                clear(helper)
            }
            .thenSucceed()
    }

    /** A sleeping one wakes when a Firefly Buddy is planted next to it, and falls asleep again without it. */
    fun wakesAndLetsSleep(helper: GameTestHelper) = lane(helper) {
        val sunflower = helper.spawn(PazEntities.SUNFLOWER, at(8))
        var buddy: FireflyBuddy? = null
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(sunflower.isAsleep, "the Sunflower does not sleep at night") }
            .thenExecute { buddy = helper.spawn(SquadEntities.FIREFLY_BUDDY.get(), at(6)) }
            .thenWaitUntil { helper.assertTrue(!sunflower.isAsleep, "the Sunflower sleeps next to the fireflies") }
            .thenExecute { buddy!!.discard() }
            .thenWaitUntil { helper.assertTrue(sunflower.isAsleep, "the Sunflower stays awake without the fireflies") }
            .thenExecute { clear(helper) }
            .thenSucceed()
    }

    /** By firefly light sun-makers work at half speed; by day it changes nothing. */
    fun halfSpeedAtNight(helper: GameTestHelper) = lane(helper) {
        helper.spawn(SquadEntities.FIREFLY_BUDDY.get(), at(5))
        val makers: List<Plant> = listOf(helper.spawn(PazEntities.SUNFLOWER, at(7)), helper.spawn(SquadEntities.POTLING.get(), at(3)),
            helper.spawn(SquadEntities.DOUBLE_SUNFLOWER.get(), at(8)))
        var before = emptyList<Int>()
        helper.startSequence()
            .thenExecuteAfter(30) { before = makers.map { it.cooldown } }
            .thenExecuteAfter(100) {
                val done = makers.mapIndexed { i, it -> before[i] - it.cooldown }
                helper.assertTrue(done.all { it in 45..55 }, "in 100 ticks of the night the cooldowns went down by $done")
                helper.setTime(6000)
            }
            .thenExecuteAfter(10) { before = makers.map { it.cooldown } }
            .thenExecuteAfter(40) {
                val done = makers.mapIndexed { i, it -> before[i] - it.cooldown }
                helper.assertTrue(done.all { it in 38..42 }, "in 40 ticks of the day the cooldowns went down by $done")
                clear(helper)
            }
            .thenSucceed()
    }

    /** The whole point of it: a Sunflower and a Potling drop sun at night. */
    fun sunAtNight(helper: GameTestHelper) = lane(helper) {
        helper.spawn(SquadEntities.FIREFLY_BUDDY.get(), at(5))
        val makers: List<Plant> = listOf(helper.spawn(PazEntities.SUNFLOWER, at(8)), helper.spawn(SquadEntities.POTLING.get(), at(2)))
        helper.startSequence()
            .thenExecuteAfter(30) { makers.forEach { it.cooldown = 10 } }
            .thenWaitUntil {
                val suns = helper.level.getEntitiesOfClass(Sun::class.java, helper.bounds.inflate(3.0))
                makers.forEach { maker -> helper.assertTrue(suns.any { it.distanceTo(maker) < 2.5 }, "no sun from ${maker.type}") }
            }
            .thenExecute { clear(helper) }
            .thenSucceed()
    }

    /** Night plants keep their hours: a Sun-shroom next to it sleeps by day. */
    fun mushroomsStillSleepByDay(helper: GameTestHelper) = lane(helper) {
        helper.setTime(6000)
        helper.spawn(SquadEntities.FIREFLY_BUDDY.get(), at(5))
        val shroom = helper.spawn(PazEntities.SUN_SHROOM, at(7))
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(shroom.isAsleep, "the Sun-shroom does not sleep by day") }
            .thenExecuteAfter(60) {
                helper.assertTrue(shroom.isAsleep, "the fireflies woke the Sun-shroom")
                clear(helper)
            }
            .thenSucceed()
    }

    /** Worn on a head it is a lamp to walk with: the light follows the wearer and none is left behind. */
    fun wornOnAHead(helper: GameTestHelper) = lane(helper) {
        val wearer = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, at(3))
        wearer.setItemSlot(EquipmentSlot.HEAD, ItemStack(PazItems.PLANT_POT_HELMET))
        val buddy = helper.spawn(SquadEntities.FIREFLY_BUDDY.get(), at(3))
        helper.assertTrue(buddy.attachToEntity(wearer), "it did not get on the zombie's head")
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(light(helper, 3) >= 11, "the wearer stands in the dark: ${light(helper, 3)}") }
            .thenExecute { helper.absoluteVec(Vec3.atBottomCenterOf(at(18))).let { wearer.teleportTo(it.x, it.y, it.z) } }
            .thenWaitUntil { helper.assertTrue(light(helper, 18) >= 11 && light(helper, 3) == 0, "after a walk the light is ${light(helper, 18)} at the wearer, ${light(helper, 3)} where it was") }
            .thenExecute { clear(helper) }
            .thenSucceed()
    }

    /** Grows wild on plant ground by water, and nowhere else. */
    fun growsByWater(helper: GameTestHelper) = lane(helper) {
        val spot = helper.absolutePos(at(5))
        fun grows() = (1..60).count {
            FireflyBuddy.checkFireflyBuddySpawnRules(SquadEntities.FIREFLY_BUDDY.get(), helper.level, EntitySpawnReason.NATURAL, spot, helper.level.random)
        }
        helper.assertValueEqual(grows(), 0, "wild ones far from water")
        helper.setBlock(BlockPos(8, 0, LANE), Blocks.WATER)
        val byWater = grows()
        helper.assertTrue(byWater > 0, "none grows by water")
        helper.setBlock(BlockPos(5, 0, LANE), Blocks.STONE)
        helper.assertValueEqual(grows(), 0, "wild ones on bare stone")
        helper.setBlock(BlockPos(8, 0, LANE), Blocks.GRASS_BLOCK)
        clear(helper)
        helper.succeed()
    }

    /** The brighter of the plant's block and the one above it, where it shines from when its own is taken. */
    private fun light(helper: GameTestHelper, x: Int): Int {
        helper.finishLight()
        return listOf(at(x), at(x).above()).maxOf { helper.level.getBrightness(LightLayer.BLOCK, helper.absolutePos(it)) }
    }

    private fun at(x: Int) = BlockPos(x, 1, LANE)

    private fun lane(helper: GameTestHelper, test: () -> Unit) {
        for (x in 0..25) for (z in 0..2) helper.setBlock(BlockPos(x, 0, z), Blocks.GRASS_BLOCK)
        helper.setTime(18000)
        test()
    }

    private fun clear(helper: GameTestHelper) {
        helper.setTime(6000)
        helper.killAllEntities()
    }
}
