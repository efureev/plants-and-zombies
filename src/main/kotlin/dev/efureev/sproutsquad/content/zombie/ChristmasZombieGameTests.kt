package dev.efureev.sproutsquad.content.zombie

import joshxviii.plantz.PazEntities
import joshxviii.plantz.SeasonalEvents
import joshxviii.plantz.entity.zombie.BrownCoat
import joshxviii.plantz.entity.zombie.BrownCoatVariant
import joshxviii.plantz.raid.WaveType
import net.minecraft.core.BlockPos
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.util.RandomSource
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Items
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import com.google.gson.JsonParser
import java.time.LocalDate

/** GameTests for the Christmas Zombie, a seasonal look of the Browncoat. Registered in [dev.efureev.sproutsquad.debug.SquadGameTests]. */
object ChristmasZombieGameTests {
    private fun resource(path: String): ByteArray? =
        ChristmasZombieGameTests::class.java.classLoader.getResourceAsStream("assets/sproutsquad/$path")?.use { it.readBytes() }

    private fun clearAround(helper: GameTestHelper) =
        helper.level.getEntitiesOfClass(Entity::class.java, AABB(helper.absolutePos(BlockPos.ZERO)).inflate(8.0)) { it !is Player }.forEach { it.discard() }

    /** The season lasts from two weeks before Christmas to two weeks after it, over the turn of the year. */
    fun season(helper: GameTestHelper) {
        val expected = mapOf(
            LocalDate.of(2026, 12, 10) to false, LocalDate.of(2026, 12, 11) to true, LocalDate.of(2026, 12, 31) to true,
            LocalDate.of(2027, 1, 1) to true, LocalDate.of(2027, 1, 8) to true, LocalDate.of(2027, 1, 9) to false, LocalDate.of(2027, 7, 1) to false,
        )
        val wrong = expected.filter { (day, inSeason) -> SeasonalEvents.isChristmas(day) != inSeason }.keys
        helper.assertTrue(wrong.isEmpty(), "the Christmas season is wrong on $wrong")
        helper.succeed()
    }

    /** About one Browncoat in twelve wears the costume in season, in any biome but not on shipwrecks; none out of season. */
    fun spawnShare(helper: GameTestHelper) {
        val random = RandomSource.create(20261225L)
        fun share(snowy: Boolean = false, desert: Boolean = false, beach: Boolean = false, shipwreck: Boolean = false, christmas: Boolean = true) =
            (1..5000).count { BrownCoatVariant.pickForBiome(snowy, desert, beach, shipwreck, random, christmas) == BrownCoatVariant.CHRISTMAS } / 5000f
        val places = mapOf("plains" to share(), "snow" to share(snowy = true), "desert" to share(desert = true), "beach" to share(beach = true))
        helper.assertTrue(places.values.all { it in 0.06f..0.10f }, "the share of the Christmas Zombie is $places")
        val never = mapOf("shipwrecks" to share(shipwreck = true), "summer" to share(christmas = false), "summer snow" to share(snowy = true, christmas = false))
        helper.assertTrue(never.values.all { it == 0f }, "a Christmas Zombie where there is none: $never")
        val snow = (1..5000).count { BrownCoatVariant.pickForBiome(true, false, false, false, random, true) == BrownCoatVariant.SNOWCOAT } / 5000f
        helper.assertTrue(snow in 0.65f..0.73f, "Snowcoats make up $snow of a snowy biome at Christmas")
        helper.succeed()
    }

    /** Every look of the Browncoat has its textures (grown-up and baby), its spawn egg and a name in both languages. */
    fun everyLookIsComplete(helper: GameTestHelper) {
        val problems = mutableListOf<String>()
        val names = listOf("en_us", "ru_ru").associateWith { JsonParser.parseString(String(resource("lang/$it.json")!!)).asJsonObject }
        val egg = String(resource("items/browncoat_spawn_egg.json")!!)
        for (variant in BrownCoatVariant.entries) {
            val id = variant.serializedName
            val texture = if (id.isEmpty()) "browncoat" else "browncoat_$id"
            for (file in listOf("textures/entity/zombie/browncoat/$texture.png", "textures/entity/zombie/browncoat/${texture}_baby.png",
                "models/item/spawn_egg/browncoat/${id.ifEmpty { "browncoat" }}.json", "textures/item/spawn_egg/browncoat/${id.ifEmpty { "browncoat" }}.png"))
                if (resource(file) == null) problems += "no $file"
            if (id.isEmpty()) continue
            if ("\"when\": \"$id\"" !in egg) problems += "the spawn egg has no picture for $id"
            names.forEach { (language, texts) -> if (!texts.has("entity.sproutsquad.browncoat.variant.$id")) problems += "$id has no name in $language" }
        }
        helper.assertTrue(problems.isEmpty(), problems.joinToString("; "))
        helper.succeed()
    }

