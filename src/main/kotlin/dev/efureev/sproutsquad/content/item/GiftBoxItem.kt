package dev.efureev.sproutsquad.content.item

import dev.efureev.sproutsquad.registry.SquadSounds
import joshxviii.plantz.PazServerParticles
import joshxviii.plantz.pazResource
import net.minecraft.ChatFormatting
import net.minecraft.core.registries.Registries
import net.minecraft.network.chat.Component
import net.minecraft.resources.ResourceKey
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundSource
import net.minecraft.stats.Stats
import net.minecraft.util.Prediction
import net.minecraft.world.InteractionHand
import net.minecraft.world.InteractionResult
import net.minecraft.world.entity.player.Inventory
import net.minecraft.world.entity.player.Player
import net.minecraft.world.item.Item
import net.minecraft.world.item.ItemStack
import net.minecraft.world.item.TooltipFlag
import net.minecraft.world.item.component.TooltipDisplay
import net.minecraft.world.level.Level
import net.minecraft.world.level.storage.loot.LootParams
import net.minecraft.world.level.storage.loot.LootTable
import net.minecraft.world.level.storage.loot.parameters.LootContextParamSets
import net.minecraft.world.level.storage.loot.parameters.LootContextParams
import java.util.function.Consumer

/** A holiday present: using it opens one and gives the player a treat and a present from the [LOOT] table. */
class GiftBoxItem(properties: Properties) : Item(properties) {

    override fun use(level: Level, player: Player, hand: InteractionHand): InteractionResult {
        if (level is ServerLevel) {
            val params = LootParams.Builder(level)
                .withParameter(LootContextParams.ORIGIN, player.position())
                .withParameter(LootContextParams.THIS_ENTITY, player)
                .withLuck(player.luck)
                .create(LootContextParamSets.GIFT)
            val contents = level.server.reloadableRegistries().getLootTable(LOOT).getRandomItems(params)
            // The contents go first, into the inventory or, when it is full, to the feet; the gift goes last and keeps them out of
            // its slot. In the hand a button held a moment longer would use them at once, and the game empties the slot of a
            // used-up item after `use` with whatever is in it (ServerPlayerGameMode.useItem).
            val mainHandWasEmpty = player.mainHandItem.isEmpty
            contents.forEach(player::handleExtraItemsCreatedOnUse)
            if (mainHandWasEmpty) clearMainHand(player)
            player.getItemInHand(hand).consume(1, player)

            level.playSound(null, player.x, player.y, player.z, SquadSounds.GIFT_BOX_OPEN.get(), SoundSource.PLAYERS, 0.8f, 0.9f + level.random.nextFloat() * 0.2f)
            val front = player.eyePosition.add(player.lookAngle.scale(0.8)).add(0.0, -0.3, 0.0)
            level.sendParticles(PazServerParticles.CONFETTI, front.x, front.y, front.z, 25, 0.15, 0.15, 0.15, 0.12)
        }
        player.awardStat(Stats.ITEM_USED.get(this))
        return InteractionResult.SUCCESS
    }

    /** A gift opened from the offhand: the first free slot may be the empty main hand, and the button held is for that hand first. */
    private fun clearMainHand(player: Player) {
        val stack = player.mainHandItem
        if (stack.isEmpty) return
        val inventory = player.inventory
        val free = (0 until Inventory.INVENTORY_SIZE).firstOrNull { it != inventory.selectedSlot && inventory.getItem(it).isEmpty }
        player.setItemInHand(InteractionHand.MAIN_HAND, ItemStack.EMPTY)
        if (free != null) inventory.setItem(free, stack) else player.drop(stack, false, Prediction.PREDICTED)
    }

    @Deprecated("Deprecated in Java")
    override fun appendHoverText(stack: ItemStack, context: TooltipContext, display: TooltipDisplay, builder: Consumer<Component>, flag: TooltipFlag) {
        builder.accept(Component.translatable("item.sproutsquad.gift_box.description").withStyle(ChatFormatting.DARK_GRAY, ChatFormatting.ITALIC))
    }

    companion object {
        /** Between two gifts of a held button: long enough to see what came out. */
        const val COOLDOWN_SECONDS = 0.5f
        val LOOT: ResourceKey<LootTable> = ResourceKey.create(Registries.LOOT_TABLE, pazResource("gift_box"))
    }
}
