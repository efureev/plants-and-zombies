package dev.efureev.sproutsquad.client.model

import joshxviii.plantz.pazResource
import joshxviii.plantz.renderer.entity.plant.PlantRenderState
import net.minecraft.client.animation.AnimationChannel
import net.minecraft.client.animation.AnimationChannel.Interpolations.CATMULLROM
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
import net.minecraft.util.Mth

/**
 * Eyeblossom Watcher: a grey stem with an eye in the middle of five pale petals, and a bud on a stalk of its own with a
 * second, small eye that looks where it likes. By day the petals close over the eye.
 *
 * Parts: body → stem, leaf_left, leaf_right, stalk → bud; body → head → petal_1..5. Texture 64×64, drawn by
 * `art/eyeblossom_watcher/draw_eyeblossom_watcher.py`.
 */
class EyeblossomWatcherModel(root: ModelPart) : SquadPlantModel(
    root,
    init = EyeblossomWatcherAnimation.init,
    idle = EyeblossomWatcherAnimation.idle,
    action = EyeblossomWatcherAnimation.action,
    sleep = EyeblossomWatcherAnimation.sleep,
) {
    private val head = root.getChild("body").getChild("head")

    /** The big eye follows whom the plant looks at; the small one does not care. */
    override fun setupAnim(state: PlantRenderState) {
        super.setupAnim(state)
        if (state.isAsleep || state.deathTime > 0) return
        head.xRot += state.xRot * Mth.DEG_TO_RAD
        head.yRot += state.yRot * Mth.DEG_TO_RAD
    }

    companion object {
        @JvmField val LAYER_LOCATION = ModelLayerLocation(pazResource("eyeblossom_watcher"), "main")

        fun createBodyLayer(): LayerDefinition {
            val mesh = MeshDefinition()
            val body = mesh.root.addOrReplaceChild("body", CubeListBuilder.create(), PartPose.offset(0f, 24f, 0f))
            body.addOrReplaceChild("stem", CubeListBuilder.create()
                .texOffs(36, 0).addBox(-1f, -7f, -1f, 2f, 7f, 2f), PartPose.ZERO)
            body.addOrReplaceChild("leaf_right", CubeListBuilder.create()
                .texOffs(0, 14).addBox(0f, 0f, -2f, 6f, 0f, 4f, PlaneSide.TOP), PartPose.offsetAndRotation(0.5f, -0.5f, 0f, 0f, 0.6f, -0.5f))
            body.addOrReplaceChild("leaf_left", CubeListBuilder.create()
                .texOffs(0, 14).addBox(0f, 0f, -2f, 6f, 0f, 4f, PlaneSide.TOP), PartPose.offsetAndRotation(-0.5f, -0.5f, 0f, 0f, 2.6f, -0.4f))

            val stalk = body.addOrReplaceChild("stalk", CubeListBuilder.create()
                .texOffs(46, 0).addBox(-0.5f, -4f, -0.5f, 1f, 4f, 1f), PartPose.offsetAndRotation(0.8f, -2f, -0.3f, 0.25f, 0f, 0.95f))
            stalk.addOrReplaceChild("bud", CubeListBuilder.create()
                .texOffs(24, 8).addBox(-1.5f, -3f, -1.5f, 3f, 3f, 3f), PartPose.offsetAndRotation(0f, -3.5f, 0f, -0.25f, 0f, -0.75f))

            // the stem ends in the middle of the head's back, so the head can turn around it
            val head = body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-3.5f, -7f, -3f, 7f, 7f, 4f), PartPose.offset(0f, -6.5f, 0f))
            // Five petals around the eye, each hinged at its foot behind the bloom: a turn on X closes it over the eye.
            // Spelled out one by one: tools/docs/render_character.py reads the literal numbers.
            head.addOrReplaceChild("petal_1", CubeListBuilder.create()
                .texOffs(24, 0).addBox(-2.5f, -5f, -0.5f, 5f, 5f, 1f), PartPose.offsetAndRotation(0f, -6.8f, -0.6f, 0.1f, 0f, 0f))
            head.addOrReplaceChild("petal_2", CubeListBuilder.create()
                .texOffs(24, 0).addBox(-2.5f, -5f, -0.5f, 5f, 5f, 1f), PartPose.offsetAndRotation(3.2f, -4.5f, -0.6f, 0.1f, 0f, 1.2566f))
            head.addOrReplaceChild("petal_3", CubeListBuilder.create()
                .texOffs(24, 0).addBox(-2.5f, -5f, -0.5f, 5f, 5f, 1f), PartPose.offsetAndRotation(2.1f, -0.7f, -0.6f, 0.1f, 0f, 2.5133f))
            head.addOrReplaceChild("petal_4", CubeListBuilder.create()
                .texOffs(24, 0).addBox(-2.5f, -5f, -0.5f, 5f, 5f, 1f), PartPose.offsetAndRotation(-2.1f, -0.7f, -0.6f, 0.1f, 0f, -2.5133f))
            head.addOrReplaceChild("petal_5", CubeListBuilder.create()
                .texOffs(24, 0).addBox(-2.5f, -5f, -0.5f, 5f, 5f, 1f), PartPose.offsetAndRotation(-3.2f, -4.5f, -0.6f, 0.1f, 0f, -1.2566f))
            return LayerDefinition.create(mesh, 64, 64)
        }
    }
}

