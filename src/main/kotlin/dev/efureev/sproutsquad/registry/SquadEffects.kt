package dev.efureev.sproutsquad.registry

import dev.efureev.sproutsquad.content.effect.SpottedEffect
import joshxviii.plantz.PazMain
import net.minecraft.core.registries.Registries
import net.minecraft.world.effect.MobEffect
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DeferredHolder
import net.neoforged.neoforge.registries.DeferredRegister

/** Sprout Squad's own mob effects; their icons are in `textures/mob_effect/`. */
object SquadEffects {
    val MOB_EFFECTS: DeferredRegister<MobEffect> = DeferredRegister.create(Registries.MOB_EFFECT, PazMain.MODID)

    /** In the sight of an Eyeblossom Watcher: takes more damage ([SpottedEffect]). */
    val SPOTTED: DeferredHolder<MobEffect, SpottedEffect> = MOB_EFFECTS.register("spotted") { -> SpottedEffect() }

    fun register(modBus: IEventBus) {
        MOB_EFFECTS.register(modBus)
        SpottedEffect.register()
    }
}
