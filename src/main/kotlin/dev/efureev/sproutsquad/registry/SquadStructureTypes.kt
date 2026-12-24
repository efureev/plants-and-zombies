package dev.efureev.sproutsquad.registry

import dev.efureev.sproutsquad.structures.BuriedJigsawStructure
import joshxviii.plantz.PazMain
import net.minecraft.core.registries.Registries
import net.minecraft.world.level.levelgen.structure.StructureType
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DeferredHolder
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.function.Supplier

/** Sprout Squad's own kinds of structures; the structures themselves are data (data/sproutsquad/worldgen/structure). */
object SquadStructureTypes {
    private val TYPES: DeferredRegister<StructureType<*>> = DeferredRegister.create(Registries.STRUCTURE_TYPE, PazMain.MODID)

    val BURIED_JIGSAW: DeferredHolder<StructureType<*>, StructureType<BuriedJigsawStructure>> =
        TYPES.register("buried_jigsaw", Supplier { StructureType { BuriedJigsawStructure.CODEC } })

    fun register(modBus: IEventBus) {
        TYPES.register(modBus)
    }
}
