package dev.efureev.sproutsquad.fixes

import com.mojang.authlib.GameProfile
import dev.efureev.sproutsquad.registry.SquadAttachments
import dev.efureev.sproutsquad.registry.SquadEntities
import joshxviii.plantz.PazBlocks
import joshxviii.plantz.PazComponents
import joshxviii.plantz.PazEntities
import joshxviii.plantz.PazItems
import joshxviii.plantz.block.entity.MailboxBlockEntity
import joshxviii.plantz.entity.Sun
import joshxviii.plantz.entity.blueprint_machines.LawnMower
import joshxviii.plantz.entity.blueprint_machines.LawnMowerHandle
import joshxviii.plantz.entity.plant.Marigold
import joshxviii.plantz.entity.plant.MarigoldColor
import joshxviii.plantz.entity.plant.Plant
import joshxviii.plantz.entity.plant.PlantTier
import joshxviii.plantz.inventory.AlmanacMenu
import joshxviii.plantz.item.RailGrinding
import joshxviii.plantz.item.RewardLetterItem
import joshxviii.plantz.item.SeedPacketItem
import joshxviii.plantz.item.component.AlmanacDataComponent
import joshxviii.plantz.raid.CompletedWave
import joshxviii.plantz.raid.GardenHeroRewards
import joshxviii.plantz.raid.WaveType
import net.minecraft.core.BlockPos
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.network.CommonListenerCookie
import net.minecraft.util.ProblemReporter
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EntitySpawnRequest
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.RailBlock
import net.minecraft.world.level.block.state.properties.RailShape
import net.minecraft.world.level.storage.TagValueInput
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import java.util.UUID

/**
 * GameTests for what came with the original's 1.5.2-1.6 (plant tiers, coloured Marigolds, reward letters, the Almanac,
 * rail grinding, the Lawn Mower's handle and redstone), where it meets our own changes.
 * Registered in [dev.efureev.sproutsquad.debug.SquadGameTests].
 */
object UpstreamPortGameTests {
    private fun clearAround(helper: GameTestHelper, radius: Double = 8.0) =
        helper.level.getEntitiesOfClass(Entity::class.java, AABB(helper.absolutePos(BlockPos.ZERO)).inflate(radius)) { it !is Player }.forEach { it.discard() }

    private fun <T : Plant> reload(helper: GameTestHelper, entity: T): T {
        val tag = entity.saveWithId()
        entity.discard()
        @Suppress("UNCHECKED_CAST")
        val loaded = EntityType.create(TagValueInput.create(ProblemReporter.DISCARDING, helper.level.registryAccess(), tag), helper.level, EntitySpawnRequest(EntitySpawnReason.LOAD, false)).orElseThrow() as T
        loaded.uuid = UUID.randomUUID()
        helper.level.addFreshEntity(loaded)
        return loaded
    }

    private fun serverPlayer(helper: GameTestHelper): ServerPlayer {
        val cookie = CommonListenerCookie.createInitial(GameProfile(UUID.randomUUID(), "sprout_almanac_test"), false)
        return ServerPlayer(helper.level.server, helper.level, cookie.gameProfile(), cookie.clientInformation())
    }

    /** A player whose connection takes what is sent to it (effects, stats). */
    private fun connectedPlayer(helper: GameTestHelper): ServerPlayer {
        val server = helper.level.server
        val cookie = CommonListenerCookie.createInitial(GameProfile(UUID.randomUUID(), "sprout_hero_test"), false)
        val player = ServerPlayer(server, helper.level, cookie.gameProfile(), cookie.clientInformation())
        val connection = net.minecraft.network.Connection(net.minecraft.network.protocol.PacketFlow.SERVERBOUND)
        io.netty.channel.embedded.EmbeddedChannel(connection)
        net.minecraft.server.network.ServerGamePacketListenerImpl(server, connection, player, cookie)
        return player
    }

