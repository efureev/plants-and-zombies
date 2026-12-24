package dev.efureev.sproutsquad.registry

import dev.efureev.sproutsquad.content.plant.CornCannon
import dev.efureev.sproutsquad.content.plant.DoubleSunflower
import dev.efureev.sproutsquad.content.plant.EyeblossomWatcher
import dev.efureev.sproutsquad.content.plant.FireflyBuddy
import dev.efureev.sproutsquad.content.plant.NeedleSpruce
import dev.efureev.sproutsquad.content.plant.PoppyRattle
import dev.efureev.sproutsquad.content.plant.Potling
import dev.efureev.sproutsquad.content.plant.Torchwood
import dev.efureev.sproutsquad.content.projectile.CornCob
import dev.efureev.sproutsquad.content.zombie.BedsheetGhost
import dev.efureev.sproutsquad.content.zombie.LanternKeeper
import dev.efureev.sproutsquad.content.zombie.ScarecrowLord
import dev.efureev.sproutsquad.content.zombie.ZombieCrow
import joshxviii.plantz.PazConfig
import joshxviii.plantz.PazMain
import joshxviii.plantz.PazSpawnPlacements
import joshxviii.plantz.entity.plant.Plant
import joshxviii.plantz.entity.zombie.PazZombie
import joshxviii.plantz.item.SeedPacketItem
import joshxviii.plantz.pazResource
import net.minecraft.core.registries.Registries
import net.minecraft.resources.ResourceKey
import net.minecraft.tags.TagKey
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.MobCategory
import net.minecraft.world.entity.SpawnPlacementTypes
import net.minecraft.world.entity.SpawnPlacements
import net.minecraft.world.item.CreativeModeTab
import net.minecraft.world.level.biome.Biome
import net.minecraft.world.level.levelgen.Heightmap
import net.neoforged.bus.api.IEventBus
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent
import net.neoforged.neoforge.registries.DeferredHolder
import net.neoforged.neoforge.registries.DeferredRegister

/**
 * Sprout Squad's own entities, registered through DeferredRegister (unlike the original mod's
 * direct Registry.register calls).
 *
 * Adding a plant (full checklist in docs/en/WORKSHOP.md):
 * 1. a class in `content/plant/` (copy [Potling]);
 * 2. one `plant(...)` line below;
 * 3. model + renderer in `client/SproutSquadClient.kt`;
 * 4. textures, seed packet icon, translations, recipe, the `squad_plants` tag.
 *
 * Adding a zombie: a class in `content/zombie/` (copy [BedsheetGhost]), one `zombie(...)` line, a spawn egg in [SquadItems],
 * model + renderer, textures, translations, loot table, the `zombie_raider` tag.
 */
object SquadEntities {
    val ENTITY_TYPES: DeferredRegister<EntityType<*>> = DeferredRegister.create(Registries.ENTITY_TYPE, PazMain.MODID)

    class PlantEntry(
        val name: String,
        val type: DeferredHolder<EntityType<*>, out EntityType<out Plant>>,
        val sunCost: Int,
        val attributes: Plant.Companion.PlantAttributes,
        val spawnRules: SpawnPlacements.SpawnPredicate<Plant>,
        val wild: WildSpawn?,
        val entityLimit: Int?,
    )

    /** Where a plant grows wild: a biome spawn for every biome in [biomes] (applied by PazSpawnsBiomeModifier). */
    class WildSpawn(val biomes: TagKey<Biome>, val weight: Int, val minGroupSize: Int = 1, val maxGroupSize: Int = 1)

    class ZombieEntry(
        val name: String,
        val type: DeferredHolder<EntityType<*>, out EntityType<out PazZombie>>,
        /** Asked for only once the original's objects are there: PazZombie's own class initializer reads PazEntities. */
        val attributes: () -> PazZombie.Companion.PazZombieAttributes,
        val spawnRules: SpawnPlacements.SpawnPredicate<PazZombie>,
        val wild: WildSpawn?,
    )

    private val plantEntries = mutableListOf<PlantEntry>()
    val plants: List<PlantEntry> get() = plantEntries.toList()

    private val zombieEntries = mutableListOf<ZombieEntry>()
    val zombies: List<ZombieEntry> get() = zombieEntries.toList()

