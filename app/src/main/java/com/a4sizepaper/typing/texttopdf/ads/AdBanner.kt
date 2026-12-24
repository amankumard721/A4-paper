package com.a4sizepaper.typing.texttopdf.ads

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.view.View
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import com.a4sizepaper.typing.texttopdf.ui.AppTheme
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.a4sizepaper.typing.texttopdf.BuildConfig
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.AdSize
import com.google.android.gms.ads.AdView
import com.google.android.gms.ads.LoadAdError

/** Banner slot. Inline mode is bounded to a compact creative within scrolling content. */
@Composable
fun AdBanner(controller: AdsController, modifier: Modifier = Modifier, language: String = "en", inline: Boolean = false, visible: Boolean = true, inlineMaxHeight: Int = 50) {
    if (!inline) return BottomAdBanner(controller, modifier, visible)
    val palette = AppTheme.colors
    val state by controller.state.collectAsStateWithLifecycle()
    if (!state.requestReady) return
    val context = LocalContext.current
    val activity = remember(context) { context.adsActivity() } ?: return
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val orientation = LocalConfiguration.current.orientation
    var placementVisible by remember(activity) { mutableStateOf(false) }
    val visibilityModifier = if (visible) Modifier else Modifier.height(0.dp).clipToBounds().clearAndSetSemantics {}
    BoxWithConstraints(visibilityModifier.then(modifier).fillMaxWidth().onGloballyPositioned { coordinates ->
        val bounds = coordinates.boundsInWindow()
        val window = android.graphics.Rect()
        val hasWindow = activity.window.decorView.getWindowVisibleDisplayFrame(window).let { !window.isEmpty }
        placementVisible = coordinates.isAttached && hasWindow &&
            bounds.width > 0 && bounds.height > 0 &&
            bounds.bottom > window.top && bounds.top < window.bottom &&
            bounds.right > window.left && bounds.left < window.right
    }) {
        // Keep the SDK creative inside rounded card corners without clipping it.
        val width = maxWidth.value.toInt() - if (inline) 24 else 0
        if (width < 120) return@BoxWithConstraints
        var retryAttempt by remember(width, orientation, state.generation, activity, inline) { mutableIntStateOf(0) }
        key(width, orientation, state.generation, activity, inline, retryAttempt) {
            var failed by remember { mutableStateOf(false) }
            var noFill by remember { mutableStateOf(false) }
            val session = remember {
                val view = AdView(activity)
                view.adUnitId = BuildConfig.ADMOB_BANNER_ID
                view.setAdSize(
                    if (inline) AdSize.getInlineAdaptiveBannerAdSize(width, inlineMaxHeight)
                    else AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(activity, width)
                )
                view.adListener =
                    object : AdListener() {
                        override fun onAdFailedToLoad(error: LoadAdError) {
                            android.util.Log.w("A4Ads", "Banner load failed domain=${error.domain} code=${error.code}")
                            // A failed refresh leaves the ad that is already there.
                            if (view.responseInfo?.loadedAdapterResponseInfo != null) return
                            noFill = error.code == AdRequest.ERROR_CODE_NO_FILL
                            failed = true
                        }

                        override fun onAdLoaded() {
                            android.util.Log.i("A4Ads", "Banner loaded source=${view.responseInfo?.mediationAdapterClassName}")
                            failed = false
                        }

                        override fun onAdImpression() {
                            android.util.Log.i("A4Ads", "Banner impression")
                        }
                    }
                BannerSession(view, controller, state.generation)
            }
            val active = visible && placementVisible
            var settled by remember(session) { mutableStateOf(session.hasRequested) }
            LaunchedEffect(session, active) {
                if (active && !settled) {
                    kotlinx.coroutines.delay(150L)
                    settled = true
                }
            }
            val canResume = active && settled
            DisposableEffect(session, lifecycle, canResume) {
                val unregister = controller.onInvalidated { session.destroy() }
                val observer = LifecycleEventObserver { _, event ->
                    when (event) {
                        Lifecycle.Event.ON_RESUME -> if (canResume) session.resume() else session.pause()
                        Lifecycle.Event.ON_PAUSE,
                        Lifecycle.Event.ON_STOP -> session.pause()
                        Lifecycle.Event.ON_DESTROY -> session.destroy()
                        else -> Unit
                    }
                }
                lifecycle.addObserver(observer)
                if (canResume && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) session.resume()
                else session.pause()
                onDispose {
                    unregister()
                    lifecycle.removeObserver(observer)
                    session.pause()
                }
            }
            DisposableEffect(session) {
                onDispose { session.destroy() }
            }
            LaunchedEffect(failed) {
                if (!failed) return@LaunchedEffect
                session.destroy()
                // Network errors back off 15s -> 30s -> 60s -> 120s. An empty auction is not an
                // error: asking again quickly only lowers the match rate, so wait five minutes.
                lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                    kotlinx.coroutines.delay(if (noFill) 5 * 60_000L else 15_000L * (1L shl retryAttempt.coerceAtMost(3)))
                    if (controller.canRequest(state.generation)) retryAttempt++
                    kotlinx.coroutines.awaitCancellation()
                }
            }
            if (!failed) {
                Surface(
                    modifier = Modifier.padding(bottom = if (inline) 0.dp else 12.dp).drawWithContent {
                        drawContent()
                        if (inline) drawRoundRect(palette.adBorder, cornerRadius = CornerRadius(16.dp.toPx()), style = Stroke(1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))))
                    },
                    shape = RoundedCornerShape(if (inline) 16.dp else 0.dp),
                    color = palette.surface,
                ) {
                    Column(
                        Modifier.fillMaxWidth().padding(horizontal = if (inline) 12.dp else 0.dp, vertical = if (inline) 4.dp else 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text =
                                if (BuildConfig.ADS_DEMO_MODE) {
                                    if (language == "hi") "टेस्ट विज्ञापन" else "Test advertisement"
                                } else if (language == "hi") "विज्ञापन" else "Advertisement",
                            style = MaterialTheme.typography.labelSmall,
                            color = palette.muted,
                            modifier = Modifier.padding(bottom = 4.dp),
                        )
                        AndroidView(
                            factory = { session.view },
                            modifier =
                                Modifier.width(width.dp).then(
                                    if (inline) Modifier.heightIn(min = 50.dp).wrapContentHeight()
                                    else Modifier.height((session.view.adSize?.height ?: 50).dp)
                                ),
                        )
                    }
                }
            }
            // A failed slot stays collapsed until its delayed recovery request.
        }
    }
}

