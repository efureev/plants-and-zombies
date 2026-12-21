package dev.efureev.sproutsquad.debug

import com.mojang.logging.LogUtils
import java.io.IOException
import java.lang.management.ManagementFactory
import java.lang.management.ThreadInfo
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.StandardOpenOption
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import java.util.function.LongSupplier

/**
 * Notices a thread that stopped making progress and writes the stacks of all threads to
 * `<dir>/sproutsquad-hang-<time>.txt`, so a frozen game leaves the place it is stuck in behind
 * (macOS's own hang reports do not sample Java). See docs/en/INSTALL.md, "If something goes wrong".
 *
 * The watched thread calls [beat] whenever it makes progress (the client: every frame, `ClientHangWatchdog`).
 * Once it has not beaten for [stallNanos], the stacks are written; a second time after another [stallNanos]
 * into the same file, with the watched thread's CPU time in between (busy = a loop, near zero = waiting);
 * then nothing more until it beats again. The file is written directly, not through the logger,
 * which may be what is stuck.
 *
 * [check] runs on the watchdog's own daemon thread every [checkNanos] ([start]); tests call it with a made-up clock.
 * When the watchdog itself did not run for a long time (the computer slept, the process was stopped),
 * that time does not count as a stall.
 */
class HangWatchdog(
    private val watched: Thread,
    private val dir: Path,
    private val stallNanos: Long = TimeUnit.SECONDS.toNanos(20),
    private val checkNanos: Long = TimeUnit.SECONDS.toNanos(1),
    private val clock: LongSupplier = LongSupplier { System.nanoTime() },
) {
    private val lastBeat = AtomicLong(clock.asLong)
    private var lastCheck = lastBeat.get()
    /** The file of the current stall, the dumps written into it, and the watched thread's CPU time at the first one. */
    private var stallFile: Path? = null
    private var dumps = 0
    private var cpuAtFirstDump = -1L
    /** The last beat before the current stall: how long it lasted is told when the thread beats again. */
    private var stallBeat = 0L
    @Volatile private var stopped = false
    private var thread: Thread? = null

    fun beat() = lastBeat.set(clock.asLong)

    /** Looks at the watched thread once, at [now]; returns the file it wrote to, if it wrote. */
    fun check(now: Long = clock.asLong): Path? {
        val sinceCheck = now - lastCheck
        lastCheck = now
        if (sinceCheck > stallNanos / 2) {
            // the watchdog did not run either: the time it missed is not the watched thread's fault
            val beat = lastBeat.get()
            lastBeat.compareAndSet(beat, beat + sinceCheck - checkNanos)
        }
        val stalled = now - lastBeat.get()
        if (stalled < stallNanos) {
            if (dumps > 0) LOGGER.info("{} made progress again after {}", watched.name, seconds(lastBeat.get() - stallBeat))
            stallFile = null
            dumps = 0
            return null
        }
        if (dumps >= DUMPS_PER_STALL || stalled < stallNanos * (dumps + 1)) return null
        return dump(stalled)
    }

    fun start(): HangWatchdog {
        thread = Thread({
            while (!stopped) {
                try {
                    TimeUnit.NANOSECONDS.sleep(checkNanos)
                    check()
                } catch (_: InterruptedException) {
                    return@Thread
                } catch (e: Exception) {
                    LOGGER.error("Hang watchdog failed", e)
                }
            }
        }, "Sprout Squad hang watchdog").apply {
            isDaemon = true
            start()
        }
        return this
    }

    fun stop() {
        stopped = true
        thread?.interrupt()
    }

    private fun dump(stalled: Long): Path? {
        val threads = ManagementFactory.getThreadMXBean()
        val cpu = if (threads.isThreadCpuTimeSupported) threads.getThreadCpuTime(watched.threadId()) else -1L
        dumps++
        val text = buildString {
            append("${watched.name} has made no progress for ${seconds(stalled)}")
            append(" (Sprout Squad hang watchdog, dump $dumps of $DUMPS_PER_STALL, ${LocalDateTime.now().format(HUMAN_TIME)})\n")
            if (dumps == 1) {
                cpuAtFirstDump = cpu
                stallBeat = lastBeat.get()
                append("Java ${System.getProperty("java.version")}, ${System.getProperty("os.name")} ${System.getProperty("os.version")} ${System.getProperty("os.arch")}\n")
            } else if (cpu >= 0 && cpuAtFirstDump >= 0) {
                val busy = TimeUnit.NANOSECONDS.toMillis(cpu - cpuAtFirstDump)
                append("CPU time of ${watched.name} since dump 1: $busy ms (near the time between the dumps: busy in a loop; near zero: waiting)\n")
            }
            val deadlocked = threads.findDeadlockedThreads()?.toSet().orEmpty()
            append("Deadlocked threads: ${if (deadlocked.isEmpty()) "none" else deadlocked.joinToString()}\n\n")
            val infos = threads.dumpAllThreads(threads.isObjectMonitorUsageSupported, threads.isSynchronizerUsageSupported)
                .sortedWith(compareBy({ it.threadId != watched.threadId() }, { it.threadName }))
            for (info in infos) appendThread(info, if (threads.isThreadCpuTimeSupported) threads.getThreadCpuTime(info.threadId) else -1L)
            append("\n")
        }
        return try {
            val file = stallFile ?: newFile()
            Files.writeString(file, text, StandardOpenOption.APPEND)
            stallFile = file
            LOGGER.warn("{} has made no progress for {}; the stacks of all threads are in {}", watched.name, seconds(stalled), file)
            file
        } catch (e: IOException) {
            LOGGER.error("Hang watchdog could not write the thread dump to {}", dir, e)
            null
        }
    }

    private fun newFile(): Path {
        Files.createDirectories(dir)
        val stamp = LocalDateTime.now().format(FILE_TIME)
        var n = 1
        while (true) {
            val file = dir.resolve(if (n == 1) "sproutsquad-hang-$stamp.txt" else "sproutsquad-hang-$stamp-$n.txt")
            try {
                return Files.createFile(file)
            } catch (_: FileAlreadyExistsException) {
                n++
            }
        }
    }

    /** Like [ThreadInfo.toString], but with the whole stack (that one stops after eight frames). */
    private fun StringBuilder.appendThread(info: ThreadInfo, cpu: Long) {
        append("\"${info.threadName}\" #${info.threadId}${if (info.isDaemon) " daemon" else ""} ${info.threadState}")
        if (cpu >= 0) append(" cpu=${TimeUnit.NANOSECONDS.toMillis(cpu)}ms")
        if (info.isInNative) append(" (in native code)")
        append('\n')
        info.lockInfo?.let { lock ->
            append("    waiting for $lock")
            info.lockOwnerName?.let { append(" held by \"$it\" #${info.lockOwnerId}") }
            append('\n')
        }
        val monitors = info.lockedMonitors.groupBy { it.lockedStackDepth }
        info.stackTrace.forEachIndexed { depth, frame ->
            append("    at $frame\n")
            monitors[depth]?.forEach { append("    - locked $it\n") }
        }
        if (info.lockedSynchronizers.isNotEmpty()) append("    locked synchronizers: ${info.lockedSynchronizers.joinToString()}\n")
        append('\n')
    }

    companion object {
        private val LOGGER = LogUtils.getLogger()
        const val DUMPS_PER_STALL = 2
        private val FILE_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd_HH.mm.ss")
        private val HUMAN_TIME = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")

        private fun seconds(nanos: Long) = String.format(Locale.ROOT, "%.1f s", nanos / 1e9)
    }
}
