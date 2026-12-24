package dev.efureev.sproutsquad.client

import com.mojang.math.Axis
import joshxviii.plantz.PazModels.HAS_HYPNO_KEY
import joshxviii.plantz.pazResource
import net.minecraft.client.Minecraft
import net.minecraft.util.LightCoordsUtil
import net.minecraft.client.renderer.entity.state.AvatarRenderState
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState
import net.minecraft.client.renderer.rendertype.RenderTypes
import net.minecraft.client.renderer.texture.OverlayTexture
import net.neoforged.neoforge.client.event.RenderLivingEvent
import net.neoforged.neoforge.common.NeoForge

/**
 * A slowly turning spiral above the head of a hypnotized mob: in a crowd its purple tint alone does not tell who
 * fights on the players' side. The picture is the effect's own icon.
 */
object AllyMark {
    private val TEXTURE = pazResource("textures/mob_effect/hypnotize.png")
    private const val SIZE = 0.45f
    private const val GAP = 0.45f
    /** Above a name (a line of text is about a quarter of a block high). */
    private const val NAME_HEIGHT = 0.3f
    private const val DEGREES_PER_TICK = 4f
    private const val MAX_DISTANCE_SQR = 48.0 * 48.0

    fun init() {
        NeoForge.EVENT_BUS.addListener(RenderLivingEvent.Post::class.java) { event -> submit(event) }
    }

    private fun submit(event: RenderLivingEvent.Post<*, *, *>) {
        val state: LivingEntityRenderState = event.renderState
        if (state.getRenderData(HAS_HYPNO_KEY) != true || state is AvatarRenderState || state.isInvisible || state.deathTime > 0f) return
        if (state.distanceToCameraSq > MAX_DISTANCE_SQR) return
        val pose = event.poseStack
        pose.pushPose()
        pose.translate(0f, state.boundingBoxHeight + GAP + (if (state.nameTag != null) NAME_HEIGHT else 0f), 0f)
        pose.rotate(Minecraft.getInstance().gameRenderer.mainCamera().rotation())
        pose.rotate(Axis.ZP.rotationDegrees(-state.ageInTicks * DEGREES_PER_TICK % 360f))
        event.submitNodeCollector.submitCustomGeometry(pose, RenderTypes.entityCutout(TEXTURE)) { at, buffer ->
            for ((x, y) in CORNERS) buffer.addVertex(at, x * SIZE, y * SIZE, 0f).setColor(-1).setUv(x + 0.5f, 0.5f - y)
                .setOverlay(OverlayTexture.NO_OVERLAY).setLight(LightCoordsUtil.FULL_BRIGHT).setNormal(0f, 1f, 0f) // straight up, not turned with the mark: it would darken
        }
        pose.popPose()
    }

    private val CORNERS = listOf(-0.5f to -0.5f, 0.5f to -0.5f, 0.5f to 0.5f, -0.5f to 0.5f)
}
