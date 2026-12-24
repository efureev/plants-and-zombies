package dev.efureev.sproutsquad.fixes

import net.minecraft.core.BlockPos
import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.world.level.ChunkPos
import java.util.concurrent.locks.LockSupport

private const val LONGEST_WAIT_NANOS = 30_000_000_000L

/**
 * Waits until the light of every block placed or removed so far in the test's structure is worked out. A thread of its own
 * does that, and it knows no ticks: the test server runs a tick in about a millisecond, so that with the other threads busy
 * even two hundred ticks may pass before a lamp gives light. Call this before a test reads light or asks a spawn rule.
 */
fun GameTestHelper.finishLight() {
    val engine = level.chunkSource.lightEngine
    val box = bounds
    val from = ChunkPos.containing(BlockPos.containing(box.minX, box.minY, box.minZ))
    val to = ChunkPos.containing(BlockPos.containing(box.maxX, box.maxY, box.maxZ))
    val pending = ChunkPos.rangeClosed(from, to).toList().map { engine.waitForPendingTasks(it.x, it.z) }
    val end = System.nanoTime() + LONGEST_WAIT_NANOS
    while (!pending.all { it.isDone }) {
        check(System.nanoTime() < end) { "the light engine does not finish" }
        engine.tryScheduleUpdate() // the server does this once a tick
        LockSupport.parkNanos(50_000)
    }
}
