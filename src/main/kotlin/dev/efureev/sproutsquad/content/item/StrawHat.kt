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
import net.neoforged.neoforge.event.entity.living.LivingEquipmentChangeEvent

/**
 * The Straw Hat: a scarecrow is a scarecrow. The flyers of the tag `scared_by_straw_hat` do not go for its wearer, except
 * one that the wearer has just hurt. The bats Baron Von Bats turns into are the Baron himself, and he is not afraid.
 */
object StrawHat {
    private val SCARED: TagKey<EntityType<*>> = TagKey.create(Registries.ENTITY_TYPE, pazResource("scared_by_straw_hat"))
    private const val PUT_ON_RANGE = 48.0

    fun register() {
        // those already on their way forget the wearer, or they would remember him when he takes the hat off
        NeoForge.EVENT_BUS.addListener(LivingEquipmentChangeEvent::class.java) { event ->
            val wearer = event.entity
            if (event.slot != EquipmentSlot.HEAD || !event.to.`is`(SquadItems.STRAW_HAT) || wearer.level().isClientSide) return@addListener
            wearer.level().getEntitiesOfClass(Mob::class.java, wearer.boundingBox.inflate(PUT_ON_RANGE)) { it.targetUnchecked === wearer && scares(it, wearer) }
                .forEach { it.target = null }
        }
    }

    /**
     * Part of `LivingEntity.canAttack` (LivingEntityMixin), so that a flyer looking for a target passes the wearer over and takes
     * the next one. Refused only when it is set, the nearest target would be the wearer again and again.
     */
    @JvmStatic
    fun scares(flyer: LivingEntity, wearer: LivingEntity): Boolean =
        flyer.`is`(SCARED) && wearer.getItemBySlot(EquipmentSlot.HEAD).`is`(SquadItems.STRAW_HAT) &&
            flyer.lastHurtByMob !== wearer && (flyer as? Zombat)?.baronId == null
}
