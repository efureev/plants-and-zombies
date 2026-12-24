package dev.efureev.sproutsquad.client.model

import joshxviii.plantz.pazResource
import joshxviii.plantz.renderer.entity.plant.PlantRenderState
import net.minecraft.client.animation.AnimationChannel
import net.minecraft.client.animation.AnimationChannel.Interpolations.CATMULLROM
import net.minecraft.client.animation.AnimationChannel.Interpolations.LINEAR
import net.minecraft.client.animation.AnimationChannel.Targets.POSITION
import net.minecraft.client.animation.AnimationChannel.Targets.ROTATION
import net.minecraft.client.animation.AnimationChannel.Targets.SCALE
import net.minecraft.client.animation.AnimationDefinition
import net.minecraft.client.animation.Keyframe
import net.minecraft.client.animation.KeyframeAnimations.degreeVec
import net.minecraft.client.animation.KeyframeAnimations.posVec
import net.minecraft.client.animation.KeyframeAnimations.scaleVec
import net.minecraft.client.model.geom.ModelLayerLocation
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeListBuilder
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.geom.builders.MeshDefinition

/**
 * Firefly Buddy: a round bush with a face, twigs on its head, fireflies circling around it and one that is too lazy to fly
 * and sits on top.
 *
 * Parts: body → foot, bush (tufts) → twigs, lazy → lamp; body → swarm → fly_1..4. Texture 64×64, drawn by
 * `art/firefly_buddy/draw_firefly_buddy.py`.
 */
class FireflyBuddyModel(root: ModelPart) : SquadPlantModel(
    root,
    init = FireflyBuddyAnimation.init,
    idle = FireflyBuddyAnimation.idle,
    sleep = FireflyBuddyAnimation.sleep,
) {
    private val swarm = root.getChild("body").getChild("swarm")

    /** The swarm hides in the bush while it sleeps and is gone when it dies. */
    override fun setupAnim(state: PlantRenderState) {
        super.setupAnim(state)
        swarm.visible = !state.isAsleep && state.deathTime <= 0
    }

    companion object {
        @JvmField val LAYER_LOCATION = ModelLayerLocation(pazResource("firefly_buddy"), "main")

        fun createBodyLayer(): LayerDefinition {
            val mesh = MeshDefinition()
            val body = mesh.root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0f, 24f, 0f))
            body.addOrReplaceChild("foot", CubeListBuilder.create()
                .texOffs(0, 26).addBox(-2f, -1f, -2f, 4f, 1f, 4f), PartPose.ZERO)
            val bush = body.addOrReplaceChild("bush", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-5f, -8f, -4.5f, 10f, 8f, 9f)
                .texOffs(40, 0).addBox(-6.5f, -5f, -2f, 3f, 4f, 5f)     // tufts at the sides, one higher than the other
                .texOffs(40, 0).addBox(3.5f, -6.5f, -2.5f, 3f, 4f, 5f),
                PartPose.offset(0f, -0.8f, 0f))
            val twigs = bush.addOrReplaceChild("twigs", CubeListBuilder.create(), PartPose.offset(0f, -7.8f, 0.5f))
            twigs.addOrReplaceChild("twigs_a", CubeListBuilder.create()
                .texOffs(0, 18).addBox(-7f, -7f, 0f, 14f, 7f, 0f, PlaneSide.NORTH), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, 0.7854f, 0f))
            twigs.addOrReplaceChild("twigs_b", CubeListBuilder.create()
                .texOffs(28, 18).addBox(-7f, -7f, 0f, 14f, 7f, 0f, PlaneSide.NORTH), PartPose.offsetAndRotation(0f, 0f, 0f, 0f, -0.7854f, 0f))

            val lazy = bush.addOrReplaceChild("lazy", CubeListBuilder.create()
                .texOffs(40, 10).addBox(-1.5f, -2f, -1f, 3f, 2f, 2f), PartPose.offsetAndRotation(1.5f, -8f, -2.5f, 0f, -0.35f, 0f))
            lazy.addOrReplaceChild("lamp", CubeListBuilder.create()
                .texOffs(50, 10).addBox(-1f, -1f, -1f, 2f, 2f, 2f), PartPose.offset(0f, -1f, 2f))

            val swarm = body.addOrReplaceChild("swarm", CubeListBuilder.create(), PartPose.offset(0f, -8f, 0f))
            swarm.addOrReplaceChild("fly_1", CubeListBuilder.create()
                .texOffs(40, 16).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f)
                .texOffs(46, 16).addBox(-1.5f, -0.5f, -0.5f, 3f, 0f, 1f, PlaneSide.TOP), PartPose.offset(-7.5f, -2f, -3f))
            swarm.addOrReplaceChild("fly_2", CubeListBuilder.create()
                .texOffs(40, 16).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f)
                .texOffs(46, 16).addBox(-1.5f, -0.5f, -0.5f, 3f, 0f, 1f, PlaneSide.TOP), PartPose.offset(7f, -5f, -1f))
            swarm.addOrReplaceChild("fly_3", CubeListBuilder.create()
                .texOffs(40, 16).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f)
                .texOffs(46, 16).addBox(-1.5f, -0.5f, -0.5f, 3f, 0f, 1f, PlaneSide.TOP), PartPose.offset(3f, 1f, 7f))
            swarm.addOrReplaceChild("fly_4", CubeListBuilder.create()
                .texOffs(40, 16).addBox(-0.5f, -0.5f, -0.5f, 1f, 1f, 1f)
                .texOffs(46, 16).addBox(-1.5f, -0.5f, -0.5f, 3f, 0f, 1f, PlaneSide.TOP), PartPose.offset(-3f, -7f, 5f))
            return LayerDefinition.create(mesh, 64, 64)
        }
    }
}

