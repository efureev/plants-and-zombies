package dev.efureev.sproutsquad.client

import dev.efureev.sproutsquad.debug.HangWatchdog
import net.minecraft.client.Minecraft
import net.neoforged.neoforge.client.event.RenderFrameEvent
import net.neoforged.neoforge.common.NeoForge
import net.neoforged.neoforge.event.GameShuttingDownEvent
import java.util.concurrent.TimeUnit

/**
 * Watches the client's render thread: when it draws no frame for 20 seconds (the game froze), [HangWatchdog]
 * writes the stacks of all threads to `logs/sproutsquad-hang-<time>.txt` in the game folder.
 * Frames keep coming on loading and saving screens too, so only a real freeze counts.
 *
 * `-Dsproutsquad.hangWatchdog=false` turns it off; a number sets the seconds instead of 20.
 */
object ClientHangWatchdog {
    private const val PROPERTY = "sproutsquad.hangWatchdog"
    private const val DEFAULT_SECONDS = 20L

    private var watchdog: HangWatchdog? = null

    fun init() {
        val setting = System.getProperty(PROPERTY)
        if (setting.equals("false", ignoreCase = true)) return
        val seconds = setting?.toLongOrNull()?.takeIf { it > 0 } ?: DEFAULT_SECONDS
        // started by the first frame: that is the render thread, and the game folder is known by then
        NeoForge.EVENT_BUS.addListener(RenderFrameEvent.Post::class.java) { (watchdog ?: start(seconds)).beat() }
        // quitting saves the world with no frames drawn: that is not a freeze
        NeoForge.EVENT_BUS.addListener(GameShuttingDownEvent::class.java) { watchdog?.stop() }
    }

    private fun start(seconds: Long): HangWatchdog {
        val logs = Minecraft.getInstance().gameDirectory.toPath().toAbsolutePath().normalize().resolve("logs")
        return HangWatchdog(Thread.currentThread(), logs, stallNanos = TimeUnit.SECONDS.toNanos(seconds))
            .start().also { watchdog = it }
    }
}
