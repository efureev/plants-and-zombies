package dev.efureev.sproutsquad.content.plant

import dev.efureev.sproutsquad.registry.SquadEffects
import joshxviii.plantz.ai.goal.ActionGoal
import joshxviii.plantz.entity.plant.Plant
import joshxviii.plantz.pazResource
import net.minecraft.core.registries.Registries
import net.minecraft.sounds.SoundEvents
import net.minecraft.tags.TagKey
import net.minecraft.world.effect.MobEffectInstance
import net.minecraft.world.effect.MobEffects
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.attributes.Attributes
import net.minecraft.world.entity.monster.Enemy
import net.minecraft.world.entity.monster.zombie.Zombie
import net.minecraft.world.level.Level
import net.minecraft.world.level.biome.Biome

/**
 * Eyeblossom Watcher: a flower with one big eye and a small one that looks where it likes. It sleeps by day; at night it
 * marks every zombie it sees within [RANGE] blocks: they glow through walls and take a fifth more damage from everyone
 * ([dev.efureev.sproutsquad.content.effect.SpottedEffect]). It hurts nobody itself.
 * See docs/en/characters/eyeblossom_watcher.md.
 */
class EyeblossomWatcher(type: EntityType<out Plant>, level: Level) : Plant(type, level), SquadPlantLook {
    companion object {
        const val MAX_HEALTH = 16.0
        const val SUN_COST = 5
        const val RANGE = 12.0
        /** The middle of the big eye. Below one block, so that a ceiling one block up does not choke it. */
        const val EYE_HEIGHT = 0.7f
        /** It looks around every two seconds; a mark lasts longer, so it does not blink while the zombie stays in sight. */
        const val COOLDOWN = 40
        const val ACTION_DELAY = 6
        const val MARK_TICKS = 100
        private const val LOOK_INTERVAL = 5

        /** Where it grows wild: pale gardens and graveyards (`tags/worldgen/biome/plant/has_eyeblossom_watcher.json`). */
        val HAS_EYEBLOSSOM_WATCHER: TagKey<Biome> = TagKey.create(Registries.BIOME, pazResource("plant/has_eyeblossom_watcher"))
    }

    override fun attackGoals() {}

    override fun sleepsDuringDay(): Boolean = true

    override fun registerGoals() {
        super.registerGoals()
        goalSelector.addGoal(2, WatchGoal(this))
    }

    /** Whether the eye was open on the last tick, to hear it open and close; unknown right after loading. */
    private var eyeWasOpen: Boolean? = null

    override fun tick() {
        super.tick()
        if (level().isClientSide) return
        val open = !isAsleep
        if (eyeWasOpen == !open) playSound(if (open) SoundEvents.EYEBLOSSOM_OPEN_LONG else SoundEvents.EYEBLOSSOM_CLOSE_LONG, 1f, 1f)
        eyeWasOpen = open
        if (!open) isAggressive = false
    }

    /** `alert`: the eye narrowed to a slit while it has a zombie in sight (the synced [isAggressive]). Plain while dying or asleep. */
    override fun lookSuffix(actionMillis: Long?): String? = if (isAggressive && !isAsleep && deathTime <= 0) "alert" else null

    /** Whom it marks: the enemies the plants shoot at, in its sight, the nearest first. */
    fun enemiesInSight(): List<LivingEntity> {
        val range = getAttributeValue(Attributes.FOLLOW_RANGE)
        return level().getEntitiesOfClass(LivingEntity::class.java, boundingBox.inflate(range)) {
            it.isAlive && it !is Plant && (it is Zombie || (it is Enemy && isTame)) && canAttack(it)
                && distanceToSqr(it) <= range * range && sensing.hasLineOfSight(it)
        }.sortedBy { distanceToSqr(it) }
    }

    private class WatchGoal(val watcher: EyeblossomWatcher) : ActionGoal(watcher, cooldownTime = COOLDOWN, actionDelay = ACTION_DELAY) {
        private var watched: LivingEntity? = null

        override fun startOnCooldown(): Boolean = false

        override fun canUse(): Boolean = watcher.isAlive && !watcher.isAsleep && !watcher.isGrowingSeeds

        override fun stop() {
            super.stop()
            watched = null
            watcher.isAggressive = false
        }

        override fun tick() {
            super.tick()
            watched?.takeIf { it.isAlive }?.let { watcher.lookControl.setLookAt(it, 180f, 180f) }
        }

        override fun canDoAction(): Boolean {
            if (watcher.cooldown > 0 || actionTimer != -1 || watcher.tickCount % LOOK_INTERVAL != 0) return false
            watched = watcher.enemiesInSight().firstOrNull()
            watcher.isAggressive = watched != null
            return watched != null
        }

        override fun doAction(): Boolean {
            val ticks = (MARK_TICKS * watcher.specialityScale).toInt()
            val seen = watcher.enemiesInSight()
            seen.forEach {
                it.addEffect(MobEffectInstance(SquadEffects.SPOTTED, ticks, 0, true, false, true), watcher)
                it.addEffect(MobEffectInstance(MobEffects.GLOWING, ticks, 0, true, false, false), watcher)
            }
            if (seen.isNotEmpty()) watcher.playSound(SoundEvents.EYEBLOSSOM_IDLE, 0.6f, 1.3f)
            return seen.isNotEmpty()
        }
    }
}
