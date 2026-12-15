package com.cinevault.tv.benchmark

import androidx.benchmark.macro.BaselineProfileMode
import androidx.benchmark.macro.CompilationMode
import androidx.benchmark.macro.FrameTimingMetric
import androidx.benchmark.macro.StartupMode
import androidx.benchmark.macro.junit4.MacrobenchmarkRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@LargeTest
class ScrollAndDetailMacrobenchmark {

    @get:Rule
    val benchmarkRule = MacrobenchmarkRule()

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
        val w = device.displayWidth
        val h = device.displayHeight

        device.swipe(w / 2, (h * 0.75f).toInt(), w / 2, (h * 0.25f).toInt(), 18)
        device.waitForIdle()

        repeat(4) {
            device.pressDPadRight()
        }
        device.waitForIdle()

        val details = device.wait(Until.findObject(By.text("Details")), 2000)
        if (details != null) {
            details.click()
        } else {
            device.pressDPadCenter()
        }
        device.waitForIdle()

        device.pressBack()
        device.waitForIdle()
    }
}