    // region Plants
    /** Potling, the mascot: a cheap sun maker and the template for new plants. */
    val POTLING = plant("potling", ::Potling, width = 0.65f, height = 1.0f, sunCost = 3,
        attributes = Plant.Companion.PlantAttributes(maxHealth = 12.0))

    /** Needle Spruce: a three-block mountain spruce firing three needles per volley. */
    val NEEDLE_SPRUCE = plant("needle_spruce", ::NeedleSpruce, width = 0.9f, height = 2.9f, eyeHeight = NeedleSpruce.EYE_HEIGHT,
        sunCost = NeedleSpruce.SUN_COST,
        attributes = Plant.Companion.PlantAttributes(maxHealth = NeedleSpruce.MAX_HEALTH, attackDamage = NeedleSpruce.NEEDLE_DAMAGE,
            followRange = NeedleSpruce.RANGE),
        spawnRules = SpawnPlacements.SpawnPredicate(NeedleSpruce::checkNeedleSpruceSpawnRules),
        wild = WildSpawn(NeedleSpruce.HAS_NEEDLE_SPRUCE, weight = 4, minGroupSize = 1, maxGroupSize = 2))

    /** Poppy Rattle: grows a random plant's seed packet once by day and once by night. */
    val POPPY_RATTLE = plant("poppy_rattle", ::PoppyRattle, width = 0.6f, height = 1.2f, eyeHeight = PoppyRattle.EYE_HEIGHT,
        sunCost = PoppyRattle.SUN_COST,
        entityLimit = PoppyRattle.ENTITY_LIMIT,
        attributes = Plant.Companion.PlantAttributes(maxHealth = PoppyRattle.MAX_HEALTH))

    /** Double Sunflower: two stems, two flowers, twice the Sunflower's sun. */
    val DOUBLE_SUNFLOWER = plant("double_sunflower", ::DoubleSunflower, width = 0.9f, height = 1.5f,
        sunCost = DoubleSunflower.SUN_COST,
        attributes = Plant.Companion.PlantAttributes(maxHealth = DoubleSunflower.MAX_HEALTH))

    /** Corn Cannon: heavy artillery firing its own corn cob as a rocket. */
    val CORN_CANNON = plant("corn_cannon", ::CornCannon, width = CornCannon.WIDTH, height = CornCannon.HEIGHT, eyeHeight = CornCannon.EYE_HEIGHT,
        sunCost = CornCannon.SUN_COST,
        entityLimit = CornCannon.ENTITY_LIMIT,
        attributes = Plant.Companion.PlantAttributes(maxHealth = CornCannon.MAX_HEALTH, followRange = CornCannon.RANGE))

    /** Torchwood: peas flying through its fire come out as fire peas. */
    val TORCHWOOD = plant("torchwood", ::Torchwood, width = 0.9f, height = 1.3f, eyeHeight = Torchwood.EYE_HEIGHT,
        sunCost = Torchwood.SUN_COST, fireImmune = true,
        attributes = Plant.Companion.PlantAttributes(maxHealth = Torchwood.MAX_HEALTH))

    /** Eyeblossom Watcher: at night it marks the zombies in its sight, which then take more damage. */
    val EYEBLOSSOM_WATCHER = plant("eyeblossom_watcher", ::EyeblossomWatcher, width = 0.7f, height = 1.1f, eyeHeight = EyeblossomWatcher.EYE_HEIGHT,
        sunCost = EyeblossomWatcher.SUN_COST,
        attributes = Plant.Companion.PlantAttributes(maxHealth = EyeblossomWatcher.MAX_HEALTH, followRange = EyeblossomWatcher.RANGE),
        wild = WildSpawn(EyeblossomWatcher.HAS_EYEBLOSSOM_WATCHER, weight = 4, minGroupSize = 1, maxGroupSize = 2))

    /** Firefly Buddy: a lamp that keeps the day plants around it awake at night. */
    val FIREFLY_BUDDY = plant("firefly_buddy", ::FireflyBuddy, width = 0.7f, height = 0.8f, eyeHeight = FireflyBuddy.EYE_HEIGHT,
        sunCost = FireflyBuddy.SUN_COST,
        attributes = Plant.Companion.PlantAttributes(maxHealth = FireflyBuddy.MAX_HEALTH),
        spawnRules = SpawnPlacements.SpawnPredicate(FireflyBuddy::checkFireflyBuddySpawnRules),
        wild = WildSpawn(FireflyBuddy.HAS_FIREFLY_BUDDY, weight = 4, minGroupSize = 1, maxGroupSize = 2))
    // endregion

