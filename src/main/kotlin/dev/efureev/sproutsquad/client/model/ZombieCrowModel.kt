package dev.efureev.sproutsquad.client.model

import joshxviii.plantz.pazResource
import joshxviii.plantz.renderer.entity.zombie.PazZombieRenderState
import net.minecraft.client.model.EntityModel
import net.minecraft.client.model.geom.ModelLayerLocation
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeListBuilder
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.geom.builders.MeshDefinition
import net.minecraft.util.Mth
import kotlin.math.cos
import kotlin.math.sin

/**
 * Zombie Crow, always on the wing. Parts: body → head, tail, right_wing → right_tip, left_wing → left_tip.
 * Texture 64×64, drawn by `art/scarecrow_lord/draw_scarecrow_lord.py`.
 */
class ZombieCrowModel(root: ModelPart) : EntityModel<PazZombieRenderState>(root) {
    private val body = root.getChild("body")
    private val head = body.getChild("head")
    private val tail = body.getChild("tail")
    private val rightWing = body.getChild("right_wing")
    private val rightTip = rightWing.getChild("right_tip")
    private val leftWing = body.getChild("left_wing")
    private val leftTip = leftWing.getChild("left_tip")

    override fun setupAnim(state: PazZombieRenderState) {
        super.setupAnim(state)
        val flap = state.ageInTicks * FLAP_SPEED
        head.yRot = state.yRot * Mth.DEG_TO_RAD * 0.6f
        head.xRot += state.xRot * Mth.DEG_TO_RAD * 0.6f
        body.y += sin(flap) * 0.8f
        tail.xRot += cos(flap) * 0.12f
        rightWing.zRot = sin(flap) * 0.8f
        rightTip.zRot = sin(flap - 0.9f) * 0.6f
        leftWing.zRot = -rightWing.zRot
        leftTip.zRot = -rightTip.zRot
    }

    companion object {
        @JvmField val LAYER_LOCATION = ModelLayerLocation(pazResource("zombie_crow"), "main")
        private const val FLAP_SPEED = 0.75f

        fun createBodyLayer(): LayerDefinition {
            val mesh = MeshDefinition()
            val root = mesh.root
            val body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-2f, -2f, -3.5f, 4f, 4f, 7f)
                .texOffs(38, 0).addBox(-1.5f, 1.8f, 0.5f, 3f, 3f, 0f, PlaneSide.NORTH), PartPose.offsetAndRotation(0f, 19.5f, 0f, -0.15f, 0f, 0f))
            body.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 11).addBox(-2f, -3f, -3f, 4f, 4f, 4f)
                .texOffs(16, 11).addBox(-0.5f, -1.2f, -6f, 1f, 1f, 3f)
                .texOffs(24, 11).addBox(-0.5f, -0.2f, -5f, 1f, 1f, 2f), PartPose.offsetAndRotation(0f, -1f, -3.5f, 0.15f, 0f, 0f))
            body.addOrReplaceChild("tail", CubeListBuilder.create()
                .texOffs(22, 0).addBox(-1.5f, 0f, 0f, 3f, 1f, 5f), PartPose.offsetAndRotation(0f, -1.5f, 3f, -0.1f, 0f, 0f))
            val rightWing = body.addOrReplaceChild("right_wing", CubeListBuilder.create()
                .texOffs(0, 20).addBox(-5f, 0f, -2.5f, 5f, 0f, 6f, PlaneSide.TOP), PartPose.offset(-1.8f, -1.5f, 0f))
            rightWing.addOrReplaceChild("right_tip", CubeListBuilder.create()
                .texOffs(0, 26).addBox(-6f, 0f, -2.5f, 6f, 0f, 6f, PlaneSide.TOP), PartPose.offset(-5f, 0f, 0f))
            val leftWing = body.addOrReplaceChild("left_wing", CubeListBuilder.create()
                .texOffs(24, 20).addBox(0f, 0f, -2.5f, 5f, 0f, 6f, PlaneSide.TOP), PartPose.offset(1.8f, -1.5f, 0f))
            leftWing.addOrReplaceChild("left_tip", CubeListBuilder.create()
                .texOffs(24, 26).addBox(0f, 0f, -2.5f, 6f, 0f, 6f, PlaneSide.TOP), PartPose.offset(5f, 0f, 0f))
            return LayerDefinition.create(mesh, 64, 64)
        }
    }
}