    /** It gives cookies or sun to whoever defeats it, about one time in four; other Browncoats give neither. */
    fun presents(helper: GameTestHelper) {
        val level = helper.level
        val pos = Vec3.atBottomCenterOf(helper.absolutePos(BlockPos(0, 1, 0)))
        val plant = helper.spawn(PazEntities.SUNFLOWER, BlockPos(1, 1, 0))
        fun presents(look: BrownCoatVariant, killed: Boolean = true): Pair<Int, Int> {
            val source = if (killed) level.damageSources().mobAttack(plant) else level.damageSources().generic()
            var times = 0; var most = 0
            repeat(400) {
                val zombie = PazEntities.BROWN_COAT.create(level, EntitySpawnReason.COMMAND)!!
                zombie.variant = look
                zombie.setPos(pos)
                zombie.dropFromLootTable(level, source, killed, zombie.lootTable.get())
                val items = level.getEntitiesOfClass(ItemEntity::class.java, zombie.boundingBox.inflate(3.0))
                val count = items.filter { it.item.`is`(Items.COOKIE) || it.item.`is`(joshxviii.plantz.PazItems.SUN) }.sumOf { it.item.count }
                if (count > 0) times++
                most = maxOf(most, count)
                items.forEach { it.discard() }
            }
            return times to most
        }
        val (times, most) = presents(BrownCoatVariant.CHRISTMAS)
        val byItself = presents(BrownCoatVariant.CHRISTMAS, killed = false).first
        val plain = presents(BrownCoatVariant.BROWNCOAT).first
        clearAround(helper)
        helper.assertTrue(times in 60..140 && most in 2..4, "400 Christmas Zombies gave $times presents of up to $most")
        helper.assertTrue(byItself == 0 && plain == 0, "$byItself presents without a killer, $plain from plain Browncoats")
        helper.succeed()
    }

    /** At Christmas every third Browncoat of a Winter Wonderland wave is dressed up; it does not freeze, as the others there. */
    fun winterWave(helper: GameTestHelper) {
        fun dressed(christmas: Boolean) = (1..600).map {
            PazEntities.BROWN_COAT.create(helper.level, EntitySpawnReason.EVENT)!!.also { WaveType.configureWinterWonderland(it, christmas) }
        }
        val season = dressed(true)
        val share = season.count { it.variant == BrownCoatVariant.CHRISTMAS }
        helper.assertTrue(share in 150..250, "$share of 600 Browncoats of the winter wave are dressed up")
        helper.assertTrue(season.none { it.canFreeze() }, "a Browncoat of the winter wave freezes")
        helper.assertTrue(dressed(false).all { it.variant == BrownCoatVariant.SNOWCOAT }, "a Christmas Zombie in a winter wave out of season")
        helper.succeed()
    }

    /** The look is saved, and the name says who it is. */
    fun lookIsSaved(helper: GameTestHelper) {
        val zombie = PazEntities.BROWN_COAT.create(helper.level, EntitySpawnReason.COMMAND)!!.apply { variant = BrownCoatVariant.CHRISTMAS }
        val output = net.minecraft.world.level.storage.TagValueOutput.createWithContext(net.minecraft.util.ProblemReporter.DISCARDING, helper.level.registryAccess())
        zombie.saveWithoutId(output)
        val loaded: BrownCoat = PazEntities.BROWN_COAT.create(helper.level, EntitySpawnReason.LOAD)!!
        loaded.load(net.minecraft.world.level.storage.TagValueInput.create(net.minecraft.util.ProblemReporter.DISCARDING, helper.level.registryAccess(), output.buildResult()))
        helper.assertTrue(loaded.variant == BrownCoatVariant.CHRISTMAS, "the look is ${loaded.variant} after a reload")
        helper.assertTrue(loaded.name.string == "Christmas Zombie", "the name is ${loaded.name.string}")
        helper.succeed()
    }
}
