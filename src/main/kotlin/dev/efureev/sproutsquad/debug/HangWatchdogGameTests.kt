package dev.efureev.sproutsquad.debug

import net.minecraft.gametest.framework.GameTestHelper
import java.nio.file.Files
import java.nio.file.Path
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicLong
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import kotlin.io.path.readText

/**
 * [HangWatchdog] with a made-up clock (seconds of it pass in one call) watching a real thread
 * held in [FakeRenderLoop.drawFrame], so the dump has a real stack to show.
 */
object HangWatchdogGameTests {
    private val SECOND = TimeUnit.SECONDS.toNanos(1)

    private object FakeRenderLoop {
        fun drawFrame(release: CountDownLatch) = release.await()
    }

    /** A clock, a stuck thread, a watchdog over it with the client's timings, and a folder for its files. */
    private class Rig {
        val now = AtomicLong()
        val gc = AtomicLong()
        val release = CountDownLatch(1)
        val thread = Thread({ FakeRenderLoop.drawFrame(release) }, "Fake render thread").apply { isDaemon = true; start() }
        val dir: Path = Files.createTempDirectory("sproutsquad-hang-test")
        val watchdog = HangWatchdog(thread, dir, stallNanos = 20 * SECOND, checkNanos = SECOND, clock = { now.get() }, gcNanos = { gc.get() })

        init {
            val deadline = System.nanoTime() + 2 * SECOND
            while (thread.state != Thread.State.WAITING && System.nanoTime() < deadline) Thread.sleep(1)
        }

        /** Advances the clock second by second up to [seconds], checking each second, beating every [beatEvery] if set. */
        fun runTo(seconds: Long, beatEvery: Long? = null) {
            while (now.get() < seconds * SECOND) {
                now.addAndGet(SECOND)
                if (beatEvery != null && (now.get() / SECOND) % beatEvery == 0L) watchdog.beat()
                watchdog.check()
            }
        }

        fun files() = dir.listDirectoryEntries().sortedBy { it.name }

        fun close() {
            release.countDown()
            thread.join(1000)
            files().forEach(Files::delete)
            Files.delete(dir)
        }
    }

    private fun Rig.use(helper: GameTestHelper, test: Rig.() -> Unit) {
        try {
            test()
        } finally {
            close()
        }
        helper.succeed()
    }

    /** A thread that stops beating is dumped after 20 s, again after 40 s into the same file, then left alone. */
    fun dumpsStuckThread(helper: GameTestHelper) = Rig().use(helper) {
        runTo(19)
        helper.assertTrue(files().isEmpty(), "a dump before the thread was stuck for 20 s")
        runTo(20)
        val file = files().singleOrNull()
        helper.assertTrue(file != null, "no dump after 20 s without a beat: ${files()}")
        helper.assertTrue(file!!.name.matches(Regex("sproutsquad-hang-\\d{4}-\\d\\d-\\d\\d_\\d\\d\\.\\d\\d\\.\\d\\d\\.txt")), "file name ${file.name}")
        val first = file.readText()
        helper.assertTrue(first.startsWith("Fake render thread has made no progress for 20.0 s"), "header: ${first.lineSequence().first()}")
        val stuck = first.substringAfter("\"Fake render thread\"").substringBefore("\n\n")
        helper.assertTrue(stuck.contains("WAITING") && stuck.contains("FakeRenderLoop.drawFrame"),
            "the stuck thread's state and stack are not in the dump:\n$stuck")
        val firstThread = first.lineSequence().first { it.startsWith("\"") }
        helper.assertTrue(firstThread.startsWith("\"Fake render thread\""), "the watched thread is not first: $firstThread")
        runTo(39)
        helper.assertTrue(file.readText() == first, "a second dump before 40 s")
        runTo(40)
        val second = file.readText()
        helper.assertTrue(files().size == 1, "the second dump went to a new file: ${files()}")
        helper.assertTrue(second.contains("dump 2 of 2") && second.contains("CPU time of Fake render thread since dump 1"),
            "the second dump or its CPU time is missing")
        runTo(300)
        helper.assertTrue(file.readText() == second && files().size == 1, "more than two dumps for one stall")
        // it recovers, then sticks again: a new stall, a new file
        watchdog.beat()
        runTo(301)
        runTo(321)
        helper.assertTrue(files().size == 2, "a new stall after the thread recovered did not get its own file: ${files()}")
    }

    /** A thread that keeps beating, even a beat only every 15 s, is never dumped. */
    fun quietWhileBeating(helper: GameTestHelper) = Rig().use(helper) {
        runTo(600, beatEvery = 15)
        helper.assertTrue(files().isEmpty(), "a dump of a thread that beat every 15 s: ${files()}")
    }

    /**
     * Time when the watchdog itself was not running (sleep, a stopped process) is not counted as a stall:
     * stuck 5 s before an hour asleep, the thread is dumped about 15 s after waking up, not at once.
     */
    fun skipsSuspension(helper: GameTestHelper) = Rig().use(helper) {
        runTo(5)
        now.addAndGet(3600 * SECOND) // the next check is the first one after waking up
        watchdog.check()
        helper.assertTrue(files().isEmpty(), "a dump right after waking up")
        val woke = now.get() / SECOND
        runTo(woke + 13)
        helper.assertTrue(files().isEmpty(), "the time asleep was counted as a stall")
        runTo(woke + 16)
        helper.assertTrue(files().size == 1, "a thread still stuck after waking up was not dumped: ${files()}")
    }

    /** A frame drawn after waking up, then a freeze: dumped 20 s after that frame, not an hour later. */
    fun beatAfterWaking(helper: GameTestHelper) = Rig().use(helper) {
        runTo(5)
        now.addAndGet(3600 * SECOND)
        watchdog.beat() // the first frame after waking comes before the watchdog's first check
        val frame = now.get() / SECOND
        watchdog.check()
        runTo(frame + 18)
        helper.assertTrue(files().isEmpty(), "a dump less than 20 s after the last frame")
        runTo(frame + 21)
        helper.assertTrue(files().size == 1, "no dump of a freeze that began after waking up: ${files()}")
    }

    /** Back-to-back garbage collections stop the watchdog too, but the game is frozen all that time: it counts. */
    fun gcPausesCount(helper: GameTestHelper) = Rig().use(helper) {
        runTo(5)
        repeat(4) { // 12 s pauses, 11 s of them collecting
            now.addAndGet(12 * SECOND)
            gc.addAndGet(11 * SECOND)
            watchdog.check()
            if (now.get() < 20 * SECOND) helper.assertTrue(files().isEmpty(), "a dump before 20 s")
        }
        helper.assertTrue(files().size == 1, "a game frozen by garbage collection for 53 s was not dumped: ${files()}")
    }
}
