package dev.efureev.sproutsquad.client.model

import joshxviii.plantz.pazResource
import joshxviii.plantz.renderer.entity.plant.PlantRenderState
import net.minecraft.client.animation.AnimationChannel
import net.minecraft.client.animation.AnimationChannel.Interpolations.CATMULLROM
import net.minecraft.client.animation.AnimationChannel.Interpolations.LINEAR
import net.minecraft.client.animation.AnimationChannel.Targets.ROTATION
import net.minecraft.client.animation.AnimationChannel.Targets.SCALE
import net.minecraft.client.animation.AnimationDefinition
import net.minecraft.client.animation.Keyframe
import net.minecraft.client.animation.KeyframeAnimations.degreeVec
import net.minecraft.client.animation.KeyframeAnimations.scaleVec
import net.minecraft.client.model.geom.ModelLayerLocation
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeListBuilder
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.geom.builders.MeshDefinition

/**
 * Torchwood: a stump with a cross face, a broken branch with one green leaf and a fire burning in its hollow top.
 *
 * Parts: body → roots, trunk (splinters, knot) → branch → leaf; trunk → fire (two crossed planes) → core.
 * Texture 64×64, drawn by `art/torchwood/draw_torchwood.py`.
 */
class TorchwoodModel(root: ModelPart) : SquadPlantModel(
    root,
    init = TorchwoodAnimation.init,
    idle = TorchwoodAnimation.idle,
    action = TorchwoodAnimation.action,
    sleep = TorchwoodAnimation.sleep,
) {
    private val fire = root.getChild("body").getChild("trunk").getChild("fire")

    /** Pose 1 (`Torchwood.lookPose`): the fire is out. */
    override fun setupAnim(state: PlantRenderState) {
        super.setupAnim(state)
        fire.visible = state.squadPose == 0 && state.deathTime <= 0
    }

    companion object {
        @JvmField val LAYER_LOCATION = ModelLayerLocation(pazResource("torchwood"), "main")
        private const val QUARTER = 0.7854f

        fun createBodyLayer(): LayerDefinition {
            val mesh = MeshDefinition()
            val body = mesh.root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0f, 24f, 0f))
            body.addOrReplaceChild("roots", CubeListBuilder.create()
                .texOffs(0, 22).addBox(2.5f, -2f, -7f, 3f, 2f, 3f)     // front, by the left eye
                .texOffs(14, 22).addBox(-7f, -3f, -4f, 4f, 3f, 3f)     // right side
                .texOffs(28, 22).addBox(4f, -2f, 1f, 3f, 2f, 3f)       // left side
                .texOffs(0, 28).addBox(-4f, -3f, 4f, 3f, 3f, 3f)       // back
                .texOffs(12, 28).addBox(-5.5f, -1f, -6.5f, 3f, 1f, 2f), // a small one in front
                PartPose.ZERO)
            val trunk = body.addOrReplaceChild("trunk", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-5f, -11f, -5f, 10f, 11f, 10f)
                .texOffs(48, 0).addBox(-5f, -14f, 3f, 3f, 3f, 2f)      // splinters: a tall one at the back,
                .texOffs(48, 5).addBox(3f, -13f, -5f, 2f, 2f, 2f)      // a stub over the left eye,
                .texOffs(48, 9).addBox(-5f, -14f, -5f, 2f, 3f, 2f)     // a sharp one over the right
                .texOffs(52, 15).addBox(5f, -8f, -1f, 2f, 3f, 3f),     // a knot
                PartPose.ZERO)

            val branch = trunk.addOrReplaceChild("branch", CubeListBuilder.create()
                .texOffs(40, 15).addBox(-4f, -1f, -1f, 4f, 2f, 2f),
                PartPose.offsetAndRotation(-4.5f, -8f, 0f, 0f, 0f, 0.5f))
            branch.addOrReplaceChild("leaf", CubeListBuilder.create()
                .texOffs(40, 22).addBox(-5f, 0f, -2f, 5f, 0f, 4f, PlaneSide.TOP),
                PartPose.offsetAndRotation(-3f, -1f, 0f, 0f, 0f, 0.35f))

            val fire = trunk.addOrReplaceChild("fire", CubeListBuilder.create(), PartPose.offset(0f, -10.5f, 0f))
            fire.addOrReplaceChild("flame_a", CubeListBuilder.create()
                .texOffs(0, 34).addBox(-6f, -14f, 0f, 12f, 14f, 0f, PlaneSide.NORTH), PartPose.rotation(0f, QUARTER, 0f))
            fire.addOrReplaceChild("flame_b", CubeListBuilder.create()
                .texOffs(24, 34).addBox(-6f, -14f, 0f, 12f, 14f, 0f, PlaneSide.NORTH), PartPose.rotation(0f, -QUARTER, 0f))
            fire.addOrReplaceChild("core_a", CubeListBuilder.create()
                .texOffs(48, 34).addBox(-3f, -7f, 0f, 6f, 7f, 0f, PlaneSide.NORTH), PartPose.ZERO)
            fire.addOrReplaceChild("core_b", CubeListBuilder.create()
                .texOffs(48, 41).addBox(-3f, -7f, 0f, 6f, 7f, 0f, PlaneSide.NORTH), PartPose.rotation(0f, 2 * QUARTER, 0f))
            return LayerDefinition.create(mesh, 64, 64)
        }
    }
}

