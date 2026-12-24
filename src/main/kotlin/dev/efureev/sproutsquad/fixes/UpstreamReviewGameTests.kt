package dev.efureev.sproutsquad.fixes

import com.mojang.authlib.GameProfile
import dev.efureev.sproutsquad.registry.SquadEntities
import joshxviii.plantz.PazBlocks
import joshxviii.plantz.PazComponents
import joshxviii.plantz.PazConfig
import joshxviii.plantz.PazEntities
import joshxviii.plantz.PazItems
import joshxviii.plantz.PazTags
import joshxviii.plantz.api.getAlmanacManager
import joshxviii.plantz.entity.PlantPotMinecart
import joshxviii.plantz.entity.plant.Plant
import joshxviii.plantz.entity.plant.PlantTier
import joshxviii.plantz.entity.plant.pumpkinSeedInteraction
import joshxviii.plantz.entity.zombie.Imp
import joshxviii.plantz.entity.zombie.ImpVariant
import joshxviii.plantz.inventory.AlmanacMenu
import joshxviii.plantz.item.RailGrinding
import joshxviii.plantz.item.SeedPacketItem
import joshxviii.plantz.item.component.AlmanacDataComponent
import joshxviii.plantz.item.component.LetterDataComponent
import joshxviii.plantz.raid.PazZombieGroupData
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.nbt.CompoundTag
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.network.CommonListenerCookie
import net.minecraft.util.ProblemReporter
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EntitySpawnRequest
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.EntityTypes
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.item.ItemEntity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.component.TypedEntityData
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.CraftingRecipe
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.DispenserBlock
import net.minecraft.world.level.block.RailBlock
import net.minecraft.world.level.block.state.properties.RailShape
import net.minecraft.world.level.gamerules.GameRules
import net.minecraft.world.level.storage.TagValueInput
import net.minecraft.world.level.storage.TagValueOutput
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.Vec3
import net.neoforged.neoforge.common.util.FakePlayerFactory
import java.util.UUID

/**
 * GameTests for what the review of the original's 1.5.2-1.6 found (docs/en/UPSTREAM.md, the table of fixed bugs).
 * Registered in [dev.efureev.sproutsquad.debug.SquadGameTests].
 */
object UpstreamReviewGameTests {
    private fun clearAround(helper: GameTestHelper, radius: Double = 8.0) =
        helper.level.getEntitiesOfClass(Entity::class.java, AABB(helper.absolutePos(BlockPos.ZERO)).inflate(radius)) { it !is Player }.forEach { it.discard() }

    private fun serverPlayer(helper: GameTestHelper): ServerPlayer {
        val cookie = CommonListenerCookie.createInitial(GameProfile(UUID.randomUUID(), "sprout_review_test"), false)
        return ServerPlayer(helper.level.server, helper.level, cookie.gameProfile(), cookie.clientInformation())
    }

    private fun fakePlayer(helper: GameTestHelper, mode: GameType = GameType.SURVIVAL) =
        FakePlayerFactory.get(helper.level, GameProfile(UUID.randomUUID(), "review-player")).also { it.setGameMode(mode) }

    // region the Almanac

    private fun almanacOf(player: Player): ItemStack =
        PazItems.ALMANAC.defaultInstance.also { it.set(PazComponents.ALMANAC_DATA, AlmanacDataComponent(owner = player.uuid, ownerName = "sprout")) }

    private fun packetsOf(helper: GameTestHelper, player: Player): List<EntityType<*>?> =
        helper.level.server.getAlmanacManager().get(player.uuid).seedPackets.filter { !it.isEmpty }.map(SeedPacketItem::typeFromStack)

    private fun fill(helper: GameTestHelper, player: Player, type: EntityType<*>) {
        val menu = AlmanacMenu(1, player.inventory, 0)
        val place = menu.plantTypes.indexOf(type)
        helper.level.server.getAlmanacManager().setSeedPackets(player.uuid, List(place + 1) { if (it == place) SeedPacketItem.stackFor(type) else ItemStack.EMPTY })
    }

