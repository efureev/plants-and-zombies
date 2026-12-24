package dev.efureev.sproutsquad.registry

import dev.efureev.sproutsquad.content.zombie.ScarecrowLord
import joshxviii.plantz.PazMain
import joshxviii.plantz.entity.zombie.PazZombie
import net.minecraft.core.BlockPos
import net.minecraft.core.registries.Registries
import net.minecraft.resources.Identifier
import net.minecraft.tags.TagKey
import net.minecraft.util.RandomSource
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EntityType
import net.minecraft.world.entity.Mob
import net.minecraft.world.entity.SpawnPlacementTypes
import net.minecraft.world.level.ServerLevelAccessor
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.levelgen.structure.Structure
import net.minecraft.world.phys.AABB
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent

/** Spawn placements of Sprout Squad's own code, registered from [RegisterSpawnPlacementsEvent] listeners. */
object SquadSpawnPlacements {
    private const val LONE_BOSS_RANGE = 64.0

    /** Structures under the ground where the zombies of the night come out by day too. */
    private val ALWAYS_NIGHT_INSIDE: TagKey<Structure> = TagKey.create(Registries.STRUCTURE, Identifier.fromNamespaceAndPath(PazMain.MODID, "always_night_inside"))

    /**
     * The original's rules for zombies, and in the wild only while the night lasts: the graveyard also spawns zombies by day.
     * Inside a structure of [ALWAYS_NIGHT_INSIDE] it always lasts.
     */
    fun checkNightSpawnRules(type: EntityType<out Mob>, level: ServerLevelAccessor, reason: EntitySpawnReason, pos: BlockPos, random: RandomSource): Boolean =
        (reason != EntitySpawnReason.NATURAL || !level.level.isBrightOutside || level.level.structureManager().getStructureWithPieceAt(pos, ALWAYS_NIGHT_INSIDE).isValid) &&
            PazZombie.checkPazZombieSpawnRules(type, level, reason, pos, random)

    /** A boss: never a reinforcement (see MachineReinforcements), and in the wild never two of them within [LONE_BOSS_RANGE] blocks. */
    fun checkScarecrowLordSpawnRules(type: EntityType<out Mob>, level: ServerLevelAccessor, reason: EntitySpawnReason, pos: BlockPos, random: RandomSource): Boolean =
        reason != EntitySpawnReason.REINFORCEMENT && checkNightSpawnRules(type, level, reason, pos, random) &&
            (reason != EntitySpawnReason.NATURAL || level.getEntitiesOfClass(ScarecrowLord::class.java, AABB(pos).inflate(LONE_BOSS_RANGE)).isEmpty())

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
