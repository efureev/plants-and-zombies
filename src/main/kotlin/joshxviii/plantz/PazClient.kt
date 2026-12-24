package joshxviii.plantz

import joshxviii.plantz.PazItems.DUCKY_TUBE
import joshxviii.plantz.PazItems.DYE_BLASTER
import joshxviii.plantz.PazItems.GARDENING_GLOVE
import joshxviii.plantz.PazItems.PLANT_POT_HELMET
import joshxviii.plantz.PazItems.FOOTBALL_HELMET
import joshxviii.plantz.PazItems.ROLLER_SKATES
import joshxviii.plantz.audio.LawnMowerSoundManager
import joshxviii.plantz.audio.RaidMusicManager
import joshxviii.plantz.audio.RailGrindSoundManager
import joshxviii.plantz.item.DuckTubeItem
import joshxviii.plantz.item.DyeBlasterItem
import joshxviii.plantz.item.FootballHelmetItem
import joshxviii.plantz.item.GardeningGloveItem
import joshxviii.plantz.item.PlantPotHelmetItem
import joshxviii.plantz.item.RollerSkatesItem
import joshxviii.plantz.item.SeedPacketItem
import joshxviii.plantz.renderer.clearTextureResolutionCache
import net.neoforged.neoforge.client.event.AddClientReloadListenersEvent
import net.neoforged.neoforge.client.event.ClientTickEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.AddServerReloadListenersEvent
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent
import net.minecraft.client.KeyMapping
import net.minecraft.client.Minecraft
import net.minecraft.network.chat.Component
import net.minecraft.server.packs.resources.ResourceManagerReloadListener

object PazClient {
	fun onInitializeClient() {
		PazConfig.load()
		PazClientNetwork.initialize()
		PazRenderPipelines.initialize()

		NeoForge.EVENT_BUS.addListener(ClientTickEvent.Post::class.java) {
			val minecraft = Minecraft.getInstance()
			RailGrindSoundManager.tick(minecraft)
			LawnMowerSoundManager.tick(minecraft)
		}

		NeoForge.EVENT_BUS.addListener(AddServerReloadListenersEvent::class.java) { event ->
			event.addListener(
				pazResource("server_data_reload"),
				// Sprout Squad: the integrated server reloads on its own thread; the cache belongs to the client thread
				ResourceManagerReloadListener({ Minecraft.getInstance().execute { PazNetwork.ZombieRaidClientCache.clear() } })
			)
		}

		// custom tooltips
		NeoForge.EVENT_BUS.addListener(ItemTooltipEvent::class.java) { event ->
			val stack = event.itemStack
			val lines = event.toolTip
			val minecraft = Minecraft.getInstance()
			val sneakKey = keybindFormat(minecraft.options.keyShift)
			val sprintKey = keybindFormat(minecraft.options.keySprint)
			val rightClick = keybindFormat(minecraft.options.keyAttack)
			val leftClick = keybindFormat(minecraft.options.keyUse)

			if (stack.`is`(GARDENING_GLOVE)) GardeningGloveItem.addToTooltip(lines, stack)
			if (stack.`is`(PLANT_POT_HELMET)) PlantPotHelmetItem.addToTooltip(lines)
			if (stack.`is`(DYE_BLASTER)) DyeBlasterItem.addToTooltip(lines)
			if (stack.`is`(DUCKY_TUBE)) DuckTubeItem.addToTooltip(lines)
			// Sprout Squad: these two had their description but were never added to the tooltip
			if (stack.`is`(FOOTBALL_HELMET)) FootballHelmetItem.addToTooltip(lines)
			if (stack.`is`(ROLLER_SKATES)) RollerSkatesItem.addToTooltip(lines)
			if (stack.`is`(PazItems.SEED_PACKET)) SeedPacketItem.addToTooltip(lines, stack)
		}
	}
	fun registerClientReloadListeners(event: AddClientReloadListenersEvent) {
		event.addListener(
			pazResource("client_reload"),
			ResourceManagerReloadListener({
				clearTextureResolutionCache()
				if (PazNetwork.ZombieRaidClientCache.isActive()) { RaidMusicManager.restart() }
			})
		)
	}

	fun keybindFormat(keybind: KeyMapping): Component {
		return Component.translatable("chat.square_brackets", keybind.translatedKeyMessage).withColor(0x51ff53)
	}
}