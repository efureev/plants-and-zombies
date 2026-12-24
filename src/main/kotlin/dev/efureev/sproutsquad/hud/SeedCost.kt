package dev.efureev.sproutsquad.hud

import joshxviii.plantz.PazItems
import joshxviii.plantz.getTotalSun
import joshxviii.plantz.item.component.SunCost
import net.minecraft.ChatFormatting
import net.minecraft.network.chat.contents.TranslatableContents
import net.minecraft.world.entity.player.Player
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent

/** The sun price of a seed packet: above the hotbar (`SunInfoHud`) and in the packet's tooltip; red when it cannot be paid. */
object SeedCost {
    const val ENOUGH = 0xFFE330
    const val SHORT = 0xFF5555

    fun init() {
        NeoForge.EVENT_BUS.addListener(ItemTooltipEvent::class.java, ::paintTooltip)
    }

    /** Red when [player] cannot pay [cost], by the same rule as planting does. */
    fun color(player: Player, cost: Int): Int = if (isShort(player, cost)) SHORT else ENOUGH

    private fun isShort(player: Player, cost: Int) = cost > player.getTotalSun() && !player.hasInfiniteMaterials()

    private fun paintTooltip(event: ItemTooltipEvent) {
        val player = event.entity ?: return
        if (!event.itemStack.`is`(PazItems.SEED_PACKET) || !isShort(player, SunCost.getSunCost(event.itemStack))) return
        event.toolTip.replaceAll { line ->
            if ((line.contents as? TranslatableContents)?.key == "component.sproutsquad.item_cost") line.copy().withStyle(ChatFormatting.RED) else line
        }
    }
}