    // region Zombies
    /** Bedsheet Ghost: walks through plants, and the first hit goes through it; an Eyeblossom Watcher spoils both tricks. */
    val BEDSHEET_GHOST = zombie("bedsheet_ghost", ::BedsheetGhost,
        attributes = { PazZombie.Companion.PazZombieAttributes(maxHealth = BedsheetGhost.MAX_HEALTH) },
        wild = WildSpawn(biomes("zombie/has_bedsheet_ghost"), weight = 20, minGroupSize = 1, maxGroupSize = 2))

    /** Lantern Keeper: zombies around its lantern are faster; without it the Keeper gets lost. */
    val LANTERN_KEEPER = zombie("lantern_keeper", ::LanternKeeper,
        attributes = { PazZombie.Companion.PazZombieAttributes(maxHealth = LanternKeeper.MAX_HEALTH, movementSpeed = LanternKeeper.SPEED) },
        wild = WildSpawn(biomes("zombie/has_lantern_keeper"), weight = 12))

    /** Scarecrow Lord, a boss: calls crows and hides among straw doubles of himself. */
    val SCARECROW_LORD = zombie("scarecrow_lord", ::ScarecrowLord,
        width = ScarecrowLord.WIDTH, height = ScarecrowLord.HEIGHT, eyeHeight = ScarecrowLord.EYE_HEIGHT,
        attributes = {
            PazZombie.Companion.PazZombieAttributes(maxHealth = ScarecrowLord.MAX_HEALTH, armor = ScarecrowLord.ARMOR,
                attackDamage = ScarecrowLord.DAMAGE, movementSpeed = ScarecrowLord.SPEED, attackRange = 2.0, stepHeight = 1.0,
                knockbackResistance = 0.4, explosionKnockbackResistance = 0.3)
        },
        spawnRules = SpawnPlacements.SpawnPredicate(SquadSpawnPlacements::checkScarecrowLordSpawnRules),
        wild = WildSpawn(biomes("zombie/has_scarecrow_lord"), weight = 1))

    /** Zombie Crow: comes when the Scarecrow Lord calls. */
    val ZOMBIE_CROW = zombie("zombie_crow", ::ZombieCrow, width = 0.5f, height = 0.6f, eyeHeight = 0.4f,
        attributes = {
            PazZombie.Companion.PazZombieAttributes(maxHealth = ZombieCrow.MAX_HEALTH, flyingSpeed = ZombieCrow.FLYING_SPEED,
                followRange = ZombieCrow.SIGHT)
        })
    // endregion

    // region Projectiles
    /** The Corn Cannon's corn cob rocket. */
    val CORN_COB: DeferredHolder<EntityType<*>, EntityType<CornCob>> = projectile("corn_cob", ::CornCob, 0.5f, 0.5f)
    // endregion

