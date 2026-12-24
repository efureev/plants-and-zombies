package dev.efureev.sproutsquad.debug

import com.google.gson.JsonObject
import com.google.gson.JsonParser
import dev.efureev.sproutsquad.registry.SquadEntities
import joshxviii.plantz.PazMain
import joshxviii.plantz.PazSpawnPlacements
import joshxviii.plantz.PazTags
import joshxviii.plantz.entity.zombie.PazZombie
import joshxviii.plantz.item.SeedPacketItem
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.resources.Identifier
import net.minecraft.tags.EntityTypeTags
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.SpawnEggItem
import net.minecraft.world.phys.Vec3
import joshxviii.plantz.PazEntities

/**
 * Checklist for Sprout Squad's own zombies (docs/en/WORKSHOP.md), as a GameTest: every zombie in [SquadEntities] must
 * spawn with its declared health, be a zombie and a raider, have a texture, a spawn egg with a picture, en/ru names, biomes
 * to live in, and drop its trophy and its seeds now and then, but only when a plant or a player killed it.
 */
object SquadZombiesGameTest {
    private val LANGUAGES = listOf("en_us", "ru_ru")

    fun run(helper: GameTestHelper) {
        val problems = mutableListOf<String>()
        val languages = LANGUAGES.associateWith { readJson("/assets/${PazMain.MODID}/lang/$it.json") }
        helper.assertTrue(SquadEntities.zombies.isNotEmpty(), "no zombies of our own")

        SquadEntities.zombies.forEach { entry ->
            val type = entry.type.get()
            val name = entry.name
            fun problem(text: String) = problems.add("$name: $text")

            val zombie = type.create(helper.level, EntitySpawnReason.COMMAND)
            if (zombie !is PazZombie) problem("does not spawn as a PazZombie")
            else if (zombie.maxHealth != entry.attributes().maxHealth.toFloat()) problem("max health ${zombie.maxHealth}, expected ${entry.attributes().maxHealth}")
            if (!type.builtInRegistryHolder().`is`(PazTags.EntityTypes.ZOMBIE_RAIDERS)) problem("not in #zombie_raider: raids and flags do not work for it")
            if (!type.builtInRegistryHolder().`is`(EntityTypeTags.ZOMBIES)) problem("not in #minecraft:zombies")

            val egg = BuiltInRegistries.ITEM.getOptional(Identifier.fromNamespaceAndPath(PazMain.MODID, "${name}_spawn_egg")).orElse(null)
            if (egg !is SpawnEggItem || SpawnEggItem.getType(ItemStack(egg)) != type) problem("no spawn egg")

            entry.wild?.let { wild ->
                if (PazSpawnPlacements.allBiomeSpawns.none { it.entityType == type }) problem("not in the biome spawns")
                if (helper.level.registryAccess().lookupOrThrow(wild.biomes.registry()).get(wild.biomes).map { it.size() }.orElse(0) == 0) problem("no biomes in ${wild.biomes.location()}")
            }

            val assets = "/assets/${PazMain.MODID}"
            listOf(
                "$assets/textures/entity/zombie/$name/$name.png",
                "$assets/items/${name}_spawn_egg.json",
                "$assets/models/item/spawn_egg/$name.json",
                "$assets/textures/item/spawn_egg/$name.png",
            ).filter { SquadZombiesGameTest::class.java.getResource(it) == null }.forEach { problem("missing $it") }
            languages.forEach { (lang, json) ->
                listOf("entity.${PazMain.MODID}.$name", "item.${PazMain.MODID}.${name}_spawn_egg").forEach { if (json?.has(it) != true) problem("no $it in $lang.json") }
            }

            if (zombie is PazZombie) {
                val drops = drops(helper, zombie, killedByPlant = true)
                if (drops.none { it.item is SeedPacketItem }) problem("drops no seeds in $ROLLS deaths")
                if (drops.none { it.item !is SeedPacketItem }) problem("drops no trophy in $ROLLS deaths")
                if (drops(helper, zombie, killedByPlant = false).isNotEmpty()) problem("drops something when nobody killed it")
            }
        }
        helper.assertTrue(problems.isEmpty(), "Squad zombie checklist:\n" + problems.joinToString("\n"))
        helper.succeed()
    }

    private const val ROLLS = 400

    private fun drops(helper: GameTestHelper, zombie: PazZombie, killedByPlant: Boolean): List<ItemStack> {
        val level = helper.level
        val plant = PazEntities.SUNFLOWER.create(level, EntitySpawnReason.COMMAND)!!
        val source = if (killedByPlant) level.damageSources().mobAttack(plant) else level.damageSources().generic()
        zombie.setPos(Vec3.atBottomCenterOf(helper.absolutePos(BlockPos(3, 1, 3))))
        val table = zombie.lootTable.orElse(null) ?: return emptyList()
        return (1..ROLLS).flatMap {
            zombie.dropFromLootTable(level, source, killedByPlant, table)
            level.getEntitiesOfClass(ItemEntity::class.java, zombie.boundingBox.inflate(3.0)).map { item -> item.item.also { item.discard() } }
        }
    }

    private fun readJson(path: String): JsonObject? =
        SquadZombiesGameTest::class.java.getResourceAsStream(path)?.reader(Charsets.UTF_8)?.use { JsonParser.parseReader(it).asJsonObject }
}
