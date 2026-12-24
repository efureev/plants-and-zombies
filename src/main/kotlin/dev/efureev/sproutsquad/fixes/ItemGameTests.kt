package dev.efureev.sproutsquad.fixes

import com.google.gson.JsonArray
import com.google.gson.JsonElement
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import io.netty.buffer.Unpooled
import joshxviii.plantz.PazBlocks
import joshxviii.plantz.PazComponents
import joshxviii.plantz.PazEntities
import joshxviii.plantz.PazItems
import joshxviii.plantz.PazMain
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.core.component.DataComponents
import net.minecraft.core.registries.BuiltInRegistries
import net.minecraft.core.registries.Registries
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.network.RegistryFriendlyByteBuf
import net.minecraft.network.chat.Component
import net.minecraft.resources.Identifier
import net.minecraft.resources.ResourceKey
import net.minecraft.world.InteractionHand
import net.minecraft.world.entity.Entity
import net.minecraft.world.item.DyeColor
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.Items
import net.minecraft.world.item.context.UseOnContext
import net.minecraft.world.item.crafting.CraftingInput
import net.minecraft.world.item.crafting.RecipeHolder
import net.minecraft.world.item.crafting.RecipeType
import net.minecraft.world.item.enchantment.Enchantments
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.level.block.DoorBlock
import net.minecraft.world.level.block.StemBlock
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import net.minecraft.world.phys.BlockHitResult
import net.minecraft.world.phys.Vec3

/** GameTests of recipes, loot tables and tools (docs/en/UPSTREAM.md). Registered in SquadGameTests. */
object ItemGameTests {
    /** Every recipe of the mod can be sent to a client: a recipe viewer (JEI) asks for all of them on joining. */
    fun recipesCanBeSent(helper: GameTestHelper) {
        val access = helper.level.registryAccess()
        val problems = helper.level.server.recipeManager.recipes
            .filter { it.id().identifier().namespace == PazMain.MODID }
            .also { helper.assertTrue(it.size > 30, "only ${it.size} recipes of the mod") }
            .mapNotNull { recipe ->
                val buffer = RegistryFriendlyByteBuf(Unpooled.buffer(), access)
                try {
                    RecipeHolder.STREAM_CODEC.encode(buffer, recipe)
                    RecipeHolder.STREAM_CODEC.decode(buffer)
                    null
                } catch (e: Exception) {
                    "${recipe.id().identifier()}: ${e.message}"
                } finally {
                    buffer.release()
                }
            }
        helper.assertTrue(problems.isEmpty(), "recipes that disconnect the player: ${problems.joinToString("; ")}")
        helper.succeed()
    }

    private fun craft(helper: GameTestHelper, vararg items: ItemStack): ItemStack {
        val input = CraftingInput.of(items.size, 1, items.toList())
        return helper.level.server.recipeManager.getRecipeFor(RecipeType.CRAFTING, input, helper.level).map { it.value().assemble(input) }.orElse(ItemStack.EMPTY)
    }

    /** A Door Shield keeps the shield's enchantments, name and wear, not its banner. */
    fun doorShieldKeepsShield(helper: GameTestHelper) {
        val unbreaking = helper.level.registryAccess().lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(Enchantments.UNBREAKING)
        val shield = ItemStack(Items.SHIELD).apply {
            enchant(unbreaking, 3)
            damageValue = 40
            set(DataComponents.CUSTOM_NAME, Component.literal("Old Faithful"))
            set(DataComponents.BASE_COLOR, DyeColor.RED)
        }
        val result = craft(helper, shield, ItemStack(Items.OAK_DOOR))
        helper.assertTrue(result.`is`(PazItems.DOOR_SHIELD) && result.count == 1, "a shield and a door gave $result")
        helper.assertTrue(result.enchantments.getLevel(unbreaking) == 3, "the enchantment is gone")
        helper.assertTrue(result.damageValue == 40, "wear ${result.damageValue}, the shield had 40")
        helper.assertTrue(result.get(DataComponents.CUSTOM_NAME)?.string == "Old Faithful", "the name is gone")
        helper.assertTrue(result.get(DataComponents.BASE_COLOR) == null, "the banner's colour stayed")
        helper.assertTrue(result.get(PazComponents.DOOR_SHIELD)?.doorType === Blocks.OAK_DOOR, "it is not an oak door")
        helper.succeed()
    }

