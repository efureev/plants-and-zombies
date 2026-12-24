package dev.efureev.sproutsquad.client.model

import joshxviii.plantz.ai.ZombieState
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
import net.minecraft.util.Mth
import kotlin.math.abs
import kotlin.math.sin

/** What the model needs to know of a Scarecrow Lord or a double of his. */
class ScarecrowLordRenderState : PazZombieRenderState() {
    var still = false
    var dazed = false
    var calling = false
    var hasCrow = true
    /** How far the crow is out of the hat, 0 to 1: while its lord hides it hides too, and cannot help looking out to caw. */
    var crowOut = 1f
}

/**
 * Scarecrow Lord: a burlap head under a straw hat, a patched coat on two crossed sticks, one pole to hop on, and a crow.
 *
 * Parts: root → head → straw_hat → crow → crow_head; body → tails, neck; right_arm; left_arm; right_leg is the pole,
 * left_leg is empty (a humanoid model must have it). Texture 128×128, drawn by `art/scarecrow_lord/draw_scarecrow_lord.py`.
 */
class ScarecrowLordModel(root: ModelPart) : PazZombieModel<PazZombieRenderState>(null, root) {
    private val hatOfStraw = head.getChild("straw_hat")
    private val crow = hatOfStraw.getChild("crow")
    private val crowHead = crow.getChild("crow_head")

    override fun setupAnim(state: PazZombieRenderState) {
        super.setupAnim(state)
        if (state !is ScarecrowLordRenderState) return
        val age = state.ageInTicks
        val pace = if (state.still) 0f else state.walkAnimationSpeed.coerceAtMost(1f)
        val step = sin(state.walkAnimationPos * HOP_SPEED)

        // the pole does not walk, it hops, and he sways on it like a seesaw
        rightLeg.setRotation(0f, 0f, 0f)
        val emerging = state.zombieState == ZombieState.EMERGING || state.zombieState == ZombieState.RETREATING
        if (!emerging) root().y -= abs(step) * pace * HOP
        body.setRotation(0f, 0f, step * pace * 0.08f)

        val idle = if (state.still) 0f else sin(age * 0.06f) * 0.05f
        var spread = ARMS_OUT
        if (state.calling) spread += 0.75f + sin(age * 1.1f) * 0.12f
        if (state.dazed) spread -= 0.55f
        val reach = -sin(state.swingAnimation * Mth.PI) * 1.25f // both arms swing round, as in a hug
        val tilt = step * pace * 0.2f + idle
        rightArm.setPos(-SHOULDER, SHOULDER_Y, 0f)
        leftArm.setPos(SHOULDER, SHOULDER_Y, 0f)
        rightArm.setRotation(reach, 0f, spread + tilt)
        leftArm.setRotation(reach, 0f, -spread + tilt)

        if (state.still) head.setRotation(0.1f, 0f, 0.06f)
        if (state.dazed) {
            head.setRotation(0.15f, 0f, sin(age * 0.35f) * 0.3f)
            root().zRot += sin(age * 0.35f) * 0.05f
        }

        crow.visible = state.hasCrow
        val ducked = 1f - state.crowOut // down in the hat, beak up: only the top of its head shows
        crow.y += ducked * 3.5f
        crow.z -= ducked * 2f
        crow.xRot -= ducked * DUCK
        crowHead.yRot = if (state.still) 0f else sin(age * 0.07f) * 0.7f
        crowHead.xRot = if (state.calling || state.still && state.crowOut > 0.5f) -0.35f else sin(age * 0.11f) * 0.12f + ducked * DUCK
    }

