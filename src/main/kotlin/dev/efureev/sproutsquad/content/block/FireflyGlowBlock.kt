package dev.efureev.sproutsquad.content.block

import dev.efureev.sproutsquad.content.plant.FireflyBuddy
import net.minecraft.core.BlockPos
import net.minecraft.server.level.ServerLevel
import net.minecraft.util.RandomSource
import net.minecraft.world.level.BlockGetter
import net.minecraft.world.level.Level
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.RenderShape
import net.minecraft.world.level.block.state.BlockState
import net.minecraft.world.phys.AABB
import net.minecraft.world.phys.shapes.CollisionContext
import net.minecraft.world.phys.shapes.Shapes
import net.minecraft.world.phys.shapes.VoxelShape

/**
 * The light of a [FireflyBuddy]: unseen, nothing to touch, gives way to any block or water. The plant puts it where it
 * stands; the block looks for its plant every [CHECK_TICKS] and goes out without one, however the plant went (killed,
 * moved by a command, carried off on a head, lost in a crash).
 */
class FireflyGlowBlock(properties: Properties) : Block(properties) {
    companion object {
        private const val CHECK_TICKS = 20
    }

    override fun onPlace(state: BlockState, level: Level, pos: BlockPos, oldState: BlockState, movedByPiston: Boolean) {
        level.scheduleTick(pos, this, CHECK_TICKS)
    }

    override fun tick(state: BlockState, level: ServerLevel, pos: BlockPos, random: RandomSource) {
        // a plant shining from here stands in this block or in the one below
        val hasPlant = level.getEntitiesOfClass(FireflyBuddy::class.java, AABB(pos).expandTowards(0.0, -1.0, 0.0)) { it.isAlive && !it.isAsleep && it.glowPos() == pos }.isNotEmpty()
        if (hasPlant) level.scheduleTick(pos, this, CHECK_TICKS) else level.removeBlock(pos, false)
    }

    override fun getShape(state: BlockState, level: BlockGetter, pos: BlockPos, context: CollisionContext): VoxelShape = Shapes.empty()

    override fun getRenderShape(state: BlockState): RenderShape = RenderShape.INVISIBLE

    override fun propagatesSkylightDown(state: BlockState): Boolean = true

    override fun getShadeBrightness(state: BlockState, level: BlockGetter, pos: BlockPos): Float = 1f
}
