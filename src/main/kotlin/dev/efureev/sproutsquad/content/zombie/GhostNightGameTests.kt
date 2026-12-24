package dev.efureev.sproutsquad.content.zombie

import com.google.gson.JsonParser
import dev.efureev.sproutsquad.registry.SquadBlocks
import dev.efureev.sproutsquad.registry.SquadEntities
import joshxviii.plantz.PazEntities
import joshxviii.plantz.item.RewardLetterItem
import joshxviii.plantz.item.SeedPacketItem
import joshxviii.plantz.raid.CompletedWave
import joshxviii.plantz.raid.WaveType
import joshxviii.plantz.raid.ZombieRaid
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.level.GameType
import net.minecraft.world.phys.Vec3

/** GameTests of the raid wave "Night of the Bedsheets" and its reward. Registered in SquadGameTests. */
object GhostNightGameTests {
    private const val LETTERS = 60

    private fun wave(helper: GameTestHelper): WaveType =
        WaveType.entries.firstOrNull { it.serializedName == "ghost_night" } ?: throw helper.assertionException("there is no wave ghost_night")

    private fun raidBeforeWave(helper: GameTestHelper, wave: Int) =
        ZombieRaid(helper.absolutePos(BlockPos.ZERO), numWaves = 20, waves = MutableList(wave - 1) { CompletedWave(WaveType.DEFAULT) })

    /** It comes by itself between the third and the twelfth wave, no more often than the other special waves together. */
    fun comesByItself(helper: GameTestHelper) {
        val ghostNight = wave(helper)
        for (number in 1..20) {
            val raid = raidBeforeWave(helper, number)
            helper.assertValueEqual(ghostNight.isAvailable(raid, false), number in 3..12, "available for wave $number")
            val share = List(600) { WaveType.pickWaveType(raid, false) }.count { it == ghostNight } / 600.0
            helper.assertTrue(if (number in 3..12) share in 0.01..0.2 else share == 0.0, "wave $number is a ghost night in $share of raids")
        }
        helper.succeed()
    }

    /** Mostly ghosts, somebody with a lantern to show them the way, and a Browncoat first: it carries the flag. */
    fun whoComes(helper: GameTestHelper) {
        val ghostNight = wave(helper)
        for (number in 3..12) {
            val raid = ZombieRaid(helper.absolutePos(BlockPos.ZERO), numWaves = 20, waves = MutableList(number) { CompletedWave(ghostNight) })
            repeat(20) {
                val entries = ghostNight.spawnEntries(raid, false).filter { it.count > 0 }
                fun count(type: Any) = entries.filter { it.entityType == type }.sumOf { it.count }
                val told = entries.joinToString { "${it.count} ${it.entityType.descriptionId}" }
                helper.assertTrue(entries.first().entityType == PazEntities.BROWN_COAT, "wave $number does not start with a Browncoat: $told")
                helper.assertTrue(count(SquadEntities.BEDSHEET_GHOST.get()) in 3..14, "ghosts in wave $number: $told")
                helper.assertTrue(count(SquadEntities.LANTERN_KEEPER.get()) in 1..3, "Lantern Keepers in wave $number: $told")
                val all = entries.sumOf { it.count }
                helper.assertTrue(count(SquadEntities.BEDSHEET_GHOST.get()) * 3 >= all && all in 8..36, "wave $number has $all zombies: $told")
            }
        }
        helper.succeed()
    }

    /** The letter of the wave holds seeds of the plants that see and light the graveyard at night, and lanterns. */
    fun letter(helper: GameTestHelper) {
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(BlockPos(3, 1, 3))))
        val things = (1..LETTERS).flatMap {
            player.setItemInHand(InteractionHand.MAIN_HAND, RewardLetterItem.create(CompletedWave(wave(helper)), 3))
            player.mainHandItem.use(helper.level, player, InteractionHand.MAIN_HAND)
            val got = helper.level.getEntitiesOfClass(ItemEntity::class.java, player.boundingBox.inflate(3.0))
            helper.assertTrue(got.size >= 2, "a letter holds only ${got.joinToString { it.item.toString() }}")
            got.map { it.item.copy() }.also { got.forEach { it.discard() } }
        }
        helper.killAllEntities()
        val seeds = things.filter { it.item is SeedPacketItem }.map { it.get(DataComponents.ENTITY_DATA)?.type() }
        listOf(SquadEntities.EYEBLOSSOM_WATCHER.get(), SquadEntities.FIREFLY_BUDDY.get()).forEach { plant ->
            helper.assertTrue(plant in seeds, "no seeds of ${plant.descriptionId} in $LETTERS letters")
        }
        helper.assertTrue(things.any { it.`is`(SquadBlocks.KEEPERS_LANTERN.get().asItem()) }, "no Keeper's Lantern in $LETTERS letters")
        helper.succeed()
    }

    /** Every wave is announced by its name, in both languages. */
    fun named(helper: GameTestHelper) {
        val missing = listOf("en_us", "ru_ru").flatMap { lang ->
            val names = GhostNightGameTests::class.java.getResourceAsStream("/assets/sproutsquad/lang/$lang.json")!!.reader(Charsets.UTF_8)
                .use { JsonParser.parseReader(it).asJsonObject }
            WaveType.entries.filter { it != WaveType.DEFAULT }.map { "event.sproutsquad.zombie_raid.wave.${it.serializedName}" }
                .filter { !names.has(it) }.map { "$lang: $it" }
        }
        wave(helper)
        helper.assertTrue(missing.isEmpty(), missing.joinToString())
        helper.succeed()
    }
}