    /** Another Almanac moved into the hand with the menu open: the menu stays with the one it was opened on, and closes. */
    fun almanacStaysWithTheOpenedOne(helper: GameTestHelper) {
        val owner = serverPlayer(helper)
        val reader = serverPlayer(helper)
        listOf(owner to PazEntities.MARIGOLD, reader to PazEntities.CACTUS).forEach { (player, type) ->
            player.setItemInHand(InteractionHand.MAIN_HAND, almanacOf(player))
            fill(helper, player, type)
        }
        fun open(inHand: ItemStack, spare: ItemStack): AlmanacMenu {
            reader.inventory.clearContent()
            reader.setItemInHand(InteractionHand.MAIN_HAND, inHand)
            reader.inventory.setItem(9, spare)
            return AlmanacMenu(2, reader.inventory, 0)
        }
        fun AlmanacMenu.swapHeld() {
            val slot = slots.indexOfFirst { it.container === reader.inventory && it.containerSlot == 9 }
            clicked(slot, reader.inventory.selectedSlot, ContainerInput.SWAP, reader)
        }

        // the owner's Almanac opened to read, the reader's own swapped in
        val reading = open(almanacOf(owner), almanacOf(reader))
        helper.assertTrue(reading.readOnly && reading.stillValid(reader), "the owner's Almanac does not open to read")
        reading.swapHeld()
        val place = reading.plantTypes.indexOf(PazEntities.MARIGOLD)
        reading.clicked(AlmanacMenu.TAKE_BASE.let { place }, 0, ContainerInput.PICKUP, reader)
        reading.clickMenuButton(reader, AlmanacMenu.TAKE_BASE + place)
        helper.assertTrue(reading.carried.isEmpty, "the owner's packets came out of an Almanac swapped into the hand")
        helper.assertTrue(!reading.stillValid(reader), "the menu stays open on another Almanac")

        // the reader's own opened, the owner's swapped in; a click with something on the cursor saves
        val own = open(almanacOf(reader), almanacOf(owner))
        own.swapHeld()
        own.setCarried(ItemStack(Items.STICK))
        own.clicked(0, 0, ContainerInput.PICKUP, reader)
        helper.assertTrue(packetsOf(helper, owner) == listOf(PazEntities.MARIGOLD), "the owner's Almanac now holds ${packetsOf(helper, owner)}")

        // the owner empties the book while the reader still looks at it
        val stale = open(almanacOf(owner), ItemStack.EMPTY)
        helper.level.server.getAlmanacManager().setSeedPackets(owner.uuid, listOf())
        stale.setCarried(ItemStack(Items.STICK))
        stale.clicked(0, 0, ContainerInput.PICKUP, reader)
        helper.assertTrue(packetsOf(helper, owner).isEmpty(), "packets the owner took out are back in the Almanac")
        helper.assertTrue(packetsOf(helper, reader) == listOf(PazEntities.CACTUS), "the reader's Almanac holds ${packetsOf(helper, reader)}")
        helper.succeed()
    }

    // endregion

    // region planting

    /** A dispenser puts one plant into a Minecart with Plant Pot, and none over the plant limit, not even a hidden one. */
    fun dispenserFillsACartOnce(helper: GameTestHelper) {
        val limits = PazConfig.server.customPlantEntityLimits
        val key = BuiltInRegistries.ENTITY_TYPE.getKey(PazEntities.PUFF_SHROOM).toString()
        val saved = limits[key]
        val dispenserPos = BlockPos(0, 2, 0)
        val front = dispenserPos.east()
        helper.setBlock(dispenserPos, Blocks.DISPENSER.defaultBlockState().setValue(DispenserBlock.FACING, Direction.EAST))
        helper.setBlock(dispenserPos.above(), PazBlocks.SUN_BATTERY_BLOCK)
        helper.setBlock(front.below(), Blocks.GRASS_BLOCK)
        val player = fakePlayer(helper)
        player.snapTo(Vec3.atBottomCenterOf(helper.absolutePos(BlockPos(0, 1, 3))), 0f, 0f)
        helper.level.addNewPlayer(player)
        fun dispense(): Boolean {
            val packet = SeedPacketItem.stackFor(PazEntities.PUFF_SHROOM).also { it.remove(PazComponents.SUN_COST) } // the battery has no sun
            return SeedPacketItem.tryPlantFromDispenser(helper.level, packet, helper.absolutePos(dispenserPos), helper.absolutePos(front), Direction.EAST, Direction.EAST)
        }
        try {
            val cart: PlantPotMinecart = helper.spawn(PazEntities.PLANT_POT_MINECART, front)
            limits[key] = 0
            helper.assertTrue(!dispense() && cart.passengers.isEmpty(), "a plant over the limit is in the cart (${cart.passengers.size})")
            if (saved != null) limits[key] = saved else limits.remove(key)
            helper.assertTrue(dispense() && cart.passengers.size == 1, "the dispenser did not plant into the cart")
            helper.assertTrue(!dispense() && cart.passengers.size == 1, "${cart.passengers.size} plants in one cart")
        } finally {
            if (saved != null) limits[key] = saved else limits.remove(key)
            clearAround(helper)
            helper.level.removePlayerImmediately(player, Entity.RemovalReason.DISCARDED)
            for (p in listOf(dispenserPos.above(), dispenserPos, front.below())) helper.setBlock(p, Blocks.AIR)
        }
        helper.succeed()
    }

