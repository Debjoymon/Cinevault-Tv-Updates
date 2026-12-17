package com.cinevault.tv.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.StartupTimingMetric
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@LargeTest
class ScrollAndDetailMacrobenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

    @Test
    fun startupColdNone() = measureColdStartup(CompilationMode.None())

    @Test
    fun startupColdBaselineProfile() = measureColdStartup(
        CompilationMode.Partial(BaselineProfileMode.Require)
    )

    private fun measureColdStartup(compilationMode: CompilationMode) = benchmarkRule.measureRepeated(
        packageName = "com.cinevault.tv",
        metrics = listOf(StartupTimingMetric()),
        compilationMode = compilationMode,
        startupMode = StartupMode.COLD,
        iterations = 5
    ) {
        pressHome()
        startActivityAndWait()
    }

    @Test
    fun scrollHomeAndOpenDetail() = benchmarkRule.measureRepeated(
        packageName = "com.cinevault.tv",
        metrics = listOf(FrameTimingMetric()),
        compilationMode = CompilationMode.Partial(BaselineProfileMode.Require),
        startupMode = StartupMode.WARM,
        iterations = 5,
        setupBlock = {
            pressHome()
            startActivityAndWait()
            device.findObject(By.textContains("Android TV"))?.click()
            device.waitForIdle()
        }
    ) {
        repeat(6) {
            device.pressDPadRight()
        }
        device.waitForIdle()

        device.pressDPadDown()
        device.waitForIdle()

        repeat(4) {
            device.pressDPadRight()
        }
        device.waitForIdle()

        device.pressDPadCenter()
        device.waitForIdle()

        device.pressBack()
        device.waitForIdle()
    }
}