/** Full width at the foot of a screen. Plain until the ad is there, and gone when there is none. */
@Composable
private fun BottomAdBanner(controller: AdsController, modifier: Modifier, visible: Boolean) {
    val state by controller.state.collectAsStateWithLifecycle()
    if (!state.requestReady) return
    val context = LocalContext.current
    val activity = remember(context) { context.adsActivity() } ?: return
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val orientation = LocalConfiguration.current.orientation
    BoxWithConstraints(modifier.fillMaxWidth().then(if (visible) Modifier else Modifier.height(0.dp).clipToBounds().clearAndSetSemantics {})) {
        val width = maxWidth.value.toInt()
        if (width < 120) return@BoxWithConstraints
        val banner = remember(width, orientation, state.generation) { controller.bottomBanner(activity, width, orientation) }
        val owner = remember(banner) { Any() }
        DisposableEffect(banner, lifecycle, visible) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME && visible) banner.resume(owner)
                else if (event == Lifecycle.Event.ON_PAUSE) banner.pause(owner)
            }
            lifecycle.addObserver(observer)
            if (visible && lifecycle.currentState.isAtLeast(Lifecycle.State.RESUMED)) banner.resume(owner) else banner.pause(owner)
            onDispose {
                lifecycle.removeObserver(observer)
                banner.pause(owner)
            }
        }
        LaunchedEffect(banner, visible, banner.failures) {
            if (!visible || banner.failures == 0) return@LaunchedEffect
            lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                kotlinx.coroutines.delay((banner.retryAt - android.os.SystemClock.elapsedRealtime()).coerceAtLeast(0L))
                banner.request()
                kotlinx.coroutines.awaitCancellation()
            }
        }
        // A sliver of space keeps thumbs aiming at the buttons above off the ad.
        val shown = banner.failures == 0
        AndroidView(
            factory = { android.widget.FrameLayout(it) },
            update = { banner.attachTo(it) },
            onRelease = { it.removeAllViews() },
            modifier = Modifier.padding(top = if (shown) 6.dp else 0.dp).fillMaxWidth()
                .height(if (shown) banner.height.dp else 0.dp).clipToBounds(),
        )
    }
}

