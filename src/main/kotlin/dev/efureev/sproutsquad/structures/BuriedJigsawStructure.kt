package dev.efureev.sproutsquad.structures

import com.mojang.datafixers.util.Either
import com.mojang.serialization.Codec
import com.mojang.serialization.MapCodec
import com.mojang.serialization.codecs.RecordCodecBuilder
import dev.efureev.sproutsquad.registry.SquadStructureTypes
import net.minecraft.core.BlockPos
import net.minecraft.core.Holder
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.level.levelgen.structure.BoundingBox
import net.minecraft.world.level.levelgen.structure.Structure
import net.minecraft.world.level.levelgen.structure.StructureType
import net.minecraft.world.level.levelgen.structure.pools.DimensionPadding
import net.minecraft.world.level.levelgen.structure.pools.JigsawPlacement
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool
import net.minecraft.world.level.levelgen.structure.pools.alias.PoolAliasLookup
import net.minecraft.world.level.levelgen.structure.structures.JigsawStructure
import net.minecraft.world.level.levelgen.structure.templatesystem.LiquidSettings
import java.util.Optional
import kotlin.math.abs

/**
 * A jigsaw structure that lies under the ground with only its first piece, the entrance, on the surface. A plain jigsaw
 * structure is put at one depth under the entrance wherever the ground goes from there: on the hills where graveyards
 * lie, every second Crypt had a room sticking out of a slope, and every fourth an entrance in water.
 *
 * This one looks for a place in its chunk where the ground at the entrance is dry and even, takes the shallowest
 * of its [entrances] with which every other piece is covered by [cover] blocks of ground, and is not built where there is none.
 * The choice is made in [findGenerationPoint], so `/locate` and the maps know about it.
 */
class BuriedJigsawStructure(
    settings: StructureSettings, private val entrances: List<Entrance>, private val size: Int, private val maxDistance: Int, private val cover: Int,
) : Structure(settings) {
    /** A [pool] of first pieces whose floor lies [depth] blocks under their layer in the ground's surface. */
    class Entrance(val pool: Holder<StructureTemplatePool>, val depth: Int)

    override fun findGenerationPoint(context: GenerationContext): Optional<GenerationStub> {
        val chunk = context.chunkPos()
        val heights = context.heightAccessor()
        if (!context.couldStructureExistInColumn(chunk.middleBlockX, chunk.middleBlockZ, heights.minY, heights.maxY)) return Optional.empty()
        val ground = Ground(context)
        for (entrance in entrances) for (place in PLACES) {
            val start = BlockPos(chunk.getBlockX(place % 16), -entrance.depth, chunk.getBlockZ(place / 16))
            val stub = JigsawPlacement.addPieces(context, entrance.pool, Optional.empty(), size, start, false, Optional.of(Heightmap.Types.WORLD_SURFACE_WG),
                JigsawStructure.MaxDistance(maxDistance), PoolAliasLookup.EMPTY, DimensionPadding.ZERO, LiquidSettings.IGNORE_WATERLOGGING).orElse(null) ?: continue
            if (!ground.isEvenAndDry(stub.position())) continue
            val pieces = stub.piecesBuilder // laid out here: the same pieces are then built
            if (pieces.build().pieces().drop(1).all { ground.covers(it.boundingBox) }) return Optional.of(GenerationStub(stub.position(), Either.right(pieces)))
        }
        return Optional.empty()
    }

    /** The surface before caves are cut into it; a column's height is slow to compute, and pieces ask for the same ones. */
    private inner class Ground(private val context: GenerationContext) {
        private val solid = HashMap<Long, Int>()

        private fun height(x: Int, z: Int, map: Heightmap.Types) = context.chunkGenerator().getFirstFreeHeight(x, z, map, context.heightAccessor(), context.randomState())
        private fun solidHeight(x: Int, z: Int) = solid.getOrPut(BlockPos.asLong(x, 0, z)) { height(x, z, Heightmap.Types.OCEAN_FLOOR_WG) }

        /** Around an entrance with its middle at [center] one can walk in from the ground: no step higher than a block, no water. */
        fun isEvenAndDry(center: BlockPos): Boolean {
            val floor = solidHeight(center.x, center.z)
            return EDGE.all { dx -> EDGE.all { dz ->
                val (x, z) = center.x + dx to center.z + dz
                abs(solidHeight(x, z) - floor) <= 1 && height(x, z, Heightmap.Types.WORLD_SURFACE_WG) == solidHeight(x, z)
            } }
        }

        fun covers(piece: BoundingBox) = across(piece.minX(), piece.maxX()).all { x -> across(piece.minZ(), piece.maxZ()).all { z -> solidHeight(x, z) - 1 - piece.maxY() >= cover } }

        private fun across(from: Int, to: Int) = (from..to step STEP) + to
    }

    override fun type(): StructureType<*> = SquadStructureTypes.BURIED_JIGSAW.get()

    companion object {
        /** Where in its chunk (x + 16 z) the structure may begin, the corner first like a plain jigsaw structure. */
        private val PLACES = listOf(0, 8, 8 * 16, 8 * 16 + 8, 4 * 16 + 4, 4 * 16 + 12, 12 * 16 + 4, 12 * 16 + 12)
        /** The columns looked at along each side of an entrance seven blocks wide: its middle, its edges and the ground beside it. */
        private val EDGE = listOf(-4, 0, 4)
        private const val STEP = 2

        private val ENTRANCE_CODEC: Codec<Entrance> = RecordCodecBuilder.create { i ->
            i.group(StructureTemplatePool.CODEC.fieldOf("pool").forGetter(Entrance::pool), Codec.intRange(1, 256).fieldOf("depth").forGetter(Entrance::depth)).apply(i, ::Entrance)
        }
        val CODEC: MapCodec<BuriedJigsawStructure> = RecordCodecBuilder.mapCodec { i ->
            i.group(
                settingsCodec(i),
                ENTRANCE_CODEC.listOf(1, 16).fieldOf("entrances").forGetter { it.entrances },
                Codec.intRange(0, 20).fieldOf("size").forGetter { it.size },
                Codec.intRange(1, 128).fieldOf("max_distance_from_center").forGetter { it.maxDistance },
                Codec.intRange(0, 64).optionalFieldOf("cover", 2).forGetter { it.cover },
            ).apply(i, ::BuriedJigsawStructure)
        }
    }
}
