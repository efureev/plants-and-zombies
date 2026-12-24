package dev.efureev.sproutsquad.content.item

import dev.efureev.sproutsquad.registry.SquadItems
import joshxviii.plantz.entity.zombie.Zombat
import joshxviii.plantz.pazResource
import net.minecraft.core.registries.Registries
import net.minecraft.tags.TagKey
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.EquipmentSlot
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.Mob
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.entity.living.LivingChangeTargetEvent
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent

/**
 * The Straw Hat: a scarecrow is a scarecrow. The flyers of the tag `scared_by_straw_hat` do not go for its wearer, except
 * one that the wearer has just hurt. The bats Baron Von Bats turns into are the Baron himself, and he is not afraid.
 */
object StrawHat {
    private val SCARED: TagKey<EntityType<*>> = TagKey.create(Registries.ENTITY_TYPE, pazResource("scared_by_straw_hat"))
    private const val PUT_ON_RANGE = 48.0

    fun register() {
        NeoForge.EVENT_BUS.addListener(LivingChangeTargetEvent::class.java) { event ->
            val target = event.newAboutToBeSetTarget ?: return@addListener
            if (scares(event.entity, target)) event.newAboutToBeSetTarget = null
        }
        // a Phantom asks nobody again once it has a target, so those already on their way forget the wearer
        NeoForge.EVENT_BUS.addListener(LivingEquipmentChangeEvent::class.java) { event ->
            val wearer = event.entity
            if (event.slot != EquipmentSlot.HEAD || !event.to.`is`(SquadItems.STRAW_HAT) || wearer.level().isClientSide) return@addListener
            wearer.level().getEntitiesOfClass(Mob::class.java, wearer.boundingBox.inflate(PUT_ON_RANGE)) { it.target === wearer && scares(it, wearer) }
                .forEach { it.target = null }
        }
    }

    private fun scares(flyer: LivingEntity, wearer: LivingEntity): Boolean =
        flyer.`is`(SCARED) && wearer.getItemBySlot(EquipmentSlot.HEAD).`is`(SquadItems.STRAW_HAT) &&
            flyer.lastHurtByMob !== wearer && (flyer as? Zombat)?.baronId == null
}