/** Keyframes for [TorchwoodModel]: rotations in degrees, scales as multipliers. */
object TorchwoodAnimation {
    private fun rot(t: Float, x: Float, y: Float, z: Float) = Keyframe(t, degreeVec(x, y, z), CATMULLROM)
    private fun scale(t: Float, x: Float, y: Float, z: Float) = Keyframe(t, scaleVec(x.toDouble(), y.toDouble(), z.toDouble()), CATMULLROM)
    private fun scale(t: Float, s: Float) = scale(t, s, s, s)
    private fun none(t: Float) = Keyframe(t, scaleVec(0.0, 0.0, 0.0), LINEAR)

    /** Pushes out of the ground, shakes itself, and the fire catches with a flare. */
    val init: AnimationDefinition = AnimationDefinition.Builder.withLength(1.0f)
        .addAnimation("trunk", AnimationChannel(SCALE,
            scale(0f, 1f, 0.1f, 1f), scale(0.25f, 0.9f, 1.2f, 0.9f), scale(0.4f, 1.08f, 0.92f, 1.08f), scale(0.55f, 1f), scale(1f, 1f)))
        .addAnimation("roots", AnimationChannel(SCALE, scale(0f, 0.4f), scale(0.25f, 1.1f, 1f, 1.1f), scale(0.4f, 1f), scale(1f, 1f)))
        .addAnimation("fire", AnimationChannel(SCALE,
            none(0f), none(0.55f), scale(0.7f, 1.2f, 1.5f, 1.2f), scale(0.85f, 0.9f, 0.85f, 0.9f), scale(1f, 1f)))
        .build()

    /** The fire flickers, the trunk breathes, the leaf nods. */
    val idle: AnimationDefinition = AnimationDefinition.Builder.withLength(2.0f).looping()
        .addAnimation("fire", AnimationChannel(SCALE,
            scale(0f, 1f), scale(0.25f, 0.94f, 1.12f, 0.94f), scale(0.5f, 1.05f, 0.9f, 1.05f), scale(0.8f, 0.96f, 1.08f, 0.96f),
            scale(1.1f, 1.04f, 0.94f, 1.04f), scale(1.4f, 0.95f, 1.15f, 0.95f), scale(1.7f, 1.05f, 0.92f, 1.05f), scale(2f, 1f)))
        .addAnimation("fire", AnimationChannel(ROTATION,
            rot(0f, 0f, 0f, 0f), rot(0.5f, 0f, 8f, 3f), rot(1f, 0f, 0f, -2f), rot(1.5f, 0f, -8f, -3f), rot(2f, 0f, 0f, 0f)))
        .addAnimation("trunk", AnimationChannel(SCALE,
            scale(0f, 1f), scale(1f, 1.02f, 0.98f, 1.02f), scale(2f, 1f)))
        .addAnimation("leaf", AnimationChannel(ROTATION,
            rot(0f, 0f, 0f, 0f), rot(0.5f, 0f, 0f, 8f), rot(1f, 0f, 0f, 0f), rot(1.5f, 0f, 0f, -8f), rot(2f, 0f, 0f, 0f)))
        .build()

    /** A pea goes through: the fire flares up and the trunk swells. */
    val action: AnimationDefinition = AnimationDefinition.Builder.withLength(0.5f)
        .addAnimation("fire", AnimationChannel(SCALE,
            scale(0f, 1f), scale(0.12f, 1.25f, 1.45f, 1.25f), scale(0.3f, 0.95f, 0.9f, 0.95f), scale(0.5f, 1f)))
        .addAnimation("trunk", AnimationChannel(SCALE,
            scale(0f, 1f), scale(0.12f, 1.06f, 0.95f, 1.06f), scale(0.3f, 0.98f, 1.03f, 0.98f), scale(0.5f, 1f)))
        .build()

    /** Asleep the fire burns low; it does not sleep by itself, but the style guide asks for the pose. */
    val sleep: AnimationDefinition = AnimationDefinition.Builder.withLength(4.0f).looping()
        .addAnimation("fire", AnimationChannel(SCALE, scale(0f, 0.6f, 0.4f, 0.6f), scale(2f, 0.65f, 0.5f, 0.65f), scale(4f, 0.6f, 0.4f, 0.6f)))
        .addAnimation("trunk", AnimationChannel(SCALE, scale(0f, 1f), scale(2f, 1.03f, 0.97f, 1.03f), scale(4f, 1f)))
        .build()
}
