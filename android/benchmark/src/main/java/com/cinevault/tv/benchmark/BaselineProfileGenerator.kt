package com.cinevault.tv.benchmark

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.LargeTest
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@LargeTest
class BaselineProfileGenerator {

    @get:Rule
    val rule = BaselineProfileRule()

    private fun dismissLayoutChooserIfShown(device: UiDevice) {
        device.findObject(By.textContains("Android TV"))?.let {
            it.click()
            device.waitForIdle()
        }
    }

    @Test
    fun generateStartupProfile() {
        rule.collect(
            packageName = "com.cinevault.tv",
            includeInStartupProfile = true
        ) {
            pressHome()
            startActivityAndWait()
            device.waitForIdle()
            dismissLayoutChooserIfShown(device)
        }
    }

    @Test
    fun generateBaselineProfile() {
        rule.collect(
            packageName = "com.cinevault.tv",
            includeInStartupProfile = false
        ) {
            pressHome()
            startActivityAndWait()
            device.waitForIdle()
            dismissLayoutChooserIfShown(device)

            repeat(5) {
                device.pressDPadRight()
            }
            device.waitForIdle()

            repeat(2) {
                device.pressDPadDown()
            }
            device.waitForIdle()

            repeat(3) {
                device.pressDPadRight()
            }
            device.waitForIdle()

            device.pressDPadCenter()
            device.waitForIdle()

            repeat(3) {
                device.pressDPadDown()
            }
            device.waitForIdle()

            device.pressBack()
            device.waitForIdle()
        }
    }
}
