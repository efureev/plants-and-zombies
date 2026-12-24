package dev.efureev.sproutsquad.fixes

import net.minecraft.ChatFormatting
import net.minecraft.core.BlockPos
import net.minecraft.network.chat.Component
import net.minecraft.network.chat.ComponentUtils
import net.minecraft.server.level.ServerLevel
import net.minecraft.server.level.ServerPlayer
import java.util.UUID

/**
 * Tells players who left a running raid where its flag is: with them gone the raid waits, its HUD is off the screen, and
 * nothing said that it is still there. Someone who died, went to another dimension or left the game is told once back in
 * the raid's level. See docs/en/FEATURES.md, "Flags". One per raid, not saved.
 */
class RaidReminder(private val center: BlockPos) {
    private val away = mutableSetOf<UUID>()
    private val told = mutableMapOf<UUID, Long>()

    /** A player the raid let go of: told at once when it walked away, or else once it is back. */
    fun left(level: ServerLevel, player: ServerPlayer) {
        if (!player.hasDisconnected() && player.isAlive && player.level() === level) tell(player, level.gameTime)
        else away += player.uuid
    }

    /** @param isNear whether the player is in the raid's reach (it joins the raid again by itself) */
    fun check(level: ServerLevel, time: Long, findPlayer: (UUID) -> ServerPlayer?, isNear: (ServerPlayer) -> Boolean) {
        away.removeIf { id ->
            val player = findPlayer(id)
            val back = player != null && player.isAlive && player.level() === level
            if (back && !isNear(player)) tell(player, time)
            back
        }
    }

    private fun tell(player: ServerPlayer, time: Long) {
        val last = told[player.uuid]
        if (last != null && time - last < QUIET_TICKS) return
        told[player.uuid] = time
        player.sendSystemMessage(message())
    }

    private fun message(): Component {
        val place = ComponentUtils.wrapInSquareBrackets(Component.translatable("chat.coordinates", center.x, center.y, center.z)).withStyle(ChatFormatting.GREEN)
        return Component.translatable(KEY, place).withStyle(ChatFormatting.GOLD)
    }

    companion object {
        const val KEY = "event.sproutsquad.zombie_raid.come_back"
        /** Not more often than once a minute for a player walking along the edge of the raid. */
        const val QUIET_TICKS = 1200
    }
}