    /** Each dye turns a mailbox into the mailbox of its colour. */
    fun mailboxDyes(helper: GameTestHelper) {
        val wrong = DyeColor.entries.mapNotNull { color ->
            fun mailboxOf(color: DyeColor) = if (color == DyeColor.WHITE) "mailbox" else "${color.serializedName}_mailbox"
            val mailbox = ItemStack(byId(mailboxOf(if (color == DyeColor.BLACK) DyeColor.WHITE else DyeColor.BLACK)))
            val dye = ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.withDefaultNamespace("${color.serializedName}_dye")))
            val result = BuiltInRegistries.ITEM.getKey(craft(helper, mailbox, dye).item).path
            if (result == mailboxOf(color)) null else "${color.serializedName} dye gives $result"
        }
        helper.assertTrue(wrong.isEmpty(), wrong.joinToString("; "))
        helper.succeed()
    }

    private fun byId(path: String) = BuiltInRegistries.ITEM.getValue(Identifier.fromNamespaceAndPath(PazMain.MODID, path))

    /**
     * No loot table of the mod uses the field names of older versions: this version reads `condition` and
     * `modifier`, and ignores `conditions` and `functions` without a word.
     */
    fun noOldLootFields(helper: GameTestHelper) {
        val old = setOf("conditions", "functions")
        fun find(json: JsonElement, path: String): List<String> = when (json) {
            is JsonObject -> json.entrySet().flatMap { (key, value) -> (if (key in old) listOf("$path/$key") else emptyList()) + find(value, "$path/$key") }
            is JsonArray -> json.flatMapIndexed { i, value -> find(value, "$path/$i") }
            else -> emptyList()
        }
        val tables = helper.level.server.resourceManager.listResources("loot_table") { it.namespace == PazMain.MODID }
        helper.assertTrue(tables.size > 50, "only ${tables.size} loot tables of the mod")
        val found = tables.flatMap { (id, resource) -> resource.openAsReader().use { find(JsonParser.parseReader(it), id.path) } }
        helper.assertTrue(found.isEmpty(), "fields this version ignores: ${found.joinToString()}")
        helper.succeed()
    }

    /** A Brainz Alloy Door drops one door (each half dropped one), a Gargantuar 3-5 brains, a Super Brainz killed by a plant 2-3 in 15 % of cases. */
    fun alloyDrops(helper: GameTestHelper) {
        val door = PazBlocks.BRAINZ_ALLOY_DOOR.defaultBlockState()
        fun halfDrops(half: DoubleBlockHalf) = Block.getDrops(door.setValue(DoorBlock.HALF, half), helper.level, helper.absolutePos(BlockPos.ZERO), null).sumOf { it.count }
        helper.assertTrue(halfDrops(DoubleBlockHalf.LOWER) == 1, "the lower half drops ${halfDrops(DoubleBlockHalf.LOWER)} doors")
        helper.assertTrue(halfDrops(DoubleBlockHalf.UPPER) == 0, "the upper half drops a second door")

        val mob = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, BlockPos(0, 1, 0))
        val plant = helper.spawnWithNoFreeWill(PazEntities.PEA_SHOOTER, BlockPos(2, 1, 0))
        fun roll(table: String): Int {
            val params = LootParams.Builder(helper.level)
                .withParameter(LootContextParams.THIS_ENTITY, mob as Entity)
                .withParameter(LootContextParams.ORIGIN, mob.position())
                .withParameter(LootContextParams.DAMAGE_SOURCE, helper.level.damageSources().mobAttack(plant))
                .withParameter(LootContextParams.ATTACKING_ENTITY, plant as Entity)
                .create(LootContextParamSets.ENTITY)
            val key = ResourceKey.create(Registries.LOOT_TABLE, Identifier.fromNamespaceAndPath(PazMain.MODID, "entities/$table"))
            return helper.level.server.reloadableRegistries().getLootTable(key).getRandomItems(params).filter { it.`is`(PazItems.BRAIN) }.sumOf { it.count }
        }
        val gargantuar = List(200) { roll("gargantuar") }
        val superBrainz = List(1000) { roll("super_brainz") }
        mob.discard()
        plant.discard()
        helper.assertTrue(gargantuar.all { it in 3..5 }, "a Gargantuar drops ${gargantuar.min()}-${gargantuar.max()} brains")
        helper.assertTrue(superBrainz.all { it in setOf(0, 2, 3) }, "a Super Brainz drops ${superBrainz.distinct().sorted()} brains")
        val share = superBrainz.count { it > 0 }
        helper.assertTrue(share in 95..210, "a Super Brainz drops brains in $share of 1000 cases, expected about 150")
        helper.succeed()
    }

    /** A Gardening Glove harvests ripe crops and leaves melon and pumpkin stems alone. */
    fun gloveLeavesStems(helper: GameTestHelper) {
        val pos = BlockPos(0, 2, 0)
        val player = helper.makeMockPlayer(GameType.SURVIVAL)
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack(PazItems.GARDENING_GLOVE))
        fun use() = player.mainHandItem.useOn(UseOnContext(player, InteractionHand.MAIN_HAND,
            BlockHitResult(Vec3.atCenterOf(helper.absolutePos(pos)), Direction.UP, helper.absolutePos(pos), false)))
        try {
            helper.setBlock(pos.below(), Blocks.FARMLAND)
            helper.setBlock(pos, Blocks.MELON_STEM.defaultBlockState().setValue(StemBlock.AGE, 7))
            use()
            helper.assertTrue(helper.getBlockState(pos).`is`(Blocks.MELON_STEM), "the glove broke a melon stem")
            helper.setBlock(pos, Blocks.WHEAT.defaultBlockState().setValue(net.minecraft.world.level.block.CropBlock.AGE, 7))
            use()
            val wheat = helper.getBlockState(pos)
            helper.assertTrue(!wheat.`is`(Blocks.WHEAT) || wheat.getValue(net.minecraft.world.level.block.CropBlock.AGE) == 0, "the glove did not harvest ripe wheat")
        } finally {
            helper.setBlock(pos, Blocks.AIR)
            helper.setBlock(pos.below(), Blocks.AIR)
            helper.level.getEntitiesOfClass(net.minecraft.world.entity.item.ItemEntity::class.java, net.minecraft.world.phys.AABB(helper.absolutePos(pos)).inflate(6.0)).forEach { it.discard() }
        }
        helper.succeed()
    }

    /** In Adventure mode a Watering Can does not turn lava into obsidian; in Survival it does. */
    fun wateringCanKeepsAdventureRules(helper: GameTestHelper) {
        val pos = BlockPos(0, 2, 0)
        fun lavaAfterUse(mayBuild: Boolean): Boolean {
            helper.setBlock(pos.below(), Blocks.STONE)
            helper.setBlock(pos, Blocks.LAVA)
            val player = helper.makeMockPlayer(if (mayBuild) GameType.SURVIVAL else GameType.ADVENTURE)
            player.abilities.mayBuild = mayBuild
            player.snapTo(Vec3.atBottomCenterOf(helper.absolutePos(pos.above())), 0f, 90f)
            val can = ItemStack(PazBlocks.WATERING_CAN_BLOCK)
            player.setItemInHand(InteractionHand.MAIN_HAND, can)
            can.get(PazComponents.STORED_WATER)?.let { can.set(PazComponents.STORED_WATER, it.addWater(it.maxCapacity)) }
            can.use(helper.level, player, InteractionHand.MAIN_HAND)
            return helper.getBlockState(pos).`is`(Blocks.LAVA)
        }
        try {
            helper.assertTrue(!lavaAfterUse(mayBuild = true), "a Watering Can does not cool lava in Survival")
            helper.assertTrue(lavaAfterUse(mayBuild = false), "a Watering Can placed obsidian in Adventure mode")
        } finally {
            helper.setBlock(pos, Blocks.AIR)
            helper.setBlock(pos.below(), Blocks.AIR)
        }
        helper.succeed()
    }
}