/** Keyframes for [FireflyBuddyModel]: positions in pixels, rotations in degrees, scales as multipliers. */
object FireflyBuddyAnimation {
    private const val FLIES = 4

    private fun pos(t: Float, x: Float, y: Float, z: Float) = Keyframe(t, posVec(x, y, z), CATMULLROM)
    private fun rot(t: Float, x: Float, y: Float, z: Float) = Keyframe(t, degreeVec(x, y, z), CATMULLROM)
    private fun scale(t: Float, x: Float, y: Float, z: Float) = Keyframe(t, scaleVec(x.toDouble(), y.toDouble(), z.toDouble()), CATMULLROM)
    private fun scale(t: Float, s: Float) = scale(t, s, s, s)

    /** The bush puffs up out of the ground and the fireflies burst out of it. */
    val init: AnimationDefinition = AnimationDefinition.Builder.withLength(1.0f)
        .addAnimation("bush", AnimationChannel(SCALE, scale(0f, 0.3f, 0.1f, 0.3f), scale(0.25f, 0.9f, 1.25f, 0.9f), scale(0.4f, 1.12f, 0.88f, 1.12f), scale(0.6f, 1f), scale(1f, 1f)))
        .addAnimation("swarm", AnimationChannel(SCALE, scale(0f, 0f), scale(0.4f, 0f), scale(0.75f, 1.3f), scale(1f, 1f)))
        .addAnimation("swarm", AnimationChannel(ROTATION, rot(0f, 0f, -180f, 0f), rot(1f, 0f, 0f, 0f)))
        .build()

    /** The fireflies circle the bush, each up and down at its own pace; the bush breathes, the lazy one nods off and starts. */
    val idle: AnimationDefinition = AnimationDefinition.Builder.withLength(8.0f).looping()
        .addAnimation("swarm", AnimationChannel(ROTATION,
            Keyframe(0f, degreeVec(0f, 0f, 0f), LINEAR), Keyframe(4f, degreeVec(0f, 180f, 0f), LINEAR), Keyframe(8f, degreeVec(0f, 360f, 0f), LINEAR)))
        .apply {
            for (i in 1..FLIES) {
                val up = if (i % 2 == 0) 2f else -2f
                addAnimation("fly_$i", AnimationChannel(POSITION, pos(0f, 0f, 0f, 0f), pos(i * 0.7f, 0f, up, 1f), pos(4f, 0f, 0f, 0f),
                    pos(4f + i * 0.7f, 0f, -up, -1f), pos(8f, 0f, 0f, 0f)))
            }
        }
        .addAnimation("bush", AnimationChannel(SCALE, scale(0f, 1f), scale(1f, 1.03f, 0.97f, 1.03f), scale(2f, 1f), scale(3f, 1.03f, 0.97f, 1.03f), scale(4f, 1f),
            scale(5f, 1.03f, 0.97f, 1.03f), scale(6f, 1f), scale(7f, 1.03f, 0.97f, 1.03f), scale(8f, 1f)))
        .addAnimation("twigs", AnimationChannel(ROTATION, rot(0f, 0f, 0f, 0f), rot(2f, 0f, 0f, 4f), rot(4f, 0f, 0f, 0f), rot(6f, 0f, 0f, -4f), rot(8f, 0f, 0f, 0f)))
        .addAnimation("lazy", AnimationChannel(ROTATION, rot(0f, 0f, 0f, 0f), rot(4f, 14f, 0f, 0f), rot(5.5f, 24f, 0f, 0f), rot(5.7f, -10f, 0f, 0f), rot(6f, 0f, 0f, 0f), rot(8f, 0f, 0f, 0f)))
        .addAnimation("lamp", AnimationChannel(SCALE, scale(0f, 1f), scale(1f, 1.2f), scale(2f, 0.95f), scale(3f, 1.2f), scale(4f, 0.95f), scale(5f, 1.2f), scale(6f, 1f), scale(8f, 1f)))
        .build()

    /** It sleeps only while it grows seeds: the bush sinks and rises slowly, the lazy one lies on its side. */
    val sleep: AnimationDefinition = AnimationDefinition.Builder.withLength(4.0f).looping()
        .addAnimation("bush", AnimationChannel(SCALE, scale(0f, 1.04f, 0.92f, 1.04f), scale(2f, 1.06f, 0.88f, 1.06f), scale(4f, 1.04f, 0.92f, 1.04f)))
        .addAnimation("lazy", AnimationChannel(ROTATION, rot(0f, 0f, 0f, 30f), rot(2f, 0f, 0f, 34f), rot(4f, 0f, 0f, 30f)))
        .build()
}
