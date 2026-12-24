package joshxviii.plantz.entity.projectile

import dev.efureev.sproutsquad.content.plant.Torchwood
import joshxviii.plantz.PazDamageTypes
import joshxviii.plantz.PazEntities
import joshxviii.plantz.PazServerParticles
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec2

class Pea(
    level: Level,
    owner: LivingEntity? = null,
    spawnOffset: Vec2 = Vec2.ZERO,
) : PazProjectile(PazEntities.PEA, level, owner, spawnOffset,
    PazDamageTypes.PLANT
) {
    /** Sprout Squad: the Torchwood that made this pea out of an ice pea. */
    internal var thawedBy: Torchwood? = null

    override fun tick() {
        if (!Torchwood.changes(this, thawedBy, ::canHitEntity)) super.tick() // Sprout Squad: lit on its way
    }

    override fun isOnFire(): Boolean {
        val onFire = super.isOnFire()
        if (onFire && !isRemoved) { // Sprout Squad: asked again after it is replaced, and each time left one more fire pea
            // Sprout Squad: the client asks too (fire rendering); the cast threw there
            val level = level() as? ServerLevel ?: return onFire
            val p = PeaFire(level(), entityOwner)
            p.setPos(position()) // Sprout Squad: it went on from the shooter
            spawnProjectile(p, level, ItemStack.EMPTY)
            p.deltaMovement = deltaMovement
            discard()
        }
        return onFire
    }

    override fun onHit(hitResult: HitResult) {
        super.onHit(hitResult)
        spawnParticle(PazServerParticles.PEA_HIT)
    }
}