    fun register(modBus: IEventBus) {
        ENTITY_TYPES.register(modBus)
        modBus.addListener(EntityAttributeCreationEvent::class.java) { event ->
            plantEntries.forEach { event.put(it.type.get(), it.attributes.apply(Mob.createMobAttributes()).build()) }
            zombieEntries.forEach { event.put(it.type.get(), it.attributes().apply(Mob.createMobAttributes()).build()) }
        }
        // Common setup runs in parallel across mods; the config map is not thread-safe.
        modBus.addListener(FMLCommonSetupEvent::class.java) { event ->
            event.enqueueWork {
                plantEntries.forEach { entry ->
                    val id = "${PazMain.MODID}:${entry.name}"
                    PazConfig.registerDefaultSunCost(id, entry.sunCost)
                    entry.entityLimit?.let { PazConfig.registerDefaultEntityLimit(id, it) }
                }
            }
        }
        // On the ground like the original's plants: without a rule, a structure's spawn_overrides
        // (the Garden Shack) place the plant anywhere in its piece, on the roof or in the water.
        modBus.addListener(RegisterSpawnPlacementsEvent::class.java) { event ->
            plantEntries.forEach { entry ->
                @Suppress("UNCHECKED_CAST")
                val type = entry.type.get() as EntityType<Plant>
                event.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    entry.spawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE)
                // biome spawn lists, read later by PazSpawnsBiomeModifier when a server starts
                entry.wild?.let { PazSpawnPlacements.addBiomeSpawn(it.biomes, type, it.weight, it.minGroupSize, it.maxGroupSize) }
            }
            zombieEntries.forEach { entry ->
                @Suppress("UNCHECKED_CAST")
                val type = entry.type.get() as EntityType<PazZombie>
                event.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                    entry.spawnRules, RegisterSpawnPlacementsEvent.Operation.REPLACE)
                entry.wild?.let { PazSpawnPlacements.addBiomeSpawn(it.biomes, type, it.weight, it.minGroupSize, it.maxGroupSize, MobCategory.MONSTER) }
            }
        }
    }

    /** Seed packets of our plants, appended to the original plant list in the creative tabs. */
    fun addSeedPackets(output: CreativeModeTab.Output) {
        plantEntries.forEach { output.accept(SeedPacketItem.stackFor(it.type.get())) }
    }

    /** A projectile, sized like the original's (`PazEntities.registerProjectile`: no eye height). */
    private fun <T : net.minecraft.world.entity.Entity> projectile(
        name: String,
        factory: EntityType.EntityFactory<T>,
        width: Float,
        height: Float,
    ): DeferredHolder<EntityType<*>, EntityType<T>> = ENTITY_TYPES.register(name) { id ->
        EntityType.Builder.of(factory, MobCategory.MISC)
            .sized(width, height)
            .eyeHeight(0f)
            .build(ResourceKey.create(Registries.ENTITY_TYPE, id))
    }

    /** A biome tag of ours; not kept in the zombie's own class, whose initializer runs PazZombie's. */
    private fun biomes(tag: String): TagKey<Biome> = TagKey.create(Registries.BIOME, pazResource(tag))

    /** A zombie the size of the Browncoat, registered like the original's (`PazEntities.registerZombie`). */
    private fun <T : PazZombie> zombie(
        name: String,
        factory: EntityType.EntityFactory<T>,
        width: Float = 0.6f,
        height: Float = 1.95f,
        eyeHeight: Float = 1.74f,
        attributes: () -> PazZombie.Companion.PazZombieAttributes = { PazZombie.Companion.PazZombieAttributes() },
        spawnRules: SpawnPlacements.SpawnPredicate<PazZombie> = SpawnPlacements.SpawnPredicate(SquadSpawnPlacements::checkNightSpawnRules),
        wild: WildSpawn? = null,
    ): DeferredHolder<EntityType<*>, EntityType<T>> {
        val holder = ENTITY_TYPES.register(name) { id ->
            EntityType.Builder.of(factory, MobCategory.MONSTER)
                .sized(width, height)
                .eyeHeight(eyeHeight)
                .clientTrackingRange(8)
                .ridingOffset(-0.7f)
                .notInPeaceful()
                .build(ResourceKey.create(Registries.ENTITY_TYPE, id))
        }
        zombieEntries += ZombieEntry(name, holder, attributes, spawnRules, wild)
        return holder
    }

    private fun <T : Plant> plant(
        name: String,
        factory: EntityType.EntityFactory<T>,
        width: Float = 0.6f,
        height: Float = 1.0f,
        eyeHeight: Float = height * 0.85f,
        sunCost: Int,
        attributes: Plant.Companion.PlantAttributes = Plant.Companion.PlantAttributes(),
        spawnRules: SpawnPlacements.SpawnPredicate<Plant> = SpawnPlacements.SpawnPredicate(Plant::checkPlantSpawnRules),
        wild: WildSpawn? = null,
        entityLimit: Int? = null,
        fireImmune: Boolean = false,
    ): DeferredHolder<EntityType<*>, EntityType<T>> {
        val holder = ENTITY_TYPES.register(name) { id ->
            // AMBIENT like the original's plants (PazEntities.registerPlant)
            EntityType.Builder.of(factory, MobCategory.AMBIENT)
                .canSpawnFarFromPlayer()
                .sized(width, height)
                .eyeHeight(eyeHeight)
                .apply { if (fireImmune) fireImmune() }
                .build(ResourceKey.create(Registries.ENTITY_TYPE, id))
        }
        plantEntries += PlantEntry(name, holder, sunCost, attributes, spawnRules, wild, entityLimit)
        return holder
    }
}
