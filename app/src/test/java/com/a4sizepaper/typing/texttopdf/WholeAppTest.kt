package com.a4sizepaper.typing.texttopdf

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File

/** Starts the real app from its launcher screen and walks through the main sections. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w390dp-h844dp-xhdpi")
class WholeAppTest {
    // On a phone Android starts these before the app; the test runner does not.
    @get:Rule(order = 0) val startup = object : org.junit.rules.ExternalResource() {
        override fun before() {
            val app = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.app.Application>()
            runCatching { androidx.work.WorkManager.initialize(app, androidx.work.Configuration.Builder().build()) }
        }
    }
    @get:Rule(order = 1) val rule = createAndroidComposeRule<MainActivity>()

    private fun picture(name: String) {
        rule.waitForIdle()
        val view = rule.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        rule.runOnUiThread { view.draw(Canvas(bitmap)) }
        val out = File("build/screens/app-$name.png").apply { parentFile!!.mkdirs() }
        out.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    @Test fun firstRunToSettingsAndWriting() {
        rule.mainClock.autoAdvance = true
        rule.waitUntil(20_000) { runCatching { rule.onNodeWithText("Get started").assertExists() }.isSuccess }
        rule.onNodeWithText("Get started").performClick()
        rule.waitUntil(20_000) { runCatching { rule.onNodeWithText("Search your files").assertExists() }.isSuccess }
        picture("home")
        rule.onNodeWithContentDescription("Settings").performClick()
        picture("settings")
        rule.onNodeWithText("Page setup").performClick()
        rule.waitForIdle()
        rule.onNodeWithText("Cancel").performClick()
        rule.runOnUiThread { rule.activity.onBackPressedDispatcher.onBackPressed() }
        rule.waitUntil(10_000) { runCatching { rule.onNodeWithText("Search your files").assertExists() }.isSuccess }
        rule.onNodeWithText("Write your first line").performClick()
        rule.waitUntil(20_000) { runCatching { rule.onNodeWithContentDescription("Save and close").assertExists() }.isSuccess }
        picture("editor")
    }
}
