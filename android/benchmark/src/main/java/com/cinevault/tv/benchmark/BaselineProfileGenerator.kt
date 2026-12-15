package com.cinevault.tv.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.Direction
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@LargeTest
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generateHomeAndDetailProfile() {
        rule.collect(
            packageName = "com.cinevault.tv",
            includeInStartupProfile = true
        ) {
            pressHome()
            startActivityAndWait()
            device.waitForIdle()

            // Exercise layout chooser if shown on first launch
            device.findObject(By.textContains("Android TV"))?.let {
                it.click()
                device.waitForIdle()
            }

            // Exercise D-pad / touch scrolling across Home rows
            val displayWidth = device.displayWidth
            val displayHeight = device.displayHeight
            device.swipe(
                displayWidth / 2,
                (displayHeight * 0.75f).toInt(),
                displayWidth / 2,
                (displayHeight * 0.25f).toInt(),
                20
            )
            device.waitForIdle()

            device.pressDPadDown()
            device.pressDPadRight()
            device.pressDPadRight()
            device.waitForIdle()

            // Exercise Home -> Details shared element transition and Back return
            val detailsButton = device.wait(Until.findObject(By.text("Details")), 3000)
            if (detailsButton != null) {
                detailsButton.click()
            } else {
                device.pressDPadCenter()
            }
            device.waitForIdle()

            device.findObject(By.scrollable(true))?.fling(Direction.DOWN)
            device.waitForIdle()

            device.pressBack()
            device.waitForIdle()
        }
    }
}
