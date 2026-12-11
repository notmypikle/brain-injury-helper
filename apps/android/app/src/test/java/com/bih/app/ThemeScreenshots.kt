package com.bih.app

import android.graphics.Bitmap
import android.view.View
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.io.File
import java.io.FileOutputStream

/** Phone-sized shots of the five screens the owner asked to compare.
 *  Compose's captureToImage never finishes drawing under Robolectric here,
 *  so the window is measured and drawn onto a bitmap directly. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h914dp")
class ThemeScreenshots {

    @get:Rule
    val compose = createAndroidComposeRule<MainActivity>()

    @Test
    fun captureMainScreens() {
        val dir = File(System.getenv("BIH_SCREENSHOTS") ?: "build/screenshots")
        dir.mkdirs()
        compose.waitForIdle()
        save(dir, "chat")
        compose.onNodeWithContentDescription("More options").performClick()
        compose.waitForIdle()
        save(dir, "chat_menu")
        compose.activity.onBackPressedDispatcher.onBackPressed()
        compose.waitForIdle()
        open("Today")
        save(dir, "home")
        open("Routines")
        save(dir, "routines")
        open("Forms")
        save(dir, "paperwork")
        open("Settings")
        save(dir, "settings")
    }

    private fun open(label: String) {
        compose.onNode(hasText(label) and isSelectable()).performClick()
        compose.waitForIdle()
    }

    private fun save(dir: File, name: String) {
        val view = compose.activity.window.decorView
        val width = if (view.width > 0) view.width else 1080
        val height = if (view.height > 0) view.height else 2400
        val widthSpec = View.MeasureSpec.makeMeasureSpec(width, View.MeasureSpec.EXACTLY)
        val heightSpec = View.MeasureSpec.makeMeasureSpec(height, View.MeasureSpec.EXACTLY)
        view.measure(widthSpec, heightSpec)
        view.layout(0, 0, width, height)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        FileOutputStream(File(dir, "$name.png")).use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
        }
    }
}
