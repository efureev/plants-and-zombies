package dev.efureev.sproutsquad.content.effect

import dev.efureev.sproutsquad.registry.SquadAttachments
import dev.efureev.sproutsquad.registry.SquadEffects
import joshxviii.plantz.neoforge.MobEffectInstanceHooks
import net.minecraft.tags.DamageTypeTags
import net.minecraft.world.effect.MobEffect
import net.minecraft.world.effect.MobEffectCategory
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.entity.LivingEntity
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent

/**
 * Spotted: whoever an Eyeblossom Watcher keeps in its sight takes [EXTRA_DAMAGE] more from every hit. The Watcher adds
 * vanilla's Glowing to it; clients get to know about the mark through [SquadAttachments.SPOTTED] and draw that glow orange
 * (`PazRenderData`).
 */
class SpottedEffect : MobEffect(MobEffectCategory.HARMFUL, COLOR), MobEffectInstanceHooks {
    companion object {
        /** The iris of an open eyeblossom. */
        const val COLOR = 0xFC7812
        const val EXTRA_DAMAGE = 0.2f

        fun register() {
            NeoForge.EVENT_BUS.addListener(LivingIncomingDamageEvent::class.java) { event ->
                // not `/kill` and the void: their damage is meant to be as much as there can be
                if (event.entity.hasEffect(SquadEffects.SPOTTED) && !event.source.`is`(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
                    event.amount *= 1f + EXTRA_DAMAGE
                }
            }
        }
    }

    override fun onEffectStarted(effectInstance: MobEffectInstance, entity: LivingEntity) = mark(entity, true)

    override fun onEffectRemoved(effectInstance: MobEffectInstance, entity: LivingEntity) = mark(entity, false)

    private fun mark(entity: LivingEntity, spotted: Boolean) {
        if (!entity.level().isClientSide && entity.getExistingDataOrNull(SquadAttachments.SPOTTED) != spotted) entity.setData(SquadAttachments.SPOTTED, spotted)
    }
}
