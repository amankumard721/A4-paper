package com.a4sizepaper.typing.texttopdf.ads

import android.content.Context
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.text.TextUtils
import android.view.Gravity
import android.view.View
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.a4sizepaper.typing.texttopdf.ui.AppTheme
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.nativead.NativeAdView

/** One small native ad. Its place is held from the start, so the buttons below never move under a thumb. */
@Composable
fun ExitNativeAd(controller: AdsController) {
    val slot by controller.exitNative.collectAsStateWithLifecycle()
    val state by controller.state.collectAsStateWithLifecycle()
    LaunchedEffect(state.requestReady) { if (state.requestReady) controller.loadExitNative() }
    DisposableEffect(controller) { onDispose { controller.releaseExitNative() } }
    if (!state.requestReady || slot.failed) return
    val c = AppTheme.colors
    Box(Modifier.fillMaxWidth().height(116.dp).clip(RoundedCornerShape(16.dp)).background(c.cardFooter)) {
        slot.ad?.let { ad ->
            AndroidView(
                factory = { nativeCard(it, ad, c.ink.toArgb(), c.muted.toArgb(), c.accent.toArgb(), c.onAccent.toArgb()) },
                onRelease = { it.destroy() },
                modifier = Modifier.fillMaxWidth().height(116.dp),
            )
        }
    }
}

private fun nativeCard(context: Context, ad: NativeAd, ink: Int, muted: Int, accent: Int, onAccent: Int): NativeAdView {
    val density = context.resources.displayMetrics.density
    fun px(dp: Int) = (dp * density).toInt()
    fun label(value: String?, size: Float, color: Int, bold: Boolean = false) = TextView(context).apply {
        text = value
        textSize = size
        setTextColor(color)
        maxLines = 1
        ellipsize = TextUtils.TruncateAt.END
        if (bold) typeface = Typeface.DEFAULT_BOLD
        visibility = if (value.isNullOrBlank()) View.GONE else View.VISIBLE
    }
    fun pill(color: Int, radius: Int) = GradientDrawable().apply { setColor(color); cornerRadius = px(radius).toFloat() }
    val icon = ImageView(context).apply {
        setImageDrawable(ad.icon?.drawable)
        visibility = if (ad.icon?.drawable == null) View.GONE else View.VISIBLE
    }
    val headline = label(ad.headline, 14f, ink, bold = true)
    val body = label(ad.body, 12f, muted)
    val action = label(ad.callToAction, 13f, onAccent, bold = true).apply {
        gravity = Gravity.CENTER
        background = pill(accent, 12)
    }
    val words = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        addView(LinearLayout(context).apply {
            gravity = Gravity.CENTER_VERTICAL
            addView(label("Ad", 10f, 0xFF3D2600.toInt(), bold = true).apply {
                background = pill(0xFFFFCB57.toInt(), 4)
                setPadding(px(5), px(1), px(5), px(1))
            })
            addView(headline, LinearLayout.LayoutParams(0, -2, 1f).apply { marginStart = px(6); marginEnd = px(18) })
        })
        addView(body, LinearLayout.LayoutParams(-1, -2).apply { topMargin = px(3) })
    }
    return NativeAdView(context).apply {
        addView(LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(px(12), px(12), px(12), px(12))
            addView(LinearLayout(context).apply {
                gravity = Gravity.CENTER_VERTICAL
                addView(icon, LinearLayout.LayoutParams(px(42), px(42)).apply { marginEnd = px(10) })
                addView(words, LinearLayout.LayoutParams(0, -2, 1f))
            }, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(action, LinearLayout.LayoutParams(-1, px(40)).apply { topMargin = px(8) })
        })
        iconView = icon
        headlineView = headline
        bodyView = body
        callToActionView = action
        setNativeAd(ad)
    }
}
