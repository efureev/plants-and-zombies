package dev.efureev.sproutsquad.content.zombie

import dev.efureev.sproutsquad.registry.SquadAttachments
import dev.efureev.sproutsquad.registry.SquadEffects
import dev.efureev.sproutsquad.registry.SquadSounds
import joshxviii.plantz.entity.plant.Plant
import joshxviii.plantz.entity.zombie.PazZombie
import joshxviii.plantz.isHypnotized
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.network.syncher.EntityDataAccessor
import net.minecraft.network.syncher.EntityDataSerializers
import net.minecraft.network.syncher.SynchedEntityData
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents
import net.minecraft.tags.DamageTypeTags
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.Entity
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.monster.zombie.Zombie
import net.minecraft.world.entity.projectile.Projectile
import net.minecraft.world.entity.projectile.ProjectileDeflection
import net.minecraft.world.level.Level
import net.minecraft.world.level.storage.ValueInput
import net.minecraft.world.level.storage.ValueOutput

/**
 * Bedsheet Ghost: a zombie under a bedsheet that plays a ghost, and the game plays along.
 *
 * - It walks through plants, Wall-nuts included, and leaves them alone: it is after players and villagers.
 * - The first hit goes through it, a projectile flies on behind it. The hit leaves a hole in the sheet
 *   ([sheetWhole]), and nobody falls for the trick twice: from then on hits land.
 * - While an Eyeblossom Watcher keeps it in its sight (the Spotted effect), it is a zombie like any other: hits
 *   land, plants stop it, and it goes for them.
 */
class BedsheetGhost(type: EntityType<out BedsheetGhost>, level: Level) : PazZombie(type, level) {
    companion object {
        const val MAX_HEALTH = 16.0
        /** A projectile takes a tick or two to leave the ghost's box; longer than this it is not the same flight. */
        private const val FLIGHT_THROUGH_TICKS = 40
        private const val TAG_WHOLE = "sproutsquad:sheet_whole"

        private val SHEET_WHOLE: EntityDataAccessor<Boolean> = SynchedEntityData.defineId(BedsheetGhost::class.java, EntityDataSerializers.BOOLEAN)

        /** Vanilla's hook for shields and Breezes, with nothing done to the projectile: it flies on as if there were nobody. */
        private val FLIES_THROUGH = ProjectileDeflection { _, _, _, _ -> }
    }

    /** Whether nothing has gone through the sheet yet. Synced: a sheet with a hole has its own texture. */
    var sheetWhole: Boolean
        get() = entityData.get(SHEET_WHOLE)
        set(value) = entityData.set(SHEET_WHOLE, value)

    /** Projectiles on their way through it, and when they came in: they would hit it on their way out. */
    private val flyingThrough = HashMap<Int, Int>()

    override fun defineSynchedData(entityData: SynchedEntityData.Builder) {
        super.defineSynchedData(entityData)
        entityData.define(SHEET_WHOLE, true)
    }

    override fun addAdditionalSaveData(output: ValueOutput) {
        super.addAdditionalSaveData(output)
        output.putBoolean(TAG_WHOLE, sheetWhole)
    }

    override fun readAdditionalSaveData(input: ValueInput) {
        super.readAdditionalSaveData(input)
        sheetWhole = input.getBooleanOr(TAG_WHOLE, true)
    }

    /** An Eyeblossom Watcher sees who is under the sheet. */
    fun isSeenThrough(): Boolean =
        if (level().isClientSide) getExistingDataOrNull(SquadAttachments.SPOTTED) == true else hasEffect(SquadEffects.SPOTTED)

    // region Plants are not in its way
    private fun walksThrough(entity: Entity): Boolean = entity is Plant && !isSeenThrough()

    override fun canCollideWith(entity: Entity): Boolean = !walksThrough(entity) && super.canCollideWith(entity)

    override fun doPush(entity: Entity) {
        if (!walksThrough(entity)) super.doPush(entity)
    }

    override fun push(entity: Entity) {
        if (!walksThrough(entity)) super.push(entity)
    }

    override fun canAttack(target: LivingEntity): Boolean = !walksThrough(target) && super.canAttack(target)
    // endregion

    // region The first hit goes through
    override fun deflection(projectile: Projectile): ProjectileDeflection {
        if (projectile.id in flyingThrough) return FLIES_THROUGH
        if (!sheetWhole || isSeenThrough() || isFriend(projectile.owner)) return super.deflection(projectile)
        flyingThrough[projectile.id] = tickCount
        (level() as? ServerLevel)?.let(::tearSheet)
        return FLIES_THROUGH
    }

    override fun hurtServer(level: ServerLevel, source: DamageSource, damage: Float): Boolean {
        // a hit is what somebody does to it: fire, falls and `/kill` are not
        val hit = source.entity.let { it != null && it != this && !isFriend(it) } && !source.`is`(DamageTypeTags.BYPASSES_INVULNERABILITY)
        if (hit && sheetWhole && !isSeenThrough()) {
            tearSheet(level)
            return false
        }
        return super.hurtServer(level, source, damage).also { hurt -> if (hurt && hit && sheetWhole) tearSheet(level) }
    }

    private fun tearSheet(level: ServerLevel) {
        sheetWhole = false
        playSound(SquadSounds.BEDSHEET_GHOST_FLUTTER.get(), 1f, 0.9f + random.nextFloat() * 0.2f)
        level.sendParticles(ParticleTypes.POOF, x, y + bbHeight * 0.6, z, 10, 0.3, 0.4, 0.3, 0.02)
    }

    /** Other zombies on its side do not hurt it anyway (PazZombie.hurtServer), so their shots leave no hole either. */
    private fun isFriend(entity: Entity?): Boolean = entity is Zombie && entity.isHypnotized() == isHypnotized()
    // endregion

    override fun tick() {
        super.tick()
        if (flyingThrough.isNotEmpty()) flyingThrough.values.removeIf { tickCount - it > FLIGHT_THROUGH_TICKS }
    }

    override fun getAmbientSound(): SoundEvent = SquadSounds.BEDSHEET_GHOST_AMBIENT.get()
    override fun getStepSound(): SoundEvent = SoundEvents.WOOL_STEP

    /** A swimming ring over the sheet would give everything away. */
    override fun canEquipDuckyInWater(): Boolean = false
}
