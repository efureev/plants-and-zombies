package dev.efureev.sproutsquad.fixes

import dev.efureev.sproutsquad.registry.SquadAttachments
import joshxviii.plantz.PazConfig
import joshxviii.plantz.entity.plant.Marigold
import joshxviii.plantz.entity.plant.MarigoldColor
import net.minecraft.core.component.DataComponents
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.InteractionResult
import net.minecraft.world.item.DyeColor
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent

/**
 * Marigolds can be dyed: right-click your own (tamed) Marigold with any dye; with `coopPlanting`
 * any player may dye tamed ones, as for the other plant interactions. The colour is the
 * original's own [Marigold.color] (its seed packets come in colours too). A Marigold named
 * "Rainbow" uses the rainbow texture (a magic name, like "Flowey").
 */
object MarigoldColors {
    fun register() {
        NeoForge.EVENT_BUS.addListener(PlayerInteractEvent.EntityInteract::class.java, ::onInteract)
        NeoForge.EVENT_BUS.addListener(EntityJoinLevelEvent::class.java) { event ->
            if (!event.level.isClientSide) (event.entity as? Marigold)?.let(::migrate)
        }
    }

    /** Up to 0.2.10 the dye was an attachment of ours: Marigolds dyed then keep their colour. */
    private fun migrate(marigold: Marigold) {
        val dye = marigold.getExistingDataOrNull(SquadAttachments.MARIGOLD_COLOR) ?: return
        marigold.removeData(SquadAttachments.MARIGOLD_COLOR)
        if (dye >= 0 && marigold.color == MarigoldColor.NONE) marigold.color = of(DyeColor.byId(dye))
    }

    fun of(dye: DyeColor): MarigoldColor = MarigoldColor.fromName(dye.serializedName)

    private fun onInteract(event: PlayerInteractEvent.EntityInteract) {
        val marigold = event.target as? Marigold ?: return
        val dye = event.itemStack.get(DataComponents.DYE) ?: return
        val player = event.entity
        if (!marigold.isTame || (!marigold.isOwnedBy(player) && !PazConfig.COOP_PLANTING)) {
            if (!marigold.level().isClientSide) marigold.verifyOwner(player) // tells the player why
            return
        }
        if (marigold.color == of(dye)) return
        if (!marigold.level().isClientSide) {
            marigold.color = of(dye)
            event.itemStack.consume(1, player)
            marigold.playSound(SoundEvents.DYE_USE, 1.0f, 1.0f)
        }
        event.isCanceled = true
        event.cancellationResult = InteractionResult.SUCCESS
    }
}
