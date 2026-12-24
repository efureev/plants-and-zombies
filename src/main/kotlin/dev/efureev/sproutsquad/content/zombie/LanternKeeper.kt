package dev.efureev.sproutsquad.content.zombie

import dev.efureev.sproutsquad.registry.SquadItems
import dev.efureev.sproutsquad.registry.SquadSounds
import joshxviii.plantz.entity.zombie.PazZombie
import joshxviii.plantz.entity.zombie.ZombieRobot
import joshxviii.plantz.isHypnotized
import joshxviii.plantz.pazResource
import net.minecraft.core.particles.ItemParticleOption
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.syncher.EntityDataAccessor
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.resources.Identifier
import net.minecraft.server.level.ServerLevel
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.ai.attributes.AttributeModifier
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.monster.zombie.Zombie
import net.minecraft.world.level.Level
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput

/**
 * Lantern Keeper: a night watchman whose lantern shows the others the way.
 *
 * - While the lantern burns, the zombies within [RADIUS] blocks walk faster (vanilla's Speed II, renewed twice a second).
 * - [HITS_TO_LOSE_LANTERN] hits knock it out. In the dark the Keeper is lost: half as fast, and it sees only
 *   [DARK_SIGHT] blocks far, so it forgets whom it was after and wanders about.
 */
class LanternKeeper(type: EntityType<out LanternKeeper>, level: Level) : PazZombie(type, level) {
    companion object {
        const val MAX_HEALTH = 24.0
        const val SPEED = 0.21
        const val RADIUS = 8.0
        const val HITS_TO_LOSE_LANTERN = 4
        const val DARK_SIGHT = 6.0
        private const val RENEW_INTERVAL = 10
        private const val SPEED_TICKS = 40
        private const val SPEED_LEVEL = 1
        private const val TAG_LANTERN = "sproutsquad:lantern"
        private const val TAG_HITS = "sproutsquad:lantern_hits"

        private val HAS_LANTERN: EntityDataAccessor<Boolean> = SynchedEntityData.defineId(LanternKeeper::class.java, EntityDataSerializers.BOOLEAN)
        private val LOST_ID: Identifier = pazResource("lost_without_lantern")
    }

    /** Synced: the model carries the lantern while there is one. */
    var hasLantern: Boolean
        get() = entityData.get(HAS_LANTERN)
        private set(value) = entityData.set(HAS_LANTERN, value)

    private var lanternHits = 0

    override fun defineSynchedData(entityData: SynchedEntityData.Builder) {
        super.defineSynchedData(entityData)
        entityData.define(HAS_LANTERN, true)
    }

    override fun addAdditionalSaveData(output: ValueOutput) {
        super.addAdditionalSaveData(output)
        output.putBoolean(TAG_LANTERN, hasLantern)
        output.putInt(TAG_HITS, lanternHits)
    }

    override fun readAdditionalSaveData(input: ValueInput) {
        super.readAdditionalSaveData(input)
        hasLantern = input.getBooleanOr(TAG_LANTERN, true)
        lanternHits = input.getIntOr(TAG_HITS, 0)
        if (!hasLantern) getLost() // the modifiers are not saved
    }

    override fun tick() {
        super.tick()
        val level = level() as? ServerLevel ?: return
        if (hasLantern && isAlive && (tickCount + id) % RENEW_INTERVAL == 0) showTheWay(level)
    }

    private fun showTheWay(level: ServerLevel) {
        level.getEntitiesOfClass(Zombie::class.java, boundingBox.inflate(RADIUS)) {
            it !== this && it.isAlive && it !is ZombieRobot && it.isHypnotized() == isHypnotized() && it.distanceToSqr(this) <= RADIUS * RADIUS
        }.forEach { it.addEffect(MobEffectInstance(MobEffects.SPEED, SPEED_TICKS, SPEED_LEVEL), this) }
    }

    override fun hurtServer(level: ServerLevel, source: DamageSource, damage: Float): Boolean {
        val hurt = super.hurtServer(level, source, damage)
        if (hurt && hasLantern && source.entity != null && ++lanternHits >= HITS_TO_LOSE_LANTERN) loseLantern(level)
        return hurt
    }

    fun loseLantern(level: ServerLevel) {
        if (!hasLantern) return
        hasLantern = false
        playSound(SquadSounds.LANTERN_KEEPER_LANTERN_BREAK.get(), 1f, 0.95f + random.nextFloat() * 0.1f)
        val side = lookAngle.multiply(0.6, 0.0, 0.6)
        level.sendParticles(ItemParticleOption(ParticleTypes.ITEM, SquadItems.KEEPERS_LANTERN.get()), x + side.x, y + 1.0, z + side.z, 12, 0.1, 0.1, 0.1, 0.08)
        level.sendParticles(ParticleTypes.SMOKE, x + side.x, y + 1.0, z + side.z, 8, 0.1, 0.1, 0.1, 0.02)
        getLost()
    }

    private fun getLost() {
        getAttribute(Attributes.MOVEMENT_SPEED)?.addOrUpdateTransientModifier(AttributeModifier(LOST_ID, -0.5, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL))
        getAttribute(Attributes.FOLLOW_RANGE)?.let {
            it.removeModifier(LOST_ID)
            it.addTransientModifier(AttributeModifier(LOST_ID, DARK_SIGHT / it.value - 1.0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL))
        }
        if (target != null) target = null
        navigation.stop()
    }
}