    /** A tier raises the health; a hurt plant of a high tier is as hurt after a reload, and its seed packet keeps the tier. */
    fun tierSurvivesReload(helper: GameTestHelper) {
        val plant = helper.spawn(PazEntities.WALL_NUT, BlockPos(0, 1, 0))
        val base = plant.maxHealth
        plant.tier = PlantTier.TIER_3
        helper.assertTrue(plant.maxHealth > base && plant.health == plant.maxHealth, "tier 3 has ${plant.health}/${plant.maxHealth} health, tier 1 has $base")
        val shown = plant.displayName!!.string
        helper.assertTrue(shown.split(PlantTier.TIER_3.title.string).size == 2, "the name shows the tier not once: $shown")
        val hurt = plant.maxHealth - 1f
        plant.health = hurt
        val loaded = reload(helper, plant)
        helper.assertTrue(loaded.tier == PlantTier.TIER_3, "the tier is ${loaded.tier} after a reload")
        helper.assertTrue(loaded.health == hurt, "a reload changed the health from $hurt to ${loaded.health}")

        clearAround(helper)
        val dug = helper.spawn(PazEntities.WALL_NUT, BlockPos(0, 1, 0)).apply { tier = PlantTier.TIER_4 }
        dug.dropAsSeedPacketItem(force = true)
        val packet = helper.level.getEntitiesOfClass(ItemEntity::class.java, AABB(helper.absolutePos(BlockPos.ZERO)).inflate(4.0)).map { it.item }.firstOrNull { it.`is`(PazItems.SEED_PACKET) }
        val tier = packet?.get(DataComponents.ENTITY_DATA)?.copyTagWithoutId()?.getInt("tier")?.orElse(0)
        helper.assertTrue(tier == PlantTier.TIER_4.ordinal, "the seed packet of a tier 4 plant holds tier $tier")
        clearAround(helper)
        helper.succeed()
    }

    /** Every plant of the fork has growth of its own, not the original's placeholder, and is in the Almanac. */
    fun ownPlantsHaveAffinity(helper: GameTestHelper) {
        val plants = listOf(SquadEntities.POTLING, SquadEntities.NEEDLE_SPRUCE, SquadEntities.POPPY_RATTLE, SquadEntities.DOUBLE_SUNFLOWER, SquadEntities.CORN_CANNON).map { it.get() }
        val registry = helper.level.registryAccess().lookupOrThrow(joshxviii.plantz.PazRegistries.PLANT_AFFINITY)
        val problems = plants.flatMap { type ->
            val key = EntityType.getKey(type)
            listOfNotNull(
                "no affinity for $key".takeIf { registry.get(ResourceKey.create(joshxviii.plantz.PazRegistries.PLANT_AFFINITY, key)).isEmpty },
                "$key is not in the Almanac".takeIf { type !in AlmanacMenu.plantTypes() },
            )
        }
        helper.assertTrue(problems.isEmpty(), problems.joinToString("; "))

        val sunflower = helper.spawn(SquadEntities.DOUBLE_SUNFLOWER.get(), BlockPos(0, 1, 0))
        val plain = sunflower.dropSun(helper.level)
        sunflower.tier = PlantTier.TIER_5
        val best = sunflower.dropSun(helper.level)
        val inWorld = helper.level.getEntitiesOfClass(Sun::class.java, AABB(helper.absolutePos(BlockPos.ZERO)).inflate(6.0)).sumOf { it.value }
        clearAround(helper)
        helper.assertTrue(best > plain && inWorld == plain + best, "a Double Sunflower makes $plain sun at tier 1, $best at tier 5, $inWorld lies there")
        helper.succeed()
    }

    /** A Marigold dyed in a world of an older version keeps its colour; so does its seed packet. */
    fun marigoldColorMigrates(helper: GameTestHelper) {
        val old = helper.spawn(PazEntities.MARIGOLD, BlockPos(0, 1, 0))
        old.setData(SquadAttachments.MARIGOLD_COLOR, DyeColor.BLUE.id)
        val loaded: Marigold = reload(helper, old)
        helper.assertTrue(loaded.color == MarigoldColor.BLUE, "a Marigold dyed blue in an older version is ${loaded.color}")
        helper.assertTrue(loaded.getExistingDataOrNull(SquadAttachments.MARIGOLD_COLOR) == null, "the old colour is still stored")
        loaded.color = MarigoldColor.PINK
        val again = reload(helper, loaded)
        helper.assertTrue(again.color == MarigoldColor.PINK, "the new colour went back to ${again.color}")
        val tag = CompoundTag().also { again.saveRetainedData(it) }
        val planted = PazEntities.MARIGOLD.create(helper.level, EntitySpawnReason.SPAWN_ITEM_USE)!!
        SeedPacketItem.stackFor(PazEntities.MARIGOLD, tag).get(DataComponents.ENTITY_DATA)!!.loadInto(planted)
        helper.assertTrue(planted.color == MarigoldColor.PINK, "the seed packet of a pink Marigold plants a ${planted.color} one")
        clearAround(helper)
        helper.succeed()
    }

