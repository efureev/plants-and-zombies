package dev.efureev.sproutsquad.registry

import dev.efureev.sproutsquad.content.block.FireflyGlowBlock
import dev.efureev.sproutsquad.content.block.NeedleSpruceStumpBlock
import dev.efureev.sproutsquad.content.plant.FireflyBuddy
import joshxviii.plantz.PazMain
import net.minecraft.world.level.block.Block
import net.minecraft.world.level.block.LanternBlock
import net.minecraft.world.level.block.SoundType
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument
import net.minecraft.world.level.material.MapColor
import net.minecraft.world.level.material.PushReaction
import net.neoforged.bus.api.IEventBus
import net.neoforged.neoforge.registries.DeferredBlock
import net.neoforged.neoforge.registries.DeferredRegister
import java.util.function.UnaryOperator

/** Sprout Squad's own blocks, registered through DeferredRegister (see docs/en/WORKSHOP.md). */
object SquadBlocks {
    val BLOCKS: DeferredRegister.Blocks = DeferredRegister.createBlocks(PazMain.MODID)

    /** What a Needle Spruce leaves where it stood when it dies; no item of its own. */
    val NEEDLE_SPRUCE_STUMP: DeferredBlock<NeedleSpruceStumpBlock> = BLOCKS.registerBlock("needle_spruce_stump", ::NeedleSpruceStumpBlock, UnaryOperator {
        it.mapColor(MapColor.PODZOL).instrument(NoteBlockInstrument.BASS).strength(1.0f).sound(SoundType.WOOD).noOcclusion().ignitedByLava()
    })

    /** The light of a Firefly Buddy: an unseen block it keeps where it stands (FireflyBuddy.shine); no item of its own. */
    val FIREFLY_GLOW: DeferredBlock<FireflyGlowBlock> = BLOCKS.registerBlock("firefly_glow", ::FireflyGlowBlock, UnaryOperator {
        it.replaceable().noCollision().instabreak().noLootTable().noOcclusion().pushReaction(PushReaction.POPPED)
            .isValidSpawn { _, _, _, _ -> true }.lightLevel { FireflyBuddy.LIGHT }
    })

    /** What a Lantern Keeper carries: as bright as any lantern. */
    val KEEPERS_LANTERN: DeferredBlock<LanternBlock> = BLOCKS.registerBlock("keepers_lantern", ::LanternBlock, UnaryOperator {
        it.mapColor(MapColor.METAL).forceSolidOn().strength(3.5f).sound(SoundType.LANTERN).lightLevel { 15 }.noOcclusion().pushReaction(PushReaction.POPPED)
    })

    /** What the Crypt under the graveyard is built of (docs/en/STRUCTURES.md): as hard as stone bricks. */
    val GRAVE_BRICKS = graveBricks("grave_bricks")
    val CRACKED_GRAVE_BRICKS = graveBricks("cracked_grave_bricks")
    val MOSSY_GRAVE_BRICKS = graveBricks("mossy_grave_bricks")
    val CHISELED_GRAVE_BRICKS = graveBricks("chiseled_grave_bricks")

    private fun graveBricks(id: String): DeferredBlock<Block> = BLOCKS.registerSimpleBlock(id, UnaryOperator {
        it.mapColor(MapColor.TERRACOTTA_PURPLE).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops().strength(1.5f, 6.0f).sound(SoundType.DEEPSLATE_BRICKS)
    })

    fun register(modBus: IEventBus) {
        BLOCKS.register(modBus)
    }
}
