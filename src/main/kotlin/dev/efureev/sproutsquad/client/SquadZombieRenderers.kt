package dev.efureev.sproutsquad.client

import dev.efureev.sproutsquad.client.model.BedsheetGhostModel
import dev.efureev.sproutsquad.client.model.LanternKeeperModel
import dev.efureev.sproutsquad.client.model.ScarecrowLordModel
import dev.efureev.sproutsquad.client.model.ScarecrowLordRenderState
import dev.efureev.sproutsquad.client.model.ZombieCrowModel
import dev.efureev.sproutsquad.content.zombie.BedsheetGhost
import dev.efureev.sproutsquad.content.zombie.LanternKeeper
import dev.efureev.sproutsquad.content.zombie.ScarecrowLord
import dev.efureev.sproutsquad.content.zombie.ZombieCrow
import joshxviii.plantz.entity.zombie.PazZombie
import joshxviii.plantz.pazResource
import joshxviii.plantz.renderer.entity.zombie.PazZombieRenderState
import joshxviii.plantz.renderer.entity.zombie.PazZombieRenderer
import net.minecraft.client.renderer.culling.Frustum
import net.minecraft.client.renderer.entity.EntityRendererProvider
import net.minecraft.client.renderer.entity.MobRenderer
import net.minecraft.resources.Identifier

/** The sheet with a hole once something went through it: `bedsheet_ghost_torn.png`. */
class BedsheetGhostRenderer(context: EntityRendererProvider.Context) :
    PazZombieRenderer(context, BedsheetGhostModel(context.bakeLayer(BedsheetGhostModel.LAYER_LOCATION)), null) {

    override fun extractRenderState(entity: PazZombie, state: PazZombieRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        if (entity is BedsheetGhost && !entity.sheetWhole) state.textureExtra = listOf("torn")
    }
}

/** Without the lantern: `lantern_keeper_lost.png`, and the model leaves the lantern out. */
class LanternKeeperRenderer(context: EntityRendererProvider.Context) :
    PazZombieRenderer(context, LanternKeeperModel(context.bakeLayer(LanternKeeperModel.LAYER_LOCATION)), null) {

    override fun extractRenderState(entity: PazZombie, state: PazZombieRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        if (entity is LanternKeeper && !entity.hasLantern) state.textureExtra = listOf(LanternKeeperModel.LOST)
    }
}

/** Him and his straw doubles, which look the same but for the crow on his hat. */
class ScarecrowLordRenderer(context: EntityRendererProvider.Context) :
    PazZombieRenderer(context, ScarecrowLordModel(context.bakeLayer(ScarecrowLordModel.LAYER_LOCATION)), null) {

    override fun createRenderState(): PazZombieRenderState = ScarecrowLordRenderState()

    /** The game slides an entity to its new place over a few frames: that would tell who of the four is the real one. */
    override fun shouldRender(entity: PazZombie, culler: Frustum, camX: Double, camY: Double, camZ: Double, partialTicks: Float): Boolean =
        !(entity is ScarecrowLord && entity.isUnseen) && super.shouldRender(entity, culler, camX, camY, camZ, partialTicks)

    override fun extractRenderState(entity: PazZombie, state: PazZombieRenderState, partialTicks: Float) {
        super.extractRenderState(entity, state, partialTicks)
        if (entity !is ScarecrowLord || state !is ScarecrowLordRenderState) return
        state.still = entity.isHiding || entity.isDouble
        state.dazed = entity.isDazed
        state.calling = entity.isCalling
        state.hasCrow = !entity.isDouble
        state.crowOut = entity.crowOut(partialTicks)
        if (state.still) state.textureExtra = listOf(ScarecrowLordModel.STILL)
    }
}

class ZombieCrowRenderer(context: EntityRendererProvider.Context) :
    MobRenderer<ZombieCrow, PazZombieRenderState, ZombieCrowModel>(context, ZombieCrowModel(context.bakeLayer(ZombieCrowModel.LAYER_LOCATION)), 0.25f) {

    override fun createRenderState(): PazZombieRenderState = PazZombieRenderState()

    override fun getTextureLocation(state: PazZombieRenderState): Identifier = TEXTURE

    private companion object {
        val TEXTURE: Identifier = pazResource("textures/entity/zombie/zombie_crow/zombie_crow.png")
    }
}
