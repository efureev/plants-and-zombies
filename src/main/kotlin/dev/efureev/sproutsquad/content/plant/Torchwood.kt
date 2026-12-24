package dev.efureev.sproutsquad.content.plant

import joshxviii.plantz.PazServerParticles
import joshxviii.plantz.entity.plant.Plant
import joshxviii.plantz.entity.projectile.PazProjectile
import joshxviii.plantz.entity.projectile.Pea
import joshxviii.plantz.entity.projectile.PeaFire
import joshxviii.plantz.entity.projectile.PeaIce
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.projectile.ProjectileUtil
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.Level
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3

/**
 * Torchwood: a burning stump. It does not attack; a plain pea flying through its fire comes out as a fire pea that hits
 * [DAMAGE] times as hard, and an ice pea thaws into a plain one (docs/en/characters/torchwood.md).
 */
class Torchwood(type: EntityType<out Plant>, level: Level) : Plant(type, level), SquadPlantLook {
    companion object {
        const val MAX_HEALTH = 30.0
        const val SUN_COST = 9
        /** The eyes in its bark. Below one block, so that a ceiling one block up does not choke it. */
        const val EYE_HEIGHT = 0.55f
        /** What a lit pea's damage is multiplied by. */
        const val DAMAGE = 1.5f
        /**
         * How high above its feet the fire lights peas. Higher than its box and flames: at the end of a Peashooter's range
         * (14 blocks) peas fly in an arc that rises to 1.8 blocks.
         */
        const val FIRE_HEIGHT = 2.1
        /** How long it flares up after lighting a pea, in ticks. */
        private const val FLARE_TICKS = 10

        /**
         * A pea about to move ([Pea], [PeaIce]): replaced where it is, before it moves, when a burning Torchwood is on the
         * way of this tick, so that whoever stands right behind the fire is hit by the new pea. A Torchwood the pea would
         * hit ([canHit]: an enemy's) or meets only past something else it hits first does not count.
         * [thawedBy]: the Torchwood that made this pea out of an ice pea; one fire does one thing to a pea.
         * Returns whether the pea was replaced.
         */
        fun changes(pea: PazProjectile, thawedBy: Torchwood?, canHit: (Entity) -> Boolean): Boolean {
            val level = pea.level() as? ServerLevel ?: return false
            if (pea.isRemoved || pea.isInGround()) return false
            val from = pea.position()
            val way = pea.boundingBox.expandTowards(pea.deltaMovement)
            val (torchwood, fire) = level.getEntitiesOfClass(Torchwood::class.java, way.expandTowards(0.0, -FIRE_HEIGHT * 2, 0.0)) { it !== thawedBy && it.isBurning && !canHit(it) }
                .mapNotNull { stump -> stump.meets(from, pea.deltaMovement)?.let { stump to it } }
                .minByOrNull { (_, at) -> at.distanceToSqr(from) } ?: return false
            if (level.clip(ClipContext(from, fire, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, pea)).type != HitResult.Type.MISS) return false
            if (ProjectileUtil.getEntityHitResult(level, pea, from, fire, way, canHit, ProjectileUtil.computeMargin(pea)) != null) return false

            val owner = pea.entityOwner
            val changed = if (pea is PeaIce) Pea(level, owner).also { it.thawedBy = torchwood; it.damage = pea.damage }
                else PeaFire(level, owner).also { it.damage = pea.damage * DAMAGE }
            changed.knockback = pea.knockback
            changed.scale = pea.scale
            changed.setPos(from)
            changed.yRot = pea.yRot
            changed.xRot = pea.xRot
            changed.deltaMovement = pea.deltaMovement
            pea.discard()
            level.addFreshEntity(changed)
            torchwood.flareUp()
            return true
        }
    }

    /** Flares up for [FLARE_TICKS] (the action animation) once a pea has gone through. */
    private var flareTicks = 0

    /** Whether there is fire on it: water puts it out for as long as it stands in it. */
    val isBurning: Boolean get() = isAlive && !isInWater

    /** Where something moving by [movement] from [from] enters the stump or the fire above it, or null when it goes past. */
    private fun meets(from: Vec3, movement: Vec3): Vec3? {
        val fire = boundingBox.setMaxY(y + FIRE_HEIGHT * scale)
        return if (fire.contains(from)) from else fire.clip(from, from.add(movement)).orElse(null)
    }

    private fun flareUp() {
        playSound(SoundEvents.FIRECHARGE_USE, 0.25f, 1.4f + random.nextFloat() * 0.3f)
        flareTicks = FLARE_TICKS
        cooldown = -1 // the action animation, as ActionGoal starts it
    }

    override fun attackGoals() {}

    /** The model shows no fire with pose 1. */
    override fun lookPose(): Int = if (isBurning) 0 else 1

    override fun tick() {
        super.tick()
        if (flareTicks > 0 && --flareTicks == 0) cooldown = 0
        if (level().isClientSide && isBurning && tickCount > 18 && tickCount % 4 == 0) {
            level().addParticle(PazServerParticles.EMBER, getRandomX(0.35), y + 0.9 * scale, getRandomZ(0.35), 0.0, 0.0, 0.0)
        }
    }
}
