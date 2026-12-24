package com.a4sizepaper.typing.texttopdf.scannerpdf.screens

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import androidx.compose.ui.geometry.Offset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(application = Application::class, sdk = [35])
class ScanCropTest {
    private val tilted = listOf(Offset(.2f, .1f), Offset(.9f, .2f), Offset(.8f, .9f), Offset(.1f, .75f))

    @Test fun aTiltedSheetComesOutStraightAndWithoutTheTable() {
        val photo = Bitmap.createBitmap(1000, 1000, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.BLACK) }
        Canvas(photo).drawPath(Path().apply {
            tilted.forEachIndexed { i, p -> if (i == 0) moveTo(p.x * 1000, p.y * 1000) else lineTo(p.x * 1000, p.y * 1000) }
            close()
        }, Paint().apply { color = Color.WHITE })
        val sheet = cutSheet(photo, tilted)
        for (x in listOf(8, sheet.width / 2, sheet.width - 9)) for (y in listOf(8, sheet.height / 2, sheet.height - 9))
            assertEquals("$x,$y", Color.WHITE, sheet.getPixel(x, y))
        assertSame(photo, cutSheet(photo, WHOLE_PHOTO))
    }

    @Test fun cornersFollowTheTurnedPhoto() {
        var turned = tilted
        repeat(4) { turned = turnCorners(turned); assertTrue(isSheet(turned)) }
        tilted.zip(turned).forEach { (a, b) -> assertTrue((a - b).getDistance() < .001f) }
    }

    @Test fun crossedOrTinySheetsAreRefused() {
        assertTrue(isSheet(WHOLE_PHOTO))
        assertFalse(isSheet(listOf(tilted[1], tilted[0], tilted[2], tilted[3])))
        assertFalse(isSheet(insetCorners(.49f)))
    }

    @Test fun aSignatureStaysOnItsSpotOfThePaper() {
        val moved = keepStrokes(listOf(listOf(.5f to .5f)), WHOLE_PHOTO, listOf(Offset(.5f, 0f), Offset(1f, 0f), Offset(1f, 1f), Offset(.5f, 1f)))
        assertEquals(0f, moved[0][0].first, .001f)
        assertEquals(.5f, moved[0][0].second, .001f)
        val there = keepStrokes(listOf(listOf(.3f to .7f)), WHOLE_PHOTO, tilted)
        val back = keepStrokes(there, tilted, WHOLE_PHOTO)
        assertEquals(.3f, back[0][0].first, .001f)
        assertEquals(.7f, back[0][0].second, .001f)
    }
}