    /** A special wave pays with a letter, a common one with things; every letter opens once and holds something. */
    fun rewardLetters(helper: GameTestHelper) {
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.setPos(Vec3.atBottomCenterOf(helper.absolutePos(BlockPos(0, 1, 0))))
        val problems = mutableListOf<String>()
        for (wave in WaveType.entries.filter { it != WaveType.DEFAULT }) {
            val letter = RewardLetterItem.create(CompletedWave(wave), 3)
            val table = letter.get(PazComponents.REWARD_LETTER_DATA)!!.lootTables.single()
            val key = ResourceKey.create(Registries.LOOT_TABLE, table)
            if (helper.level.server.reloadableRegistries().getLootTable(key) === LootTable.EMPTY) problems += "$wave: no loot table $table"
            letter.count = 2
            player.setItemInHand(InteractionHand.MAIN_HAND, letter)
            letter.use(helper.level, player, InteractionHand.MAIN_HAND)
            if (letter.count != 1) problems += "$wave: ${letter.count} of 2 letters left after opening one"
            val got = helper.level.getEntitiesOfClass(ItemEntity::class.java, player.boundingBox.inflate(3.0))
            if (got.none { !it.item.isEmpty }) problems += "$wave: the letter is empty"
            got.forEach { it.discard() }
        }
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY)
        helper.assertTrue(problems.isEmpty(), problems.joinToString("; "))

