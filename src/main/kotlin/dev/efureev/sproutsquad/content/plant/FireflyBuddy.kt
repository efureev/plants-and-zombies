package dev.efureev.sproutsquad.content.plant

import dev.efureev.sproutsquad.registry.SquadBlocks
import joshxviii.plantz.entity.plant.Plant
import joshxviii.plantz.pazResource
import net.minecraft.core.BlockPos
import net.minecraft.core.particles.ParticleTypes
import net.minecraft.core.registries.Registries
import net.minecraft.server.level.ServerLevel
import net.minecraft.tags.FluidTags
import net.minecraft.tags.TagKey
import net.minecraft.util.RandomSource
import net.minecraft.world.entity.EntitySpawnReason
import net.minecraft.world.entity.EntityType
import net.minecraft.world.level.Level
import net.minecraft.world.level.LevelAccessor
import net.minecraft.world.level.biome.Biome

/**
 * Firefly Buddy: a bush with fireflies living in it. It lights the place it stands in ([shine]) and keeps the day plants
 * around it awake at night and under a roof ([keepAwake]), where they work at half speed ([Plant.worksByFireflies]).
 * See docs/en/characters/firefly_buddy.md.
 */
class FireflyBuddy(type: EntityType<out Plant>, level: Level) : Plant(type, level) {
    companion object {
        const val MAX_HEALTH = 14.0
        const val SUN_COST = 4
        /** A torch is 14. */
        const val LIGHT = 13
        /** How far to each side it keeps plants awake, in blocks, at the first tier; and up and down. */
        const val RADIUS = 4.0
        const val RADIUS_UP = 2.0
        const val EYE_HEIGHT = 0.45f
        private const val INTERVAL = 10
        /** A little more than [INTERVAL], so that the plants do not nod off in between. */
        private const val AWAKE_TICKS = 30
        /** How far away water may be where it grows wild, as for a wild firefly bush. */
        private const val WATER_RANGE = 4

        /** Where it grows wild: by the water of swamps and graveyards (`tags/worldgen/biome/plant/has_firefly_buddy.json`). */
        val HAS_FIREFLY_BUDDY: TagKey<Biome> = TagKey.create(Registries.BIOME, pazResource("plant/has_firefly_buddy"))

        /** On plant ground with water close by. */
        fun checkFireflyBuddySpawnRules(
            type: EntityType<out Plant>,
            level: LevelAccessor,
            spawnReason: EntitySpawnReason,
            pos: BlockPos,
            random: RandomSource,
        ): Boolean = checkPlantSpawnRules(type, level, spawnReason, pos, random) && (EntitySpawnReason.isSpawner(spawnReason) || isNearWater(level, pos))

        private fun isNearWater(level: LevelAccessor, pos: BlockPos): Boolean =
            BlockPos.betweenClosed(pos.offset(-WATER_RANGE, -2, -WATER_RANGE), pos.offset(WATER_RANGE, 0, WATER_RANGE))
                .any { level.getFluidState(it).`is`(FluidTags.WATER) }
    }

    override fun attackGoals() {}

    override fun tick() {
        super.tick()
        val level = level()
        if (level !is ServerLevel) {
            if (!isAsleep && isAlive && random.nextInt(12) == 0) {
                level.addParticle(ParticleTypes.FIREFLY, getRandomX(1.2), y + 0.4 + random.nextDouble() * 0.9, getRandomZ(1.2), 0.0, 0.0, 0.0)
            }
            return
        }
        if (!isAlive || isAsleep || (tickCount > 1 && (tickCount + id) % INTERVAL != 0)) return
        shine(level)
        keepAwake(level)
    }

    /**
     * The block it shines from: the one it stands in, or the one above when there is something else in there (a carpet of moss,
     * the farmland it sinks into); null when both are taken.
     */
    fun glowPos(): BlockPos? = listOf(blockPosition(), blockPosition().above())
        .firstOrNull { pos -> level().getBlockState(pos).let { it.isAir || it.`is`(SquadBlocks.FIREFLY_GLOW) } }

    /** The glow goes out by itself once there is no Firefly Buddy for it ([dev.efureev.sproutsquad.content.block.FireflyGlowBlock]). */
    private fun shine(level: ServerLevel) {
        val pos = glowPos() ?: return
        if (level.getBlockState(pos).isAir) level.setBlockAndUpdate(pos, SquadBlocks.FIREFLY_GLOW.get().defaultBlockState())
    }

    private fun keepAwake(level: ServerLevel) {
        val radius = RADIUS * specialityScale
        level.getEntitiesOfClass(Plant::class.java, boundingBox.inflate(radius, RADIUS_UP, radius)) { it.sleepsDuringNight() }
            .forEach { it.fireflyLight = AWAKE_TICKS }
    }
}
