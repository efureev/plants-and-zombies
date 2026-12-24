package joshxviii.plantz.renderer

import com.mojang.blaze3d.vertex.PoseStack
import com.mojang.blaze3d.vertex.VertexConsumer
import joshxviii.plantz.PazEntities
import joshxviii.plantz.pazResource
import joshxviii.plantz.renderer.entity.ProjectileRenderState
import net.minecraft.client.Minecraft
import net.minecraft.client.model.geom.ModelPart
import net.minecraft.client.renderer.blockentity.state.BlockEntityRenderState
import net.minecraft.client.renderer.entity.state.EntityRenderState
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState
import net.minecraft.client.renderer.texture.OverlayTexture
import net.minecraft.resources.Identifier
import net.minecraft.server.packs.resources.ResourceManager
import net.minecraft.util.ARGB
import net.minecraft.world.entity.EntityType
import org.spongepowered.asm.mixin.Unique
import java.util.Optional

object RenderingUtils {
    fun plane(
        pose: PoseStack.Pose,
        buffer: VertexConsumer,
        lightCoords: Int,
        color: Int = 0xFFFFFFF,
    ) {
        vertex(pose, buffer, -0.5f, -0.5f, color, 0f, 1f, lightCoords)
        vertex(pose, buffer, 0.5f, -0.5f, color, 1f, 1f, lightCoords)
        vertex(pose, buffer, 0.5f, 0.5f, color, 1f, 0f, lightCoords)
        vertex(pose, buffer, -0.5f, 0.5f, color, 0f, 0f, lightCoords)
    }

    fun vertex(
        pose: PoseStack.Pose,
        buffer: VertexConsumer,
        x: Float,
        y: Float,
        color: Int,
        u: Float,
        v: Float,
        lightCoords: Int,
        overlay: Int = OverlayTexture.NO_OVERLAY
    ) {
        buffer.addVertex(pose, x, y, 0.0f)
            .setColor(ARGB.red(color), ARGB.green(color), ARGB.blue(color), ARGB.alpha(color))
            .setUv(u, v)
            .setOverlay(overlay)
            .setLight(lightCoords)
            .setNormal(pose, 0.0f, 1.0f, 0.0f)
    }
}

// MODEL RENDERING
fun ModelPart?.getChildOrNull(name: String): ModelPart? = if (this?.hasChild(name) == true) this.getChild(name) else null

fun ModelPart?.findOrNull(name: String): ModelPart? {
    val found = getChildOrNull(name)
    if (found != null) return found
    val children = this?.allParts?: return null
    for (child in children) return child.findOrNull(name)
    return null
}

fun ModelPart?.scale(scale: Float) {
    this?.xScale = scale
    this?.yScale = scale
    this?.zScale = scale
}

@Unique
fun ModelPart.scaleDownRotation(scale: Float) {
    xRot *= scale
    yRot *= scale
    zRot *= scale
}

fun List<String>.permutationsDescending(): List<String> = buildList {
    add(this@permutationsDescending.joinToString("_"))
    for (i in size - 1 downTo 1) {
        // Sprout Squad: joined with "_" like the full list; "" gave names like "baby" + "sleep" = "babysleep"
        add(this@permutationsDescending.subList(0, i).joinToString("_"))
    }
}

private val resolvedTextureCache = HashMap<String, Optional<Identifier>>()
private val textureExistsCache = HashMap<Identifier, Boolean>()

fun clearTextureResolutionCache() {
    resolvedTextureCache.clear()
    textureExistsCache.clear()
}

fun resolveTextureLocation(base: String, rm: ResourceManager, suffixes: List<String> = listOf()): Identifier? {
    val key = buildString {
        append(base)
        for (suffix in suffixes) {
            append('\u0001')
            append(suffix)
        }
    }
    resolvedTextureCache[key]?.let { return it.orElse(null) }
    val found = findTextureLocation(base, rm, suffixes)
    resolvedTextureCache[key] = Optional.ofNullable(found)
    return found
}

private fun findTextureLocation(base: String, rm: ResourceManager, suffixes: List<String>): Identifier? {
    for (suffix in suffixes.permutationsDescending()) {
        if (suffix.isEmpty()) break
        val candidate = pazResource("${base}_${suffix}.png")
        if (rm.getResource(candidate).isPresent) return candidate
    }
    return null
}

val MAGIC_NAMES = mapOf<EntityType<*>, List<String>>(
    PazEntities.SUNFLOWER           to listOf("vampire"),
    PazEntities.MARIGOLD            to listOf("flowey", "rainbow"),
    PazEntities.CHOMPER             to listOf("chester"),
    PazEntities.FIRE_PEA_SHOOTER    to listOf("blaze"),
    PazEntities.DISCO_ZOMBIE        to listOf("mj"),
    PazEntities.BROWN_COAT          to listOf("tugboat", "mustache")
)
fun LivingEntityRenderState.validMagicName(name: String): String? {
    val type = this.entityType
    val str = name.lowercase()
    MAGIC_NAMES.forEach { (entityType, names) ->
        if (entityType == type) return if (names.contains(str)) str else null
    }
    return null
}

fun BlockEntityRenderState.getTextureLocation(path: String): Identifier {
    return pazResource("${path}.png")
}

fun EntityRenderState.getProjectileTextureLocation(emissive: Boolean = false): Identifier? {
    val entityName = entityType.toShortString().lowercase()
    val path = "${ProjectileRenderState.TEXTURE_PATH}/${entityName}${if (emissive) "_emissive" else ""}.png"
    val texture = pazResource(path)
    val isValid = textureExistsCache.getOrPut(texture) {
        Minecraft.getInstance().resourceManager.getResource(texture).isPresent
    }
    return if (isValid) texture else null
}

fun EntityRenderState.getTextureLocation(basePath: String, suffixes: List<String> = emptyList()): Identifier {
    val entityName = entityType.toShortString().lowercase()
    val base = "${basePath}/${entityName}/${entityName}"
    val rm = Minecraft.getInstance().resourceManager

    val textureLocation = resolveTextureLocation(base, rm, suffixes)
    return textureLocation?: pazResource("${base}.png")
}

fun EntityRenderState.getEmissiveTextureLocation(basePath: String, suffixes: List<String> = emptyList()): Identifier? =
    getLayerTextureLocation(basePath, suffixes, "emissive")

/**
 * Sprout Squad: a glowing layer belongs to the texture actually drawn: <resolved texture>_[layer].png, or none. Appending
 * the layer to the suffixes let the lookup fall back to a plain variant (_sleep, _baby, _damage_low) and draw it full-bright.
 */
fun EntityRenderState.getLayerTextureLocation(basePath: String, suffixes: List<String>, layer: String): Identifier? {
    val diffuse = getTextureLocation(basePath, suffixes)
    val texture = diffuse.withPath(diffuse.path.removeSuffix(".png") + "_$layer.png")
    return texture.takeIf { textureExistsCache.getOrPut(it) { Minecraft.getInstance().resourceManager.getResource(it).isPresent } }
}