    /** One plant to a block, a tall one too; nor next to a plant wider than its block. */
    fun onePlantPerBlock(helper: GameTestHelper) {
        val spot = BlockPos(1, 1, 1)
        for (x in 0..2) for (z in 0..2) helper.setBlock(BlockPos(x, 0, z), Blocks.GRASS_BLOCK)
        val player = fakePlayer(helper, GameType.CREATIVE)
        player.snapTo(Vec3.atBottomCenterOf(helper.absolutePos(spot.above(3))), 0f, 0f)
        fun plant(type: EntityType<*>, at: BlockPos = spot): Boolean = SeedPacketItem.tryPlant(helper.level, player, SeedPacketItem.stackFor(type),
            helper.absolutePos(at), Direction.UP, Direction.NORTH) === InteractionResult.SUCCESS
        val problems = mutableListOf<String>()
        listOf(PazEntities.SUNFLOWER, PazEntities.POTATO_MINE).forEach { small ->
            if (!plant(small)) problems += "${EntityType.getKey(small)} was not planted"
            if (plant(SquadEntities.NEEDLE_SPRUCE.get())) problems += "a Needle Spruce was planted onto ${EntityType.getKey(small)}"
            clearAround(helper)
            if (!plant(SquadEntities.NEEDLE_SPRUCE.get())) problems += "a Needle Spruce was not planted"
            if (plant(small)) problems += "${EntityType.getKey(small)} was planted into a Needle Spruce"
            clearAround(helper)
        }
        if (!plant(SquadEntities.CORN_CANNON.get())) problems += "a Corn Cannon was not planted"
        if (plant(PazEntities.SUNFLOWER, spot.east())) problems += "a Sunflower was planted into the side of a Corn Cannon"
        clearAround(helper)
        // side by side is fine
        if (!plant(PazEntities.SUNFLOWER) || !plant(SquadEntities.NEEDLE_SPRUCE.get(), spot.east())) problems += "neighbours are refused"
        clearAround(helper)
        for (x in 0..2) for (z in 0..2) helper.setBlock(BlockPos(x, 0, z), Blocks.AIR)
        helper.assertTrue(problems.isEmpty(), problems.joinToString("; "))
        helper.succeed()
    }

