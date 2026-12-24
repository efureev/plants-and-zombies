package dev.efureev.sproutsquad.registry

import joshxviii.plantz.PazMain
import net.minecraft.core.registries.Registries
import net.minecraft.sounds.SoundEvent
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DeferredHolder
import net.neoforged.neoforge.registries.DeferredRegister

/** Sprout Squad's own sounds; their files and subtitles are in `assets/sproutsquad/sounds.json`. */
object SquadSounds {
    val SOUNDS: DeferredRegister<SoundEvent> = DeferredRegister.create(Registries.SOUND_EVENT, PazMain.MODID)

    val GIFT_BOX_OPEN = sound("item.gift_box.open")
    val BEDSHEET_GHOST_AMBIENT = sound("entity.bedsheet_ghost.ambient")
    val BEDSHEET_GHOST_FLUTTER = sound("entity.bedsheet_ghost.flutter")
    val LANTERN_KEEPER_LANTERN_BREAK = sound("entity.lantern_keeper.lantern_break")

    val SCARECROW_LORD_AMBIENT = sound("entity.scarecrow_lord.ambient")
    val SCARECROW_LORD_HURT = sound("entity.scarecrow_lord.hurt")
    val SCARECROW_LORD_DEATH = sound("entity.scarecrow_lord.death")
    val SCARECROW_LORD_CALL = sound("entity.scarecrow_lord.call")
    val SCARECROW_LORD_VANISH = sound("entity.scarecrow_lord.vanish")
    val SCARECROW_LORD_FOUND = sound("entity.scarecrow_lord.found")
    val SCARECROW_LORD_FALL_APART = sound("entity.scarecrow_lord.fall_apart")
    val ZOMBIE_CROW_AMBIENT = sound("entity.zombie_crow.ambient")
    val ZOMBIE_CROW_HURT = sound("entity.zombie_crow.hurt")
    val ZOMBIE_CROW_DEATH = sound("entity.zombie_crow.death")

    fun register(modBus: IEventBus) {
        SOUNDS.register(modBus)
    }

    private fun sound(name: String): DeferredHolder<SoundEvent, SoundEvent> = SOUNDS.register(name) { id -> SoundEvent.createVariableRangeEvent(id) }
}
