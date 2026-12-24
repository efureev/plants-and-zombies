package dev.efureev.sproutsquad.registry

import dev.efureev.sproutsquad.content.item.GiftBoxItem
import joshxviii.plantz.PazMain
import net.minecraft.world.item.CreativeModeTab
import net.minecraft.world.item.Rarity
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DeferredItem
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.function.UnaryOperator

/** Sprout Squad's own items, registered through DeferredRegister (see docs/en/WORKSHOP.md). */
object SquadItems {
    val ITEMS: DeferredRegister.Items = DeferredRegister.createItems(PazMain.MODID)

    /** A holiday present: use it to open it. */
    val GIFT_BOX: DeferredItem<GiftBoxItem> = ITEMS.registerItem("gift_box", ::GiftBoxItem, UnaryOperator {
        it.stacksTo(16).rarity(Rarity.UNCOMMON).useCooldown(GiftBoxItem.COOLDOWN_SECONDS)
    })

    fun register(modBus: IEventBus) {
        ITEMS.register(modBus)
    }

    /** Our items in the creative tab of the original's items. */
    fun addItems(output: CreativeModeTab.Output) {
        output.accept(GIFT_BOX.get())
    }
}