    /** A plant planted into a Pumpkin keeps the tier of its packet, and the Pumpkin that comes off keeps its own. */
    fun tierInAPumpkin(helper: GameTestHelper) {
        val pos = BlockPos(0, 1, 0)
        fun packet(tier: PlantTier) = SeedPacketItem.stackFor(PazEntities.SUNFLOWER, CompoundTag().apply { putInt("tier", tier.ordinal) })
        val problems = mutableListOf<String>()
        for ((packetTier, pumpkinTier) in listOf(PlantTier.TIER_3 to PlantTier.TIER_1, PlantTier.TIER_1 to PlantTier.TIER_5)) {
            val pumpkin = helper.spawn(PazEntities.PUMPKIN, pos).apply { tier = pumpkinTier }
            pumpkin.pumpkinSeedInteraction(packet(packetTier), false, fakePlayer(helper, GameType.CREATIVE))
            val plant = helper.level.getEntitiesOfClass(Plant::class.java, AABB(helper.absolutePos(pos)).inflate(1.0)) { it.type == PazEntities.SUNFLOWER }.singleOrNull()
            if (plant?.tier != packetTier) problems += "a $packetTier packet in a $pumpkinTier Pumpkin gave ${plant?.tier}"
            fun drop() = helper.level.getEntitiesOfClass(ItemEntity::class.java, AABB(helper.absolutePos(pos)).inflate(3.0)).map { it.item }
                .firstOrNull { it.`is`(PazItems.SEED_PACKET) }?.get(DataComponents.ENTITY_DATA)?.copyTagWithoutId()?.getInt("tier")?.orElse(0)
            plant?.restorePumpkinFromArmor(asItem = true)
            if (drop() != pumpkinTier.ordinal) problems += "a dying plant dropped its $pumpkinTier Pumpkin with tier ${drop()}"
            helper.level.getEntitiesOfClass(ItemEntity::class.java, AABB(helper.absolutePos(pos)).inflate(3.0)).forEach { it.discard() }
            plant?.removePumpkinArmor()
            if (drop() != pumpkinTier.ordinal) problems += "the $pumpkinTier Pumpkin came off with tier ${drop()}"
            clearAround(helper)
        }
        helper.assertTrue(problems.isEmpty(), problems.joinToString("; "))
        helper.succeed()
    }

    // endregion

    // region skates and the mower

    /** A skater moved away by an ender pearl or a command stays where it landed. */
    fun teleportEndsTheGrind(helper: GameTestHelper) {
        for (x in 1..8) {
            helper.setBlock(BlockPos(x, 0, 0), Blocks.STONE)
            helper.setBlock(BlockPos(x, 1, 0), Blocks.RAIL.defaultBlockState().setValue(RailBlock.SHAPE, RailShape.EAST_WEST))
        }
        val problems = mutableListOf<String>()
        for (away in listOf(Vec3(0.0, 3.0, 0.0), Vec3(5.0, 0.5, 2.0), Vec3(-1.0, 2.5, 2.0))) {
            val rider = helper.spawnWithNoFreeWill(EntityTypes.ZOMBIE, BlockPos(1, 1, 0))
            rider.setItemSlot(EquipmentSlot.FEET, ItemStack(PazItems.ROLLER_SKATES))
            rider.setPos(rider.x, helper.absolutePos(BlockPos(1, 1, 0)).y + 0.125, rider.z)
            rider.deltaMovement = Vec3(0.3, 0.0, 0.0)
            repeat(3) { if (!RailGrinding.tick(rider)) problems += "the grind did not start" }
            val target = rider.position().add(away)
            rider.setPos(target)
            val went = RailGrinding.tick(rider)
            if (went || rider.position().distanceTo(target) > 0.01) problems += "moved by $away, the rail pulled the skater back by ${rider.position().subtract(target)}"
            rider.discard()
        }
        for (x in 1..8) for (y in 1 downTo 0) helper.setBlock(BlockPos(x, y, 0), Blocks.AIR)
        helper.assertTrue(problems.isEmpty(), problems.joinToString("; "))
        helper.succeed()
    }

    /** The mower cuts only where its player may build, and by itself only where mobs may change the world. */
    fun mowerAsksForLeave(helper: GameTestHelper) {
        val pos = BlockPos(1, 1, 1)
        helper.setBlock(pos.below(), Blocks.FARMLAND)
        val rules = helper.level.gameRules
        val griefing = rules.get(GameRules.MOB_GRIEFING)
        val problems = mutableListOf<String>()
        fun cuts(player: Player?): Boolean {
            helper.setBlock(pos, Blocks.WHEAT)
            val mower = PazEntities.LAWN_MOWER.create(helper.level, EntitySpawnReason.COMMAND)!!
            mower.snapTo(Vec3.atBottomCenterOf(helper.absolutePos(pos)))
            mower.mowBlocks(helper.level, player)
            return helper.getBlockState(pos).isAir
        }
        try {
            if (!cuts(fakePlayer(helper))) problems += "a player's mower does not cut wheat"
            if (cuts(fakePlayer(helper, GameType.ADVENTURE))) problems += "a player in Adventure mode cut wheat"
            if (!cuts(null)) problems += "a mower on its own does not cut wheat"
            rules.set(GameRules.MOB_GRIEFING, false, helper.level.server)
            if (cuts(null)) problems += "a mower on its own cut wheat with mob griefing off"
            if (!cuts(fakePlayer(helper))) problems += "a player's mower does not cut wheat with mob griefing off"
        } finally {
            rules.set(GameRules.MOB_GRIEFING, griefing, helper.level.server)
            helper.setBlock(pos, Blocks.AIR)
            helper.setBlock(pos.below(), Blocks.AIR)
            clearAround(helper)
        }
        listOf(Blocks.LIGHT, Blocks.STRUCTURE_VOID).filter { it.defaultBlockState().`is`(PazTags.BlockTags.LAWN_MOWABLE) }
            .forEach { problems += "the mower cuts ${it.descriptionId}" }
        if (!Blocks.SHORT_GRASS.defaultBlockState().`is`(PazTags.BlockTags.LAWN_MOWABLE)) problems += "the mower does not cut grass"
        helper.assertTrue(problems.isEmpty(), problems.joinToString("; "))
        helper.succeed()
    }

