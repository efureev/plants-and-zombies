package dev.efureev.sproutsquad.fixes

import dev.efureev.sproutsquad.content.plant.isUnderOpenSky
import joshxviii.plantz.entity.plant.Plant
import net.minecraft.world.entity.LivingEntity
import net.minecraft.world.entity.ai.goal.target.NearestAttackableTargetGoal
import net.minecraft.world.entity.ai.targeting.TargetingConditions

/**
 * Targets for the pults, which throw in a high arc: whatever they see and, when both stand under the open sky,
 * also what is behind a wall.
 *
 * The original passes mustSee = false, but that only keeps a target that went out of sight: looking for a new
 * one, vanilla's goal always asks for line of sight, so a wall one block high hid zombies from a Cabbage Pult.
 * Under a roof a high arc hits the ceiling, so there a pult still has to see its target, and it lets go of one
 * that went under a roof out of its sight.
 */
class PultTargetGoal(private val pult: Plant, selector: TargetingConditions.Selector) : NearestAttackableTargetGoal<LivingEntity>(
    pult, LivingEntity::class.java, 5, false, false,
    { target, level -> selector.test(target, level) && canReach(pult, target) }
) {
    private var ticksOutOfReach = 0

    init {
        targetConditions.ignoreLineOfSight()
    }

    override fun start() {
        super.start()
        ticksOutOfReach = 0
    }

    override fun canContinueToUse(): Boolean {
        if (!super.canContinueToUse()) return false
        val target = pult.target ?: return false
        ticksOutOfReach = if (canReach(pult, target)) 0 else ticksOutOfReach + 1
        return ticksOutOfReach <= reducedTickDelay(FORGET_TICKS)
    }

    companion object {
        /** As long as vanilla remembers a target it has to see. */
        private const val FORGET_TICKS = 60

        private fun canReach(pult: Plant, target: LivingEntity): Boolean =
            pult.isUnderOpenSky() && target.isUnderOpenSky() || pult.sensing.hasLineOfSight(target)
    }
}