    companion object {
        @JvmField val LAYER_LOCATION = ModelLayerLocation(pazResource("scarecrow_lord"), "main")

        /** The look of one who stands still: `scarecrow_lord_still.png`, without the glow in the eyes. */
        const val STILL = "still"
        private const val ARMS_OUT = 1.5f
        private const val SHOULDER = 4.5f
        private const val SHOULDER_Y = -2f
        private const val HOP_SPEED = 0.45f
        private const val HOP = 5f
        private const val DUCK = 1.2f

        fun createBodyLayer(): LayerDefinition {
            val mesh = MeshDefinition()
            val root = mesh.root.addOrReplaceChild("root", CubeListBuilder.create(), PartPose.offset(0f, 0f, 0f))
            val head = root.addOrReplaceChild("head", CubeListBuilder.create()
                .texOffs(0, 0).addBox(-4.5f, -9f, -4.5f, 9f, 9f, 9f), PartPose.offset(0f, -4f, 0f))
            head.addOrReplaceChild("hat", CubeListBuilder.create(), PartPose.offset(0f, -9f, 0f))
            val strawHat = head.addOrReplaceChild("straw_hat", CubeListBuilder.create()
                .texOffs(0, 18).addBox(-8.5f, -1f, -8.5f, 17f, 1f, 17f)
                .texOffs(36, 0).addBox(-4.5f, -5f, -4.5f, 9f, 4f, 9f, CubeDeformation(0.35f))
                .texOffs(72, 0).addBox(-3f, -9f, -3f, 6f, 4f, 6f, CubeDeformation(0.3f)), PartPose.offsetAndRotation(0f, -7.8f, 0f, -0.1f, 0f, 0.07f))
            val crow = strawHat.addOrReplaceChild("crow", CubeListBuilder.create()
                .texOffs(0, 76).addBox(-2f, -4f, -2.5f, 4f, 4f, 6f)
                .texOffs(38, 76).addBox(-1.5f, -3f, 3.5f, 3f, 1f, 3f)
                .texOffs(50, 76).addBox(-2.6f, -3.5f, -1.5f, 1f, 3f, 5f)
                .texOffs(50, 76).mirror().addBox(1.6f, -3.5f, -1.5f, 1f, 3f, 5f), PartPose.offsetAndRotation(0f, -9.2f, 0f, 0.09f, 0.35f, -0.07f))
            crow.addOrReplaceChild("crow_head", CubeListBuilder.create()
                .texOffs(20, 76).addBox(-1.5f, -3f, -2f, 3f, 3f, 3f)
                .texOffs(32, 76).addBox(-0.5f, -1.8f, -4f, 1f, 1f, 2f), PartPose.offset(0f, -3.2f, -1.6f))
            val body = root.addOrReplaceChild("body", CubeListBuilder.create()
                .texOffs(0, 36).addBox(-4.5f, 0f, -2.5f, 9f, 14f, 5f), PartPose.offset(0f, -4f, 0f))
            body.addOrReplaceChild("neck", CubeListBuilder.create()
                .texOffs(64, 51).addBox(-3.5f, -1.5f, -3.5f, 7f, 3f, 7f), PartPose.offset(0f, 0f, 0f))
            body.addOrReplaceChild("tails", CubeListBuilder.create()
                .texOffs(28, 36).addBox(-5.5f, 0f, -3.5f, 11f, 6f, 7f), PartPose.offset(0f, 11f, 0f))
            root.addOrReplaceChild("right_arm", CubeListBuilder.create()
                .texOffs(64, 36).addBox(-2f, -1f, -2f, 4f, 11f, 4f)
                .texOffs(96, 36).addBox(-2.5f, 8.5f, -2.5f, 5f, 4f, 5f)
                .texOffs(116, 36).addBox(-0.5f, 11f, -0.5f, 1f, 5f, 1f)
                .texOffs(116, 44).addBox(-2.5f, 13f, 0f, 5f, 5f, 0f, PlaneSide.NORTH), PartPose.offsetAndRotation(-4.5f, -2f, 0f, 0f, 0f, 1.5f))
            root.addOrReplaceChild("left_arm", CubeListBuilder.create()
                .texOffs(80, 36).addBox(-2f, -1f, -2f, 4f, 11f, 4f)
                .texOffs(96, 36).addBox(-2.5f, 8.5f, -2.5f, 5f, 4f, 5f)
                .texOffs(116, 36).addBox(-0.5f, 11f, -0.5f, 1f, 5f, 1f)
                .texOffs(116, 44).addBox(-2.5f, 13f, 0f, 5f, 5f, 0f, PlaneSide.NORTH), PartPose.offsetAndRotation(4.5f, -2f, 0f, 0f, 0f, -1.5f))
            root.addOrReplaceChild("right_leg", CubeListBuilder.create()
                .texOffs(0, 55).addBox(-1.5f, -2f, -1.5f, 3f, 15f, 3f)
                .texOffs(12, 55).addBox(-3.5f, 12f, -3.5f, 7f, 2f, 7f), PartPose.offset(0f, 10f, 0f))
            root.addOrReplaceChild("left_leg", CubeListBuilder.create(), PartPose.offset(0f, 10f, 0f))
            return LayerDefinition.create(mesh, 128, 128)
        }
    }
}
