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
 * Lantern Keeper: a watchman called out of bed: a nightcap, a long coat over pyjamas, a ring of keys at the belt and the
 * lantern in the left hand.
 *
 * Parts: root → head → cap → cap_mid → cap_tip; body → tails, keys; right_arm; left_arm → lantern; right_leg; left_leg.
 * Texture 128×128, drawn by `art/lantern_keeper/draw_lantern_keeper.py`.
 */
class LanternKeeperModel<S : PazZombieRenderState>(root: ModelPart) : PazZombieModel<S>(null, root) {
    private val lantern = leftArm.getChild("lantern")
    private val cap = head.getChild("cap")
    private val capMid = cap.getChild("cap_mid")
    private val keys = body.getChild("keys")

    override fun setupAnim(state: S) {
        super.setupAnim(state)
        val walk = cos(state.walkAnimationPos * 0.6662f) * state.walkAnimationSpeed.coerceAtMost(1f)
        // it hangs straight down from the hand, whatever the arm does, and swings
        lantern.xRot = -leftArm.xRot + sin(state.ageInTicks * 0.09f) * 0.07f + walk * 0.3f
        lantern.zRot = cos(state.ageInTicks * 0.07f) * 0.05f
        lantern.visible = LOST !in state.textureExtra
        capMid.zRot = CAP_FLOP + sin(state.ageInTicks * 0.08f) * 0.04f + walk * 0.12f
        keys.zRot = walk * 0.35f
        cap.visible = state.headItem.isEmpty && state.headEquipment.isEmpty
    }

    companion object {
        @JvmField val LAYER_LOCATION = ModelLayerLocation(pazResource("lantern_keeper"), "main")

        /** The look without the lantern, `lantern_keeper_lost.png`. */
        const val LOST = "lost"
        private const val CAP_FLOP = 0.75f

        fun createBodyLayer(): LayerDefinition {
            val mesh = MeshDefinition()
            val root = mesh.root.addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0f, 0f, 0f))
            val head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4f, -8f, -4f, 8f, 8f, 8f)
                .texOffs(32, 0).addBox(-4f, -8f, -4f, 8f, 8f, 8f, CubeDeformation(0.4f)), PartPose.offset(0f, 0f, 0f))
            head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0f, -8f, 0f))
            val cap = head.addOrReplaceChild("cap", CubeListBuilder.create()
                .texOffs(64, 0).addBox(-4.5f, -2f, -4.5f, 9f, 3f, 9f)
                .texOffs(64, 12).addBox(-4f, -5f, -4f, 8f, 3f, 8f), PartPose.offsetAndRotation(0f, -7f, 0f, -0.08f, 0f, 0.06f))
            val mid = cap.addOrReplaceChild("cap_mid", CubeListBuilder.create()
                .texOffs(64, 23).addBox(-3f, -4f, -2.5f, 5f, 5f, 5f), PartPose.offsetAndRotation(1f, -5f, 0f, 0f, 0f, 0.75f))
            val tip = mid.addOrReplaceChild("cap_tip", CubeListBuilder.create()
                .texOffs(84, 23).addBox(-1.5f, -4f, -1.5f, 3f, 5f, 3f), PartPose.offsetAndRotation(-0.3f, -4f, 0f, 0f, 0f, 1.05f))
            tip.addOrReplaceChild("pompom", CubeListBuilder.create()
                .texOffs(96, 23).addBox(-1.5f, -3f, -1.5f, 3f, 3f, 3f), PartPose.offset(0f, -3.6f, 0f))
            val body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(16, 16).addBox(-4f, 0f, -2f, 8f, 12f, 4f)
                .texOffs(16, 32).addBox(-4f, 0f, -2f, 8f, 12f, 4f, CubeDeformation(0.3f)), PartPose.offset(0f, 0f, 0f))
            body.addOrReplaceChild("tails", CubeListBuilder.create()
                .texOffs(0, 64).addBox(-4.5f, 0f, -2.5f, 9f, 9f, 5f), PartPose.offset(0f, 11f, 0f))
            body.addOrReplaceChild("keys", CubeListBuilder.create()
                .texOffs(28, 64).addBox(-2.5f, 0f, 0f, 5f, 7f, 0f, PlaneSide.NORTH), PartPose.offset(-2.5f, 10.5f, -2.9f))
            root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(40, 16).addBox(-3f, -2f, -2f, 4f, 12f, 4f)
                .texOffs(40, 32).addBox(-3f, -2f, -2f, 4f, 12f, 4f, CubeDeformation(0.25f)), PartPose.offset(-5f, 2f, 0f))
            val leftArm = root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(32, 48).addBox(-1f, -2f, -2f, 4f, 12f, 4f)
                .texOffs(48, 48).addBox(-1f, -2f, -2f, 4f, 12f, 4f, CubeDeformation(0.25f)), PartPose.offset(5f, 2f, 0f))
            leftArm.addOrReplaceChild("lantern", CubeListBuilder.create()
                .texOffs(40, 64).addBox(-2f, 0f, 0f, 4f, 3f, 0f, PlaneSide.NORTH)     // the handle, in the hand
                .texOffs(48, 64).addBox(-1.5f, 2.5f, -1.5f, 3f, 1f, 3f)
                .texOffs(60, 64).addBox(-3f, 3.5f, -3f, 6f, 1f, 6f)
                .texOffs(84, 64).addBox(-2.5f, 4.5f, -2.5f, 5f, 6f, 5f)
                .texOffs(60, 71).addBox(-3f, 10.5f, -3f, 6f, 1f, 6f), PartPose.offsetAndRotation(1f, 9f, 0f, 1.3963f, 0f, 0f))
            root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(0, 16).addBox(-2f, 0f, -2f, 4f, 12f, 4f)
                .texOffs(0, 32).addBox(-2f, 0f, -2f, 4f, 12f, 4f, CubeDeformation(0.25f)), PartPose.offset(-1.9f, 12f, 0f))
            root.addOrReplaceChild("left_leg", CubeListBuilder.create()
                .texOffs(16, 48).addBox(-2f, 0f, -2f, 4f, 12f, 4f)
                .texOffs(0, 48).addBox(-2f, 0f, -2f, 4f, 12f, 4f, CubeDeformation(0.25f)), PartPose.offset(1.9f, 12f, 0f))
            return LayerDefinition.create(mesh, 128, 128)
        }
    }
}
