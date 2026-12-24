package dev.efureev.sproutsquad.registry

import dev.efureev.sproutsquad.content.item.GiftBoxItem
import joshxviii.plantz.PazMain
import net.minecraft.world.entity.EntityType
import net.minecraft.world.item.BlockItem
import net.minecraft.world.item.CreativeModeTab
import net.minecraft.world.item.Item
import net.minecraft.world.item.SpawnEggItem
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

    /** The Lantern Keeper's lantern, a rare trophy. */
    val KEEPERS_LANTERN: DeferredItem<BlockItem> = ITEMS.registerSimpleBlockItem(SquadBlocks.KEEPERS_LANTERN)

    /** What the trial of the Crypt gives; opens the vault there (structure templates `graveyard_crypt/trial` and `vault_room`). */
    val CRYPT_KEY: DeferredItem<Item> = ITEMS.registerSimpleItem("crypt_key", UnaryOperator { it.rarity(Rarity.UNCOMMON) })

    val GRAVE_BRICKS: DeferredItem<BlockItem> = ITEMS.registerSimpleBlockItem(SquadBlocks.GRAVE_BRICKS)
    val CRACKED_GRAVE_BRICKS: DeferredItem<BlockItem> = ITEMS.registerSimpleBlockItem(SquadBlocks.CRACKED_GRAVE_BRICKS)
    val MOSSY_GRAVE_BRICKS: DeferredItem<BlockItem> = ITEMS.registerSimpleBlockItem(SquadBlocks.MOSSY_GRAVE_BRICKS)
    val CHISELED_GRAVE_BRICKS: DeferredItem<BlockItem> = ITEMS.registerSimpleBlockItem(SquadBlocks.CHISELED_GRAVE_BRICKS)

    val BEDSHEET_GHOST_SPAWN_EGG = spawnEgg("bedsheet_ghost") { SquadEntities.BEDSHEET_GHOST.get() }
    val LANTERN_KEEPER_SPAWN_EGG = spawnEgg("lantern_keeper") { SquadEntities.LANTERN_KEEPER.get() }

    fun register(modBus: IEventBus) {
        ITEMS.register(modBus)
    }

    /** Our items in the creative tab of the original's items. */
    fun addItems(output: CreativeModeTab.Output) {
        output.accept(GIFT_BOX.get())
        output.accept(KEEPERS_LANTERN.get())
        output.accept(CRYPT_KEY.get())
        output.accept(GRAVE_BRICKS.get())
        output.accept(CRACKED_GRAVE_BRICKS.get())
        output.accept(MOSSY_GRAVE_BRICKS.get())
        output.accept(CHISELED_GRAVE_BRICKS.get())
    }

    /** Our zombies in the creative tab of the original's zombies. */
    fun addSpawnEggs(output: CreativeModeTab.Output) {
        output.accept(BEDSHEET_GHOST_SPAWN_EGG.get())
        output.accept(LANTERN_KEEPER_SPAWN_EGG.get())
    }

    private fun spawnEgg(entity: String, type: () -> EntityType<*>): DeferredItem<SpawnEggItem> =
        ITEMS.registerItem("${entity}_spawn_egg") { SpawnEggItem(it.spawnEgg(type())) }
}
