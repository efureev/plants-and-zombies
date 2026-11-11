package joshxviii.plantz.entity.plant

import dev.efureev.sproutsquad.fixes.SquashAttackGoal
import joshxviii.plantz.ai.PlantState
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.state.BlockState

class Squash(type: EntityType<out Plant>, level: Level) : Plant(type, level) {

    companion object {
        private val SQUASH_MODIFIER = AttributeModifier(
            pazResource("squash"), 100.0, AttributeModifier.Operation.ADD_MULTIPLIED_BASE
        )
        val SQUASH_TIME_ID: EntityDataAccessor<Int> = SynchedEntityData.defineId<Int>(Squash::class.java, EntityDataSerializers.INT)
    }

    var squashTime: Int
        get() = this.entityData.get(SQUASH_TIME_ID)
        set(value) = this.entityData.set(SQUASH_TIME_ID, value)

    override fun tick() {
        super.tick()
        if (squashTime > 0) {
            squashTime++
            if (squashTime>10 && onGround()) {
                squashTime=0
                squash()
            }
        }
    }

    private fun squash() {
        playSound(SoundEvents.SLIME_BLOCK_BREAK, 1.5f, 0.8f)
        (level() as? ServerLevel)?.let {
            it.sendParticles(
                BlockParticleOption(ParticleTypes.BLOCK, it.getBlockState(blockPosition().below())),
                x, y, z,
                50, 1.2, 0.4, 1.2, 0.2
            )
        }
        val range = 4.5
        val candidates = level().getEntities(this, boundingBox.inflate(range)) { entity ->
            entity is LivingEntity && entity.isAlive && !entity.hasSameRootOwner(this) && owner != entity
        }
        for (entity in candidates) {
            val damage : Float = this.attributes.getValue(Attributes.ATTACK_DAMAGE).toFloat()
            val distance = entity.distanceToSqr(this)
            (level() as? ServerLevel)?.let { level ->
                val drop = (1.0 - (distance / (range*range))).toFloat()
                val dmg = damage * drop
                if(entity.hurtServer(level, damageSources().source(PazDamageTypes.PLANT, this, this), dmg)) {
                    entity.applyImpulse(entity.position().subtract(this.position()).normalize().add(0.0, 0.5, 0.0), pow = drop * 0.75f)
                }
            }
        }
        snapTo(position(), clampYRot(yRot), xRot)
    }

    override fun registerGoals() {
        super.registerGoals()
        goalSelector.addGoal(2, SquashGoal(this))
        this.targetSelector.addGoal(4, NearestAttackableTargetGoal(this, LivingEntity::class.java, 5, true, false) { target, level ->
            target !is Plant
                && (target is Zombie
                || (target is Enemy && isTame)
                || (target is Player && !isTame))
        })
    }
    // No HurtByTargetGoal from Plant: a squash never attacks players, so a player target would block it.
    override fun attackGoals() {
        this.goalSelector.addGoal(1, SquashAttackGoal(this))
        this.targetSelector.addGoal(4, NearestAttackableTargetGoal(this, LivingEntity::class.java, 5, true, false) { target, _ ->
            SquashAttackGoal.isSquashTarget(this, target)
        })
    }
    override fun canLookAround(): Boolean = false
    override fun canSurviveOn(block: BlockState): Boolean = true
    // The plant state is synced, so client and server agree: no grid snapping during the attack (leap).
    override fun clampToGrid(): Boolean = state != PlantState.ACTION && !getBlockBelow().getCollisionShape(level(), blockPosition().below()).isEmpty
}
