package joshxviii.plantz.neoforge

import com.google.common.reflect.TypeToken
import dev.efureev.sproutsquad.content.effect.SpottedEffect
import dev.efureev.sproutsquad.registry.SquadAttachments
import joshxviii.plantz.PazEffectFlags
import joshxviii.plantz.PazModels
import joshxviii.plantz.item.RollerSkatesItem
import joshxviii.plantz.renderer.PlantHeadAttachmentRenderLayer
import net.minecraft.client.Minecraft
import net.minecraft.util.ARGB
import net.minecraft.client.renderer.entity.LivingEntityRenderer
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState
import net.minecraft.world.entity.LivingEntity
import net.neoforged.neoforge.client.renderstate.RegisterRenderStateModifiersEvent

/**
 * What the mod's effects, skates and worn plants add to an entity's render state. The original does it at the end of
 * `LivingEntityRenderer.extractRenderState`; NeoForge clears a state's extra data right after that and then runs the
 * modifiers registered here, so what the mixin had put there never reached the screen (no tints, butter, paint, worn plants).
 */
object PazRenderData {
    fun register(event: RegisterRenderStateModifiersEvent) {
        event.registerEntityModifier(object : TypeToken<LivingEntityRenderer<LivingEntity, LivingEntityRenderState, *>>() {}) {
                entity: LivingEntity, state: LivingEntityRenderState -> extract(entity, state)
        }
    }

    private fun extract(entity: LivingEntity, state: LivingEntityRenderState) {
        val flags = entity as PazEffectFlags
        state.setRenderData(PazModels.HAS_HYPNO_KEY, flags.`plantz$getHypnoId`())
        state.setRenderData(PazModels.HAS_CHILL_KEY, flags.`plantz$getChillId`())
        state.setRenderData(PazModels.HAS_FROZEN_KEY, flags.`plantz$getFrozenId`())
        state.setRenderData(PazModels.HAS_BUTTER_KEY, flags.`plantz$getButterId`())
        state.setRenderData(PazModels.PAINT_COLORS_KEY, flags.`plantz$getPaintedColors`())
        state.setRenderData(PazModels.IS_SKATING, RollerSkatesItem.isSkating(entity))
        state.setRenderData(PazModels.IS_RAIL_GRINDING, RollerSkatesItem.isRailGrinding(entity))
        // Sprout Squad: the glow of whoever an Eyeblossom Watcher keeps in its sight is orange
        if (state.appearsGlowing() && entity.getExistingDataOrNull(SquadAttachments.SPOTTED) == true) state.outlineColor = ARGB.opaque(SpottedEffect.COLOR)
        val renderer = Minecraft.getInstance().entityRenderDispatcher.getRenderer(entity) as? LivingEntityRenderer<*, *, *> ?: return
        PlantHeadAttachmentRenderLayer.extractWornPlant(entity, state, state.partialTick, renderer.model)
    }
}
