package dev.efureev.sproutsquad.fixes

import net.minecraft.gametest.framework.GameTestHelper
import net.minecraft.gametest.framework.GameTestInfo
import net.minecraft.gametest.framework.GameTestListener
import net.minecraft.gametest.framework.GameTestRunner

/** Runs [cleanup] when the test is over, passed or failed. */
fun GameTestHelper.onFinish(cleanup: () -> Unit) = testInfo.addListener(object : GameTestListener {
    override fun testStructureLoaded(testInfo: GameTestInfo) {}
    override fun testPassed(testInfo: GameTestInfo, runner: GameTestRunner) = cleanup()
    override fun testFailed(testInfo: GameTestInfo, runner: GameTestRunner) = cleanup()
    override fun testAddedForRerun(original: GameTestInfo, copy: GameTestInfo, runner: GameTestRunner) {}
})