        val pos = BlockPos(0, 2, 0)
        helper.setBlock(pos.below(), Blocks.STONE)
        helper.setBlock(pos, PazBlocks.MAILBOX)
        val mailbox = helper.getBlockEntity(pos, MailboxBlockEntity::class.java)
        val hero = connectedPlayer(helper)
        fun collect(wave: WaveType): List<ItemStack> {
            GardenHeroRewards.setPlayerRewards(hero, listOf(CompletedWave(wave)))
            helper.assertTrue(mailbox.tryToGetMail(hero), "no reward for $wave")
            repeat(200) { MailboxBlockEntity.tick(helper.level, helper.absolutePos(pos), helper.getBlockState(pos), mailbox) }
            val items = helper.level.getEntitiesOfClass(ItemEntity::class.java, AABB(helper.absolutePos(pos)).inflate(4.0))
            return items.map { it.item }.also { items.forEach { it.discard() } }
        }
        val special = collect(WaveType.WINTER_WONDERLAND)
        val common = collect(WaveType.DEFAULT)
        helper.setBlock(pos, Blocks.AIR)
        helper.setBlock(pos.below(), Blocks.AIR)
        clearAround(helper)
        helper.assertTrue(special.count { it.`is`(PazItems.REWARD_LETTER) } == 1, "a special wave paid ${special.joinToString()}")
        helper.assertTrue(common.isNotEmpty() && common.none { it.`is`(PazItems.REWARD_LETTER) }, "a common wave paid ${common.joinToString()}")
        helper.succeed()
    }

    /** What a player put into the Almanac is there when they open it again, with every plant in its own place. */
    fun almanacKeepsPackets(helper: GameTestHelper) {
        val player = serverPlayer(helper)
        player.setItemInHand(InteractionHand.MAIN_HAND, PazItems.ALMANAC.defaultInstance.also { it.set(PazComponents.ALMANAC_DATA, AlmanacDataComponent(owner = player.uuid, ownerName = "sprout")) })
        val types = listOf(PazEntities.MARIGOLD, SquadEntities.CORN_CANNON.get())
        types.forEachIndexed { i, type -> player.inventory.setItem(9 + i, SeedPacketItem.stackFor(type).copyWithCount(2)) }
        val menu = AlmanacMenu(1, player.inventory, 0)
        types.indices.forEach { i ->
            val slot = menu.slots.indexOfFirst { it.container === player.inventory && it.containerSlot == 9 + i }
            menu.quickMoveStack(player, slot)
        }
        helper.assertTrue(types.indices.all { player.inventory.getItem(9 + it).count == 1 }, "the Almanac did not take one packet of each stack")
        val again = AlmanacMenu(2, player.inventory, 0)
        val held = again.plantTypes.indices.filter { !again.selectedItem(it)!!.isEmpty }.map { again.plantTypes[it] to SeedPacketItem.typeFromStack(again.selectedItem(it)!!) }
        helper.assertTrue(held.all { it.first == it.second } && held.map { it.first }.toSet() == types.toSet(), "the Almanac holds ${held.map { EntityType.getKey(it.first) }}")
        val stranger = serverPlayer(helper).also { it.setItemInHand(InteractionHand.MAIN_HAND, player.mainHandItem.copy()) }
        helper.assertTrue(AlmanacMenu(3, stranger.inventory, 0).readOnly, "a stranger may take from another player's Almanac")
        helper.succeed()
    }

    /** Skates carry their wearer along a rail, round a bend, and let go at its end; without a rail nothing happens. */
    fun skatesGrindRails(helper: GameTestHelper) {
        for (x in 1..4) {
            helper.setBlock(BlockPos(x, 0, 0), Blocks.STONE)
            helper.setBlock(BlockPos(x, 1, 0), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, if (x == 4) RailShape.SOUTH_WEST else RailShape.EAST_WEST))
        }
        for (z in 1..2) {
            helper.setBlock(BlockPos(4, 0, z), Blocks.STONE)
            helper.setBlock(BlockPos(4, 1, z), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.NORTH_SOUTH))
        }
        val rider = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, BlockPos(1, 1, 0))
        rider.setPos(rider.x, helper.absolutePos(BlockPos(1, 1, 0)).y + 0.125, rider.z)
        rider.deltaMovement = Vec3(0.3, 0.0, 0.0)
        val started = RailGrinding.tick(rider)
        rider.setItemSlot(EquipmentSlot.FEET, ItemStack(PazItems.ROLLER_SKATES))
        var steps = 0
        while (steps < 60 && RailGrinding.tick(rider)) steps++
        val end = helper.relativeVec(rider.position())
        val grinding = RailGrinding.isGrinding(rider)
        clearAround(helper)
        for (x in 1..4) for (z in 0..2) for (y in 1 downTo 0) helper.setBlock(BlockPos(x, y, z), Blocks.AIR)
        helper.assertTrue(!started, "a zombie without skates grinds the rail")
        helper.assertTrue(steps in 3..59, "the grind lasted $steps ticks")
        helper.assertTrue(BlockPos.containing(end) == BlockPos(4, 1, 2), "the grind ended at $end, not at the end of the rail")
        helper.assertTrue(!grinding, "still grinding past the end of the rail")
        helper.succeed()
    }

    /** With a redstone signal the mower drives off by itself, mows grass and hurts zombies, and spares plants and pets. */
    fun mowerDrivesOnRedstone(helper: GameTestHelper) {
        for (x in 0..6) for (z in 0..2) helper.setBlock(BlockPos(x, 0, z), Blocks.GRASS_BLOCK)
        helper.setBlock(BlockPos(0, 0, 1), Blocks.REDSTONE_BLOCK)
        helper.setBlock(BlockPos(2, 1, 1), Blocks.SHORT_GRASS)
        val mower = helper.spawn(PazEntities.LAWN_MOWER, BlockPos(0, 1, 1))
        listOf(mower::setYRot, mower::setYBodyRot, mower::setYHeadRot).forEach { it(-90f) } // towards +x
        val zombie = helper.spawnWithNoFreeWill(PazEntities.ALL_STAR, BlockPos(4, 1, 1))
        val plant = helper.spawn(PazEntities.SUNFLOWER, BlockPos(3, 1, 0))
        plant.setPos(mower.position().add(2.0, 0.0, 0.4))
        helper.startSequence()
            .thenWaitUntil {
                helper.assertTrue(mower.isAutoMowing, "the signal does not start the mower")
                helper.assertTrue(helper.getBlockState(BlockPos(2, 1, 1)).isAir, "the grass still stands")
                helper.assertTrue(zombie.health < zombie.maxHealth, "the zombie is not hurt")
            }
            .thenExecute {
                val hurt = plant.health < plant.maxHealth
                clearAround(helper, 12.0)
                for (x in 0..6) for (z in 0..2) for (y in 1 downTo 0) helper.setBlock(BlockPos(x, y, z), Blocks.AIR)
                helper.assertTrue(!hurt, "the mower hurt a plant")
            }
            .thenSucceed()
    }

    /** A player takes the mower by its handle and it follows them; it lets go when they are far away. */
    fun mowerFollowsItsHandle(helper: GameTestHelper) {
        for (x in 0..6) for (z in 0..2) helper.setBlock(BlockPos(x, 0, z), Blocks.GRASS_BLOCK)
        val mower: LawnMower = helper.spawn(PazEntities.LAWN_MOWER, BlockPos(1, 1, 1))
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.setPos(mower.position().add(1.5, 0.0, 0.0))
        helper.level.addFreshEntity(player)
        fun handles() = helper.level.getEntitiesOfClass(LawnMowerHandle::class.java, AABB(helper.absolutePos(BlockPos.ZERO)).inflate(12.0))
        lateinit var start: Vec3
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(handles().size == 1, "the mower has ${handles().size} handles") }
            .thenExecute {
                handles().single().interact(player, InteractionHand.MAIN_HAND, Vec3.ZERO)
                helper.assertTrue(mower.isGrabbed && LawnMower.isGrabbedBy(player), "the handle was not taken")
                start = mower.position()
                player.setPos(mower.position().add(4.0, 0.0, 0.0))
            }
            .thenWaitUntil { helper.assertTrue(mower.x - start.x > 1.0, "the mower moved ${mower.x - start.x} blocks after its player") }
            .thenExecute { player.setPos(mower.position().add(0.0, 0.0, LawnMower.MAX_GRAB_RANGE * 2)) }
            .thenWaitUntil { helper.assertTrue(!mower.isGrabbed, "the mower is still held from far away") }
            .thenExecute {
                mower.discard()
                helper.assertTrue(handles().isEmpty(), "the handle stays without its mower")
                player.discard()
                clearAround(helper, 12.0)
                for (x in 0..6) for (z in 0..2) helper.setBlock(BlockPos(x, 0, z), Blocks.AIR)
            }
            .thenSucceed()
    }

    /** Leaving the game takes a worn plant along with the player: saved once, with no seed packet left behind (endless seeds). */
    fun wornPlantLeavesWithItsPlayer(helper: GameTestHelper) {
        val level = helper.level
        val at = Vec3.atBottomCenterOf(helper.absolutePos(BlockPos(0, 1, 0)))
        fun packets() = level.getEntitiesOfClass(ItemEntity::class.java, AABB(helper.absolutePos(BlockPos.ZERO)).inflate(8.0)) { it.item.`is`(PazItems.SEED_PACKET) }
        fun wearing(): Pair<ServerPlayer, Plant> {
            val player = connectedPlayer(helper)
            player.setPos(at)
            player.setItemSlot(EquipmentSlot.HEAD, ItemStack(PazItems.PLANT_POT_HELMET))
            val plant = helper.spawn(PazEntities.SUNFLOWER, BlockPos(0, 1, 0))
            helper.assertTrue(plant.attachToEntity(player), "the Sunflower was not put on")
            return player to plant
        }

        val (leaving, plant) = wearing()
        val saved = net.minecraft.world.level.storage.TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess())
        leaving.saveWithoutId(saved) // PlayerList.remove: the save first, then the removal
        leaving.remove(Entity.RemovalReason.UNLOADED_WITH_PLAYER)
        helper.assertTrue(!saved.buildResult().getCompoundOrEmpty("sproutsquad:AttachedPlant").isEmpty, "the plant was not saved with its player")
        helper.assertTrue(packets().isEmpty(), "leaving the game dropped the worn plant as a seed packet too")
        helper.assertTrue(plant.isRemoved, "the worn plant stayed in the world without its player")

        val (gone, _) = wearing()
        gone.remove(Entity.RemovalReason.KILLED)
        helper.assertTrue(packets().size == 1, "a player gone for good left ${packets().size} seed packets of the worn plant")
        clearAround(helper)
        helper.succeed()
    }

    /** Brains: from a zombie a plant killed at times, never from one that died by itself, never from a robot. */
    fun brainsDrop(helper: GameTestHelper) {
        val level = helper.level
        val plant = helper.spawnWithNoFreeWill(PazEntities.PEA_SHOOTER, BlockPos(2, 1, 0))
        fun drops(type: EntityType<out net.minecraft.world.entity.LivingEntity>, killer: Plant?): Int {
            val zombie = type.create(level, EntitySpawnReason.COMMAND)!!
            zombie.setPos(Vec3.atBottomCenterOf(helper.absolutePos(BlockPos(0, 1, 0))))
            val source = killer?.let { level.damageSources().mobAttack(it) } ?: level.damageSources().generic()
            repeat(1500) { joshxviii.plantz.entity.zombie.PazZombie.brainDropChance(zombie, level, source) }
            val items = level.getEntitiesOfClass(ItemEntity::class.java, zombie.boundingBox.inflate(4.0)) { it.item.`is`(PazItems.BRAIN) }
            return items.sumOf { it.item.count }.also { items.forEach { it.discard() } }
        }
        val fromBrowncoat = drops(PazEntities.BROWN_COAT, plant)
        val fromAccident = drops(PazEntities.BROWN_COAT, null)
        val fromRobot = drops(PazEntities.ROBO_ZOMBIE, plant)
        clearAround(helper)
        helper.assertTrue(fromBrowncoat in 5..50, "1500 Browncoats dropped $fromBrowncoat brains")
        helper.assertTrue(fromAccident == 0 && fromRobot == 0, "$fromAccident brains without a killer, $fromRobot from robots")
        helper.succeed()
    }
}
