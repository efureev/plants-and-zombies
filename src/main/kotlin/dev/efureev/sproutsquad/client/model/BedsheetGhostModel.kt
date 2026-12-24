package dev.efureev.sproutsquad.client.model

import joshxviii.plantz.model.zombies.PazZombieModel
import joshxviii.plantz.pazResource
import joshxviii.plantz.renderer.entity.zombie.PazZombieRenderState
import net.minecraft.client.model.geom.ModelLayerLocation
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.model.geom.PartPose
import net.minecraft.client.model.geom.builders.CubeDeformation
import net.minecraft.client.model.geom.builders.CubeListBuilder
import net.minecraft.client.model.geom.builders.LayerDefinition
import net.minecraft.client.model.geom.builders.MeshDefinition
import kotlin.math.cos
import kotlin.math.sin

/**
 * Bedsheet Ghost: the zombie's own legs in shoes under a sheet that hides the rest, with a clothes peg still on it.
 *
 * Parts: root → head (peg), body → skirt, right_arm, left_arm (with the cloth hanging from them), right_leg, left_leg: the
 * names of a zombie, so that it climbs out of the ground like the others. Texture 128×128, drawn by
 * `art/bedsheet_ghost/draw_bedsheet_ghost.py`.
 */
class BedsheetGhostModel<S : PazZombieRenderState>(root: ModelPart) : PazZombieModel<S>(null, root) {
    private val skirt = body.getChild("skirt")

    override fun setupAnim(state: S) {
        super.setupAnim(state)
        // small steps: the feet stay under the sheet, and the sheet sways with them
        leftLeg.xRot *= 0.45f
        rightLeg.xRot *= 0.45f
        val sway = state.walkAnimationSpeed.coerceAtMost(1f)
        skirt.zRot = cos(state.walkAnimationPos * 0.6662f) * 0.07f * sway + sin(state.ageInTicks * 0.07f) * 0.02f
        skirt.xRot = 0.1f * sway
    }

    companion object {
        @JvmField val LAYER_LOCATION = ModelLayerLocation(pazResource("bedsheet_ghost"), "main")

        fun createBodyLayer(): LayerDefinition {
            val mesh = MeshDefinition()
            val root = mesh.root.addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0f, 0f, 0f))
            val head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.5f, -8.5f, -4.5f, 9f, 9f, 9f)
                .texOffs(36, 0).addBox(-3.5f, -9.5f, -3.5f, 7f, 1f, 7f), PartPose.offset(0f, 0f, 0f))
            head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0f, -8f, 0f))
            head.addOrReplaceChild("peg", CubeListBuilder.create()
                .texOffs(36, 8).addBox(-0.5f, -4f, -1f, 1f, 5f, 2f), PartPose.offsetAndRotation(2.5f, -9.2f, -0.5f, 0f, 0.35f, 0.3f))
            val body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 18).addBox(-5.5f, 0f, -3.5f, 11f, 9f, 7f), PartPose.offset(0f, 0f, 0f))
            body.addOrReplaceChild("skirt", CubeListBuilder.create()
                .texOffs(0, 34).addBox(-6.5f, 0f, -4.5f, 13f, 14f, 9f), PartPose.offset(0f, 7.5f, 0f))
            root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(64, 0).addBox(-3.5f, -2.5f, -2.5f, 5f, 13f, 5f)
                .texOffs(84, 0).addBox(-1f, 0f, 2.5f, 0f, 10f, 6f, PlaneSide.WEST), PartPose.offset(-5f, 2f, 0f))
            root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(64, 18).addBox(-1.5f, -2.5f, -2.5f, 5f, 13f, 5f)
                .texOffs(84, 18).addBox(1f, 0f, 2.5f, 0f, 10f, 6f, PlaneSide.EAST), PartPose.offset(5f, 2f, 0f))
            root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(0, 58).addBox(-2f, 0f, -2f, 4f, 12f, 4f, CubeDeformation(-0.05f)), PartPose.offset(-2.4f, 12f, 0f))
            root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(16, 58).addBox(-2f, 0f, -2f, 4f, 12f, 4f, CubeDeformation(-0.05f)), PartPose.offset(2.4f, 12f, 0f))
            return LayerDefinition.create(mesh, 128, 128)
        }
    }
}