/** The shared bottom banner. It outlives the screens that show it; [AdsController] destroys it. */
internal class BottomBanner(
    activity: Activity, private val controller: AdsController, val generation: Long, val width: Int, val orientation: Int,
) {
    private val view = AdView(activity)
    private var requested = false
    private var loaded = false
    private var destroyed = false
    private var owner: Any? = null
    val height: Int
    var retryAt = 0L
        private set

    /** Failed requests in a row; zero while waiting for the first answer and once an ad is there. */
    var failures by mutableIntStateOf(0)
        private set

    init {
        val size = AdSize.getCurrentOrientationAnchoredAdaptiveBannerAdSize(activity, width)
        height = size.height.takeIf { it > 0 } ?: 50
        view.adUnitId = BuildConfig.ADMOB_BANNER_ID
        view.setAdSize(size)
        view.adListener = object : AdListener() {
            override fun onAdLoaded() {
                android.util.Log.i("A4Ads", "Banner loaded source=${view.responseInfo?.mediationAdapterClassName}")
                loaded = true
                failures = 0
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                android.util.Log.w("A4Ads", "Banner load failed domain=${error.domain} code=${error.code}")
                if (loaded) return // A failed refresh leaves the ad that is already there.
                // An empty auction is not an error: asking again soon only lowers the match rate.
                val wait = if (error.code == AdRequest.ERROR_CODE_NO_FILL) 5 * 60_000L else 15_000L * (1L shl failures.coerceAtMost(3))
                retryAt = android.os.SystemClock.elapsedRealtime() + wait
                failures++
            }
        }
    }

    fun attachTo(frame: android.widget.FrameLayout) {
        if (destroyed || view.parent === frame) return
        (view.parent as? android.view.ViewGroup)?.removeView(view)
        frame.addView(view, android.widget.FrameLayout.LayoutParams(-1, -2, android.view.Gravity.CENTER))
    }

    fun resume(by: Any) {
        if (destroyed) return
        owner = by
        view.resume()
        if (!requested) request()
    }

    fun pause(by: Any) {
        if (!destroyed && (owner === by || owner == null)) view.pause()
    }

    fun request() {
        if (destroyed || loaded || !controller.canRequest(generation) || android.os.SystemClock.elapsedRealtime() < retryAt) return
        requested = true
        view.loadAd(AdRequest.Builder().build())
    }

    fun destroy() {
        if (destroyed) return
        destroyed = true
        view.adListener = object : AdListener() {}
        (view.parent as? android.view.ViewGroup)?.removeView(view)
        view.destroy()
    }
}

/** One request per view lifetime; never resume or request after consent invalidation/disposal. */
private class BannerSession(
    val view: AdView,
    private val controller: AdsController,
    private val generation: Long,
) {
    private var requested = false
    private var destroyed = false
    val hasRequested: Boolean get() = requested

    fun resume() {
        if (destroyed || !controller.canRequest(generation)) return
        view.resume()
        if (!requested) {
            requested = true
            view.loadAd(AdRequest.Builder().build())
        }
    }

    fun pause() {
        if (!destroyed) view.pause()
    }

    fun destroy() {
        if (destroyed) return
        destroyed = true
        view.visibility = View.GONE
        view.adListener = object : AdListener() {}
        view.destroy()
    }
}

private fun Context.adsActivity(): Activity? {
    var current: Context = this
    val visited = mutableSetOf<Context>()
    while (visited.add(current)) {
        if (current is Activity) return current
        current = (current as? ContextWrapper)?.baseContext ?: return null
    }
    return null
}
