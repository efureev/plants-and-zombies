package dev.efureev.sproutsquad.registry

import joshxviii.plantz.entity.zombie.PazZombie
import net.minecraft.core.BlockPos
import net.minecraft.util.RandomSource
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.SpawnPlacementTypes
import net.minecraft.world.level.ServerLevelAccessor
import net.minecraft.world.level.levelgen.Heightmap
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent

/** Spawn placements of Sprout Squad's own code, registered from [RegisterSpawnPlacementsEvent] listeners. */
object SquadSpawnPlacements {
    /** The original's rules for zombies, and in the wild only while the night lasts: the graveyard also spawns zombies by day. */
    fun checkNightSpawnRules(type: EntityType<out Mob>, level: ServerLevelAccessor, reason: EntitySpawnReason, pos: BlockPos, random: RandomSource): Boolean =
        (reason != EntitySpawnReason.NATURAL || !level.level.isBrightOutside) && PazZombie.checkPazZombieSpawnRules(type, level, reason, pos, random)

    /**
     * The placement the original gives its zombies (the defaults of PazSpawnPlacements.registerSpawnPlacement):
     * on the ground, in the dark, never on Peaceful. A boss passes [asReinforcement] = false: the last REPLACE for a type
     * wipes out the others, so this one rule has to hold both (see MachineReinforcements).
     */
    fun <T : PazZombie> likeOriginalZombies(event: RegisterSpawnPlacementsEvent, type: EntityType<T>, asReinforcement: Boolean = true) {
        event.register(type, SpawnPlacementTypes.ON_GROUND, Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
            { mob, level, reason, pos, random ->
                (asReinforcement || reason != EntitySpawnReason.REINFORCEMENT) &&
                    PazZombie.checkPazZombieSpawnRules(mob, level, reason, pos, random)
            }, RegisterSpawnPlacementsEvent.Operation.REPLACE)
    }
}
