package dev.efureev.sproutsquad.content.plant

import net.minecraft.world.entity.Entity
import net.minecraft.world.level.ClipContext
import net.minecraft.world.level.levelgen.Heightmap
import net.minecraft.world.phys.HitResult
import net.minecraft.world.phys.Vec3
import net.minecraft.world.phys.shapes.CollisionContext

/**
 * Nothing over this entity's head that a projectile thrown in a high arc would hit, by the projectile's own rules:
 * blocks with collision count (glass and leaves too), water does not (it flies through). A ray straight up from the
 * eyes to just above the column's highest block of any kind (scaffolding is not in the motion-blocking heightmap).
 */
fun Entity.isUnderOpenSky(): Boolean {
    val level = level()
    val from = eyePosition
    val top = level.getHeight(Heightmap.Types.WORLD_SURFACE, blockX, blockZ) + 1.0
    if (from.y >= top) return true
    // collision as for something coming down from above: scaffolding has its plates (a rising projectile gets stuck in
    // them too: its in-block check sees scaffolding as from above), leaves are solid, water is not
    val up = ClipContext(from, Vec3(from.x, top, from.z), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE,
        CollisionContext.positionContext(top))
    return level.clip(up).type == HitResult.Type.MISS
}
