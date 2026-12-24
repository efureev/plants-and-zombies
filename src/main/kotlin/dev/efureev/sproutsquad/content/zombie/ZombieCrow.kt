package dev.efureev.sproutsquad.content.zombie

import dev.efureev.sproutsquad.registry.SquadSounds
import joshxviii.plantz.ai.ZombieState
import joshxviii.plantz.entity.zombie.PazZombie
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.sounds.SoundEvent
import net.minecraft.sounds.SoundEvents
import net.minecraft.world.DifficultyInstance
import net.minecraft.world.damagesource.DamageSource
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.SpawnGroupData
import net.minecraft.world.item.ItemStack
import net.minecraft.world.level.Level
import net.minecraft.world.level.ServerLevelAccessor
import net.minecraft.world.level.block.state.BlockState

/** Zombie Crow, called by the [ScarecrowLord]: a small, quick flyer with little health. It flies like the original's Zombat. */
class ZombieCrow(type: EntityType<out ZombieCrow>, level: Level) : PazZombie(type, level) {
    companion object {
        const val MAX_HEALTH = 8.0
        const val FLYING_SPEED = 0.42
        const val SIGHT = 32.0
    }

    override fun tick() {
        super.tick()
        if (!isFlying && level() is ServerLevel) isFlying = true // however it came: `/summon` with data skips finalizeSpawn
    }

    override fun finalizeSpawn(level: ServerLevelAccessor, difficulty: DifficultyInstance, spawnReason: EntitySpawnReason, groupData: SpawnGroupData?): SpawnGroupData? {
        val data = super.finalizeSpawn(level, difficulty, spawnReason, groupData)
        isFlying = true
        state = ZombieState.IDLE // birds do not dig themselves out of the ground
        return data
    }

    override fun handleAttributes(difficultyModifier: Float, spawnReason: EntitySpawnReason) {}
    override fun canEquipBalloons(): Boolean = false
    override fun canEquipDuckyInWater(): Boolean = false
    override fun canPickUpLoot(): Boolean = false
    override fun canBreakDoors(): Boolean = false
    override fun canHoldItem(itemStack: ItemStack): Boolean = false

    override fun getDefaultGravity(): Double = 0.0
    override fun checkFallDamage(ya: Double, onGround: Boolean, onState: BlockState, pos: BlockPos) {}

    override fun getAmbientSound(): SoundEvent = SquadSounds.ZOMBIE_CROW_AMBIENT.get()
    override fun getHurtSound(source: DamageSource): SoundEvent = SquadSounds.ZOMBIE_CROW_HURT.get()
    override fun getDeathSound(): SoundEvent = SquadSounds.ZOMBIE_CROW_DEATH.get()
    override fun getStepSound(): SoundEvent = SoundEvents.EMPTY
}