/** Keyframes for [EyeblossomWatcherModel]: rotations in degrees, scales as multipliers. */
object EyeblossomWatcherAnimation {
    private const val PETALS = 5
    /** How far the petals fold: over the eye, their tips together. */
    private const val CLOSED = 118f

    private fun rot(t: Float, x: Float, y: Float, z: Float) = Keyframe(t, degreeVec(x, y, z), CATMULLROM)
    private fun scale(t: Float, x: Float, y: Float, z: Float) = Keyframe(t, scaleVec(x.toDouble(), y.toDouble(), z.toDouble()), CATMULLROM)
    private fun scale(t: Float, s: Float) = scale(t, s, s, s)
    /** The same movement for each petal: pairs of a time and a turn on X. */
    private fun AnimationDefinition.Builder.petals(vararg turns: Pair<Float, Float>) = apply {
        for (i in 1..PETALS) addAnimation("petal_$i", AnimationChannel(ROTATION, *turns.map { (t, x) -> rot(t, x, 0f, 0f) }.toTypedArray()))
    }

    /** Comes up as a closed bud, then the petals spring open. */
    val init: AnimationDefinition = AnimationDefinition.Builder.withLength(1.0f)
        .addAnimation("body", AnimationChannel(SCALE, scale(0f, 1f, 0.1f, 1f), scale(0.25f, 0.9f, 1.2f, 0.9f), scale(0.4f, 1.05f, 0.94f, 1.05f), scale(0.55f, 1f), scale(1f, 1f)))
        .petals(0f to CLOSED, 0.5f to CLOSED, 0.7f to -18f, 0.85f to 6f, 1f to 0f)
        .build()

    /** The head sways, the petals breathe; the little eye looks around on its own. */
    val idle: AnimationDefinition = AnimationDefinition.Builder.withLength(4.0f).looping()
        .addAnimation("head", AnimationChannel(ROTATION, rot(0f, 0f, 0f, 0f), rot(1f, 0f, 0f, 3f), rot(2f, 0f, 0f, 0f), rot(3f, 0f, 0f, -3f), rot(4f, 0f, 0f, 0f)))
        .petals(0f to 0f, 1f to 8f, 2f to 0f, 3f to 8f, 4f to 0f)
        .addAnimation("stalk", AnimationChannel(ROTATION, rot(0f, 0f, 0f, 0f), rot(1.5f, 0f, 0f, 6f), rot(3f, 0f, 0f, -4f), rot(4f, 0f, 0f, 0f)))
        .addAnimation("bud", AnimationChannel(ROTATION, rot(0f, 0f, 0f, 0f), rot(0.5f, 0f, 45f, 0f), rot(1.4f, -8f, 45f, 0f), rot(1.8f, 0f, -50f, 0f),
            rot(2.9f, 6f, -50f, 0f), rot(3.3f, -20f, 0f, 0f), rot(4f, 0f, 0f, 0f)))
        .build()

    /** It has seen somebody: the petals flare back and the eye opens wide. */
    val action: AnimationDefinition = AnimationDefinition.Builder.withLength(0.6f)
        .addAnimation("head", AnimationChannel(SCALE, scale(0f, 1f), scale(0.15f, 0.94f), scale(0.3f, 1.16f), scale(0.45f, 0.98f), scale(0.6f, 1f)))
        .petals(0f to 0f, 0.15f to 25f, 0.3f to -22f, 0.45f to 4f, 0.6f to 0f)
        .addAnimation("stalk", AnimationChannel(SCALE, scale(0f, 1f), scale(0.3f, 1f, 1.2f, 1f), scale(0.6f, 1f)))
        .build()

    /** By day: a closed bud hanging its head, breathing slowly; the little one leans on the stem. */
    val sleep: AnimationDefinition = AnimationDefinition.Builder.withLength(4.0f).looping()
        .addAnimation("head", AnimationChannel(ROTATION, rot(0f, 22f, 0f, 0f), rot(2f, 26f, 0f, 2f), rot(4f, 22f, 0f, 0f)))
        .addAnimation("head", AnimationChannel(SCALE, scale(0f, 1f), scale(2f, 1.03f), scale(4f, 1f)))
        .petals(0f to CLOSED, 2f to CLOSED - 5f, 4f to CLOSED)
        .addAnimation("bud", AnimationChannel(ROTATION, rot(0f, 35f, 0f, 20f), rot(2f, 40f, 0f, 20f), rot(4f, 35f, 0f, 20f)))
        .build()
}
