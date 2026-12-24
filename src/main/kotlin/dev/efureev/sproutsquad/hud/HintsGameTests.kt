package dev.efureev.sproutsquad.hud

import joshxviii.plantz.PazEffects
import joshxviii.plantz.PazEntities
import joshxviii.plantz.PazItems
import joshxviii.plantz.item.SeedPacketItem
import joshxviii.plantz.item.component.SunCost
import joshxviii.plantz.neoforge.PazSyncedData
import net.minecraft.ChatFormatting
import net.minecraft.core.BlockPos
import net.minecraft.core.Direction
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.TextColor
import net.minecraft.network.chat.contents.TranslatableContents
import net.minecraft.world.InteractionResult
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.level.GameType
import net.minecraft.world.level.block.Blocks
import net.minecraft.world.phys.AABB

/** GameTests for the hints a player reads at a glance. Registered in [dev.efureev.sproutsquad.debug.SquadGameTests]. */
object HintsGameTests {
    /** The price is red exactly when planting would be refused for want of sun, and never in Creative. */
    fun priceIsRedWhenSunIsShort(helper: GameTestHelper) {
        val packet = SeedPacketItem.stackFor(PazEntities.SUNFLOWER)
        val cost = SunCost.getSunCost(packet)
        val pos = BlockPos(1, 2, 1)
        val problems = mutableListOf<String>()
        for ((mode, sun) in listOf(GameType.SURVIVAL to 0, GameType.SURVIVAL to cost - 1, GameType.SURVIVAL to cost, GameType.SURVIVAL to cost + 1, GameType.CREATIVE to 0)) {
            helper.setBlock(pos.below(), Blocks.GRASS_BLOCK)
            val player = helper.makeMockPlayer(mode)
            player.abilities.instabuild = mode == GameType.CREATIVE // the mock player does not set it by its mode
            if (sun > 0) player.inventory.add(ItemStack(PazItems.SUN, sun))
            val red = SeedCost.color(player, cost) == SeedCost.SHORT
            val planted = SeedPacketItem.tryPlant(helper.level, player, packet.copy(), helper.absolutePos(pos), Direction.UP, Direction.NORTH) === InteractionResult.SUCCESS
            if (red == planted) problems += "$mode with $sun of $cost sun: red is $red, planted is $planted"
            helper.level.getEntitiesOfClass(Entity::class.java, AABB(helper.absolutePos(pos)).inflate(2.0)) { it !is Player }.forEach { it.discard() }
        }
        // sun stored in an item counts too
        val saver = helper.makeMockPlayer(GameType.SURVIVAL)
        saver.inventory.add(ItemStack(PazItems.SUN, cost - 1))
        if (SeedCost.color(saver, cost) != SeedCost.SHORT) problems += "one sun short is not red"
        helper.setBlock(pos.below(), Blocks.AIR)
        helper.assertTrue(problems.isEmpty(), problems.joinToString("; "))
        helper.succeed()
    }

    /** The price in the packet's tooltip turns red by the same rule; the rest of the tooltip and other items stay as they are. */
    fun tooltipPriceIsRedWhenSunIsShort(helper: GameTestHelper) {
        val packet = SeedPacketItem.stackFor(PazEntities.SUNFLOWER)
        val cost = SunCost.getSunCost(packet)
        fun lines(sun: Int, creative: Boolean = false): List<Component> {
            val player = helper.makeMockPlayer(GameType.SURVIVAL)
            player.abilities.instabuild = creative
            if (sun > 0) player.inventory.add(ItemStack(PazItems.SUN, sun))
            return packet.getTooltipLines(Item.TooltipContext.of(helper.level), player, TooltipFlag.NORMAL)
        }
        fun price(lines: List<Component>) = lines.single { (it.contents as? TranslatableContents)?.key == "component.sproutsquad.item_cost" }.style.color
        val red = TextColor.fromLegacyFormat(ChatFormatting.RED)
        val gold = TextColor.fromLegacyFormat(ChatFormatting.GOLD)
        helper.assertTrue(price(lines(cost - 1)) == red, "the price is ${price(lines(cost - 1))} with one sun short")
        helper.assertTrue(price(lines(cost)) == gold, "the price is ${price(lines(cost))} with enough sun")
        helper.assertTrue(price(lines(0, creative = true)) == gold, "the price is ${price(lines(0, creative = true))} in Creative")
        helper.assertTrue(lines(0).map { it.string } == lines(cost).map { it.string }, "the tooltip's words changed with its color")
        helper.succeed()
    }

    /** What clients draw the ally mark by follows the effect: on when hypnotized, off again when it wears off. */
    fun allyMarkFollowsHypnosis(helper: GameTestHelper) {
        val zombie = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, BlockPos(1, 1, 1))
        val other = helper.spawnWithNoFreeWill(PazEntities.BROWN_COAT, BlockPos(2, 1, 1))
        fun marked(entity: Entity) = PazSyncedData.HYPNOTIZED.get(entity)
        helper.assertTrue(!marked(zombie), "a plain zombie is marked")
        zombie.addEffect(MobEffectInstance(PazEffects.HYPNOTIZE, 15))
        helper.startSequence()
            .thenWaitUntil { helper.assertTrue(marked(zombie), "a hypnotized zombie is not marked") }
            .thenExecute { helper.assertTrue(!marked(other), "the zombie next to it is marked") }
            .thenWaitUntil { helper.assertTrue(!marked(zombie), "the mark stays after the effect") }
            .thenExecute { zombie.discard(); other.discard() }
            .thenSucceed()
    }
}