    // endregion

    // region zombies and letters

    /** Browncoats of a raid or called by another zombie may be babies too, about one in twenty. */
    fun raidBrowncoatsMayBeBabies(helper: GameTestHelper) {
        val pos = helper.absolutePos(BlockPos(0, 1, 0))
        val difficulty = helper.level.getCurrentDifficultyAt(pos)
        fun babies(data: () -> PazZombieGroupData?) = (1..600).count {
            val zombie = PazEntities.BROWN_COAT.create(helper.level, EntitySpawnReason.EVENT)!!
            zombie.snapTo(Vec3.atBottomCenterOf(pos))
            zombie.finalizeSpawn(helper.level, difficulty, EntitySpawnReason.EVENT, data())
            zombie.isBaby
        }
        val called = babies { PazZombieGroupData(isCountedTowardRaidHealth = false) }
        helper.assertTrue(called in 5..80, "$called of 600 called Browncoats are babies")
        helper.assertTrue(babies { PazZombieGroupData(babies = true) } == 600, "a group of babies has grown-ups")
        helper.assertTrue(babies { PazZombieGroupData(babies = false) } == 0, "a group of grown-ups has babies")
        clearAround(helper)
        helper.succeed()
    }

    /** A pirate Imp saved by 0.2 with its barrel already gone does not get it back. */
    fun oldImpKeepsNoBarrel(helper: GameTestHelper) {
        fun load(edit: CompoundTag.() -> Unit): Imp {
            val imp = PazEntities.IMP.create(helper.level, EntitySpawnReason.COMMAND)!!
            imp.variant = ImpVariant.entries.first { it.explodable() }
            val output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, helper.level.registryAccess())
            imp.saveAsPassenger(output) // with its id
            val tag = output.buildResult().apply { remove("primed"); edit() }
            return EntityType.create(TagValueInput.create(ProblemReporter.DISCARDING, helper.level.registryAccess(), tag), helper.level, EntitySpawnRequest(EntitySpawnReason.LOAD, false)).orElseThrow() as Imp
        }
        helper.assertTrue(!load { putBoolean("hasBarrel", false) }.primed, "an Imp saved without its barrel has one again")
        helper.assertTrue(load { putBoolean("hasBarrel", true) }.primed, "an Imp saved with its barrel lost it")
        helper.assertTrue(load { }.primed, "a new Imp has no barrel")
        helper.succeed()
    }

    /** Newspapers are made of a blank letter only: an attached item was lost with the letter. */
    fun newspaperOnlyOfABlankLetter(helper: GameTestHelper) {
        val id = ResourceKey.create(Registries.RECIPE, Identifier.fromNamespaceAndPath("sproutsquad", "newspaper"))
        val recipe = helper.level.server.recipeManager.byKey(id).orElseThrow().value() as CraftingRecipe
        fun crafts(letter: ItemStack) = recipe.matches(CraftingInput.of(1, 1, listOf(letter)), helper.level)
        val letter = PazItems.LETTER.defaultInstance
        helper.assertTrue(crafts(letter), "a blank letter gives no newspapers")
        val withGift = letter.copy().also { it.set(PazComponents.LETTER_DATA, LetterDataComponent(item = ItemStack(Items.DIAMOND))) }
        helper.assertTrue(!crafts(withGift), "a letter with a diamond in it becomes newspapers")
        helper.succeed()
    }

    // endregion
}
