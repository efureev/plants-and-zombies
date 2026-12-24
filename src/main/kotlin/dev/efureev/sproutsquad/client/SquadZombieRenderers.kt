package dev.efureev.sproutsquad.client

import dev.efureev.sproutsquad.client.model.BedsheetGhostModel
import dev.efureev.sproutsquad.client.model.LanternKeeperModel
import dev.efureev.sproutsquad.content.zombie.BedsheetGhost
import dev.efureev.sproutsquad.content.zombie.LanternKeeper
import joshxviii.plantz.entity.zombie.PazZombie
import joshxviii.plantz.renderer.entity.zombie.PazZombieRenderState
import joshxviii.plantz.renderer.entity.zombie.PazZombieRenderer
import net.minecraft.client.renderer.entity.EntityRendererProvider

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
