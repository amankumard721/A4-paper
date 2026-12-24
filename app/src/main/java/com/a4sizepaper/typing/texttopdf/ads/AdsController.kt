package com.a4sizepaper.typing.texttopdf.ads

import android.app.Activity
import android.content.Context
import android.os.SystemClock
import com.google.android.gms.ads.AdError
import com.google.android.gms.ads.AdListener
import com.google.android.gms.ads.AdLoader
import com.google.android.gms.ads.AdRequest
import com.google.android.gms.ads.nativead.NativeAd
import com.google.android.gms.ads.FullScreenContentCallback
import com.google.android.gms.ads.LoadAdError
import com.google.android.gms.ads.appopen.AppOpenAd
import com.google.android.gms.ads.interstitial.InterstitialAd
import com.google.android.gms.ads.interstitial.InterstitialAdLoadCallback
import com.google.android.gms.ads.rewarded.RewardedAd
import com.google.android.gms.ads.rewarded.RewardedAdLoadCallback
import androidx.annotation.MainThread
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import com.a4sizepaper.typing.texttopdf.BuildConfig
import com.facebook.ads.AdSettings
import com.google.android.gms.ads.MobileAds
import com.google.android.ump.ConsentInformation
import com.google.android.ump.ConsentRequestParameters
import com.google.android.ump.FormError
import com.google.android.ump.UserMessagingPlatform
import kotlin.coroutines.resume
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first

/** No ad request until UMP permits it and all mediation adapters finish initialization. */
data class AdsUiState(
    val requestReady: Boolean = false,
    val privacyOptionsRequired: Boolean = false,
    val busy: Boolean = false,
    val error: String? = null,
    val generation: Long = 0,
    /** A rewarded ad is loaded and can be offered as a one-time unlock. */
    val rewardedReady: Boolean = false,
)

private const val PAUSES_PER_AD = 2
private const val AD_GAP = 5 * 60_000L

@MainThread
class AdsController(context: Context) {
    private val appContext = context.applicationContext
    private val consent = UserMessagingPlatform.getConsentInformation(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val gate = AdsRequestGate(BuildConfig.ADS_ENABLED)
    private val mutableState = MutableStateFlow(AdsUiState())
    val state: StateFlow<AdsUiState> = mutableState.asStateFlow()
    private var closed = false
    private var proSuppressed = false
    private val invalidationListeners = mutableSetOf<() -> Unit>()

    private val frequency = appContext.getSharedPreferences("interstitial_frequency", Context.MODE_PRIVATE)
    private var interstitial: InterstitialAd? = null
    private var loadedAt = 0L
    private var loadingGeneration: Long? = null
    private var showing = false
    private var interstitialRetryAt = 0L
    private var interstitialFailures = 0

    private var rewarded: RewardedAd? = null
    private var rewardedLoadedAt = 0L
    private var rewardedLoadingGeneration: Long? = null
    private var rewardedRetryAt = 0L

    /**
     * Loads one rewarded ad. Called when the paywall opens, so inventory is requested only when
     * somebody can actually use it.
     */
    fun preloadRewarded() {
        val generation = gate.generation
        val now = SystemClock.elapsedRealtime()
        if (!canRequest(generation) || showing || rewardedLoadingGeneration == generation ||
            now < rewardedRetryAt || BuildConfig.ADMOB_REWARDED_ID.isBlank()) return
        if (rewarded != null && now - rewardedLoadedAt < 45 * 60_000L) return
        rewarded = null
        rewardedLoadingGeneration = generation
        RewardedAd.load(
            appContext,
            BuildConfig.ADMOB_REWARDED_ID,
            AdRequest.Builder().build(),
            object : RewardedAdLoadCallback() {
                override fun onAdLoaded(ad: RewardedAd) {
                    if (rewardedLoadingGeneration != generation) return
                    rewardedLoadingGeneration = null
                    if (canRequest(generation)) {
                        rewarded = ad
                        rewardedLoadedAt = SystemClock.elapsedRealtime()
                    }
                    publish(state.value.busy, state.value.error)
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    android.util.Log.w("A4Ads", "Rewarded load failed domain=${error.domain} code=${error.code}")
                    if (rewardedLoadingGeneration != generation) return
                    rewardedLoadingGeneration = null
                    rewardedRetryAt = SystemClock.elapsedRealtime() + 60_000L
                    publish(state.value.busy, state.value.error)
                }
            },
        )
    }

    /** Runs [onFinished] once, after the ad closes; true only when Google reported the reward. */
    fun showRewarded(activity: Activity, onFinished: (Boolean) -> Unit) {
        val ad = rewarded
        if (ad == null || showing || !canRequest(gate.generation) ||
            SystemClock.elapsedRealtime() - rewardedLoadedAt >= 55 * 60_000L ||
            activity.isFinishing || activity.isDestroyed
        ) {
            rewarded = null
            publish(state.value.busy, state.value.error)
            onFinished(false)
            preloadRewarded()
            return
        }
        rewarded = null
        showing = true
        publish(state.value.busy, state.value.error)
        var earned = false
        fun finish() {
            if (!showing) return
            showing = false
            if (!closed && !activity.isDestroyed && !activity.isFinishing) onFinished(earned)
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                // Do not follow a rewarded video with an interstitial a moment later.
                frequency.edit().putLong("last_shown", System.currentTimeMillis()).apply()
            }

            override fun onAdDismissedFullScreenContent() = finish()
            override fun onAdFailedToShowFullScreenContent(error: AdError) = finish()
        }
        try {
            ad.show(activity) { earned = true }
        } catch (_: RuntimeException) {
            finish()
        }
    }

    internal data class NativeSlot(val ad: NativeAd? = null, val failed: Boolean = false)

    private val nativeSlot = MutableStateFlow(NativeSlot())
    internal val exitNative: StateFlow<NativeSlot> = nativeSlot.asStateFlow()
    private var nativeLoading = false
    private var nativeSeen = false
    private var nativeLoadedAt = 0L
    private var nativeRetryAt = 0L

    /** Asked for only when the exit question is on screen. An ad that came too late is kept for the next time. */
    internal fun loadExitNative() {
        val generation = gate.generation
        val now = SystemClock.elapsedRealtime()
        if (nativeSlot.value.ad != null && now - nativeLoadedAt > 55 * 60_000L) clearNative()
        if (nativeSlot.value.ad != null || nativeLoading) return
        if (!canRequest(generation) || BuildConfig.ADMOB_NATIVE_ID.isBlank() || now < nativeRetryAt) {
            nativeSlot.value = NativeSlot(failed = true)
            return
        }
        nativeSlot.value = NativeSlot()
        nativeLoading = true
        AdLoader.Builder(appContext, BuildConfig.ADMOB_NATIVE_ID)
            .forNativeAd { ad ->
                nativeLoading = false
                if (closed || !canRequest(generation)) return@forNativeAd ad.destroy()
                nativeSeen = false
                nativeLoadedAt = SystemClock.elapsedRealtime()
                nativeSlot.value = NativeSlot(ad)
            }
            .withAdListener(object : AdListener() {
                override fun onAdImpression() {
                    nativeSeen = true
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    android.util.Log.w("A4Ads", "Native load failed domain=${error.domain} code=${error.code}")
                    nativeLoading = false
                    nativeRetryAt = SystemClock.elapsedRealtime() + 5 * 60_000L
                    nativeSlot.value = NativeSlot(failed = true)
                }
            })
            .build()
            .loadAd(AdRequest.Builder().build())
    }

    internal fun releaseExitNative() {
        if (nativeSeen) clearNative()
    }

    private fun clearNative() {
        nativeSeen = false
        val old = nativeSlot.value.ad
        nativeSlot.value = NativeSlot()
        old?.destroy()
    }

    private var appOpen: AppOpenAd? = null
    private var appOpenLoadedAt = 0L
    private var appOpenRetryAt = 0L
    private val appOpenLoading = MutableStateFlow(false)

    private fun appOpenAllowed(): Boolean {
        val now = System.currentTimeMillis()
        return !proSuppressed && BuildConfig.ADS_ENABLED && BuildConfig.ADMOB_APP_OPEN_ID.isNotBlank() && !showing &&
            now - frequency.getLong("last_app_open_shown", 0) !in 0 until 10 * 60_000L &&
            now - frequency.getLong("last_shown", 0) !in 0 until AD_GAP
    }

    private fun preloadAppOpen() {
        val generation = gate.generation
        val now = SystemClock.elapsedRealtime()
        if (!canRequest(generation) || appOpenLoading.value || now < appOpenRetryAt || !appOpenAllowed()) return
        if (appOpen != null && now - appOpenLoadedAt < 4 * 3600_000L) return
        appOpen = null
        appOpenLoading.value = true
        AppOpenAd.load(appContext, BuildConfig.ADMOB_APP_OPEN_ID, AdRequest.Builder().build(), object : AppOpenAd.AppOpenAdLoadCallback() {
            override fun onAdLoaded(ad: AppOpenAd) {
                if (canRequest(generation)) {
                    appOpen = ad
                    appOpenLoadedAt = SystemClock.elapsedRealtime()
                }
                appOpenLoading.value = false
            }

            override fun onAdFailedToLoad(error: LoadAdError) {
                android.util.Log.w("A4Ads", "App open load failed domain=${error.domain} code=${error.code}")
                appOpenRetryAt = SystemClock.elapsedRealtime() + 5 * 60_000L
                appOpenLoading.value = false
            }
        })
    }

    /**
     * For a file opened from another app: the ad covers the short wait before the file appears. Returns once the ad
     * is closed, or after [patience] when none came; a late ad is kept for the next return to the app.
     */
    suspend fun showWhileOpening(activity: Activity, patience: Long = 2_500L) {
        if (!appOpenAllowed()) return
        withTimeoutOrNull(patience) {
            state.first { it.requestReady }
            preloadAppOpen()
            appOpenLoading.first { !it }
        }
        suspendCancellableCoroutine { next -> showAppOpen(activity) { if (next.isActive) next.resume(Unit) } }
    }

    /** For coming back to the home screen after a while away. */
    fun showOnReturn(activity: Activity) = showAppOpen(activity) { }

    private fun showAppOpen(activity: Activity, onContinue: () -> Unit) {
        val ad = appOpen
        if (ad == null || !canRequest(gate.generation) || !appOpenAllowed() ||
            SystemClock.elapsedRealtime() - appOpenLoadedAt >= 4 * 3600_000L ||
            activity.isFinishing || activity.isDestroyed ||
            (activity as? LifecycleOwner)?.lifecycle?.currentState != Lifecycle.State.RESUMED
        ) {
            preloadAppOpen()
            onContinue()
            return
        }
        appOpen = null
        showing = true
        fun finish() {
            if (!showing) return
            showing = false
            onContinue()
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                val now = System.currentTimeMillis()
                frequency.edit().putLong("last_app_open_shown", now).putLong("last_shown", now).apply()
            }

            override fun onAdDismissedFullScreenContent() = finish()
            override fun onAdFailedToShowFullScreenContent(error: AdError) = finish()
        }
        try {
            ad.show(activity)
        } catch (_: RuntimeException) {
            finish()
        }
    }

    // First retry is fast (15s); subsequent: 30s → 60s → 120s → cap.
    private fun retryDelay(failures: Int): Long = when (failures) {
        1 -> 15_000L
        2 -> 30_000L
        3 -> 60_000L
        else -> 120_000L
    }

    /**
     * Loads the full-screen ad only when the next pause is allowed to show one. Asking at every start used up
     * requests on ads that nobody ever saw.
     */
    fun prepareInterstitial() {
        val sinceLast = System.currentTimeMillis() - frequency.getLong("last_shown", 0)
        if (frequency.getInt("completed", 0) + 1 >= PAUSES_PER_AD && sinceLast !in 0 until AD_GAP) preloadInterstitial()
    }

    private fun preloadInterstitial() {
        val generation = gate.generation
        if (SystemClock.elapsedRealtime() < interstitialRetryAt) return
        if (!canRequest(generation) || showing || loadingGeneration == generation ||
            BuildConfig.ADMOB_INTERSTITIAL_ID.isBlank()) return
        // Refresh proactively at 45 min so a fresh ad is always ready.
        if (interstitial != null && SystemClock.elapsedRealtime() - loadedAt < 45 * 60_000L) return
        interstitial = null
        loadingGeneration = generation
        InterstitialAd.load(
            appContext,
            BuildConfig.ADMOB_INTERSTITIAL_ID,
            AdRequest.Builder().build(),
            object : InterstitialAdLoadCallback() {
                override fun onAdLoaded(ad: InterstitialAd) {
                    android.util.Log.i("A4Ads", "Interstitial loaded source=${ad.responseInfo.mediationAdapterClassName}")
                    if (loadingGeneration != generation) return
                    loadingGeneration = null
                    interstitialFailures = 0
                    if (canRequest(generation)) {
                        interstitial = ad
                        loadedAt = SystemClock.elapsedRealtime()
                    }
                }

                override fun onAdFailedToLoad(error: LoadAdError) {
                    android.util.Log.w("A4Ads", "Interstitial load failed domain=${error.domain} code=${error.code}")
                    if (loadingGeneration != generation) return
                    loadingGeneration = null
                    if (canRequest(generation)) {
                        interstitialFailures = (interstitialFailures + 1).coerceAtMost(4)
                        // Tried again when the next file is opened, not on a timer in the background.
                        interstitialRetryAt = SystemClock.elapsedRealtime() +
                            if (error.code == AdRequest.ERROR_CODE_NO_FILL) 5 * 60_000L else retryDelay(interstitialFailures)
                    }
                }
            },
        )
    }

    /** Loaded while the welcome screens are read, so it can be there when they end. */
    fun prepareWelcome() = preloadInterstitial()

    /** Once, when the welcome screens are finished. Goes straight on when no ad is there. */
    fun afterWelcome(activity: Activity, onContinue: () -> Unit) = showAtTransition(activity, "welcome", 1, onContinue)

    fun afterSavedPdf(activity: Activity, onContinue: () -> Unit) =
        showAtTransition(activity, "completed", PAUSES_PER_AD, onContinue)

    private fun showAtTransition(
        activity: Activity,
        counter: String,
        threshold: Int,
        onContinue: () -> Unit,
    ) {
        if (showing) {
            onContinue()
            return
        }
        if (!canRequest(gate.generation) || BuildConfig.ADMOB_INTERSTITIAL_ID.isBlank()) {
            onContinue()
            return
        }
        val completed = (frequency.getInt(counter, 0) + 1).coerceAtMost(threshold)
        frequency.edit().putInt(counter, completed).apply()
        val now = System.currentTimeMillis()
        val ad = interstitial
        // A clock moved backwards must not block ads until the old time is reached again.
        val sinceLast = now - frequency.getLong("last_shown", 0)
        if (completed < threshold || sinceLast in 0 until AD_GAP ||
            ad == null || SystemClock.elapsedRealtime() - loadedAt >= 55 * 60_000L ||
            activity.isFinishing || activity.isDestroyed ||
            (activity as? LifecycleOwner)?.lifecycle?.currentState != Lifecycle.State.RESUMED
        ) {
            if (counter == "completed") prepareInterstitial()
            onContinue()
            return
        }

        interstitial = null
        showing = true
        fun finish() {
            if (!showing) return
            showing = false
            if (!closed && !activity.isDestroyed && !activity.isFinishing) {
                onContinue()
            }
        }
        ad.fullScreenContentCallback = object : FullScreenContentCallback() {
            override fun onAdShowedFullScreenContent() {
                frequency.edit().putInt("completed", 0).putLong("last_shown", now).apply()
                android.util.Log.i("A4Ads", "Interstitial shown")
            }

            override fun onAdDismissedFullScreenContent() = finish()
            override fun onAdFailedToShowFullScreenContent(error: AdError) = finish()
        }
        try {
            ad.show(activity)
        } catch (_: RuntimeException) {
            finish()
        }
    }

    /** Disables ad loading/display immediately when Pro is active, and re-enables cleanly if Pro ends. */
    fun setProActive(active: Boolean, activity: Activity? = null) {
        if (closed || proSuppressed == active) return
        proSuppressed = active
        gate.setProSuppressed(active)
        if (active) {
            clearLoadedAds()
            publish(busy = false, error = null)
        } else {
            publish(busy = state.value.busy, error = state.value.error)
            if (!gate.canRequest && activity != null && !activity.isDestroyed && !activity.isFinishing) {
                start(activity)
            }
        }
    }

    /** Call when the app opens, or explicitly to retry a failed consent request. */
    fun start(activity: Activity) {
        if (closed || !BuildConfig.ADS_ENABLED || proSuppressed || state.value.busy) return
        val token = beginConsent()
        scope.launch {
            if (!activity.awaitResumed() || closed || proSuppressed) return@launch
            // Consent from an earlier session is still valid while UMP refreshes, so ads do not
            // have to wait for that network round trip (Google's recommended start-up order).
            if (consent.canRequestAds()) launch { initializeEarly(token) }
            consent.requestConsentInfoUpdate(
                activity,
                ConsentRequestParameters.Builder().build(),
                {
                    scope.launch {
                        if (!activity.awaitResumed() || closed || proSuppressed || token != gate.generation)
                            return@launch
                        UserMessagingPlatform.loadAndShowConsentFormIfRequired(activity) { error ->
                            completeConsent(activity, token, error)
                        }
                    }
                },
                { error -> completeConsent(activity, token, error) },
            )
        }
    }

    private suspend fun initializeEarly(token: Long) {
        if (!gate.finishConsent(token, true)) return
        try {
            SharedAdsSdk.initialize(appContext)
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            return // completeConsent reports the failure once the consent refresh finishes.
        }
        if (closed || token != gate.generation || !consent.canRequestAds()) return
        gate.initialized()
        publish(busy = state.value.busy, error = state.value.error)
    }

    fun showPrivacyOptions(activity: Activity) {
        if (closed || state.value.busy || !state.value.privacyOptionsRequired) return
        val token = beginConsent()
        scope.launch {
            if (!activity.awaitResumed() || closed) return@launch
            UserMessagingPlatform.showPrivacyOptionsForm(activity) { error ->
                completeConsent(activity, token, error)
            }
        }
    }

    private var bottomBanner: BottomBanner? = null

    /** One banner serves the foot of every screen, so moving between screens does not ask for a new ad each time. */
    internal fun bottomBanner(activity: Activity, width: Int, orientation: Int): BottomBanner {
        bottomBanner?.takeIf { it.width == width && it.orientation == orientation && it.generation == gate.generation }?.let { return it }
        bottomBanner?.destroy()
        return BottomBanner(activity, this, gate.generation, width, orientation).also { bottomBanner = it }
    }

    private fun clearBanner() {
        bottomBanner?.destroy()
        bottomBanner = null
    }

    private fun clearLoadedAds() {
        clearBanner()
        clearNative()
        interstitialRetryAt = 0L
        interstitialFailures = 0
        interstitial = null
        loadingGeneration = null
        rewarded = null
        rewardedLoadingGeneration = null
        appOpen = null
        invalidationListeners.toList().forEach { it() }
    }

    private fun beginConsent(): Long {
        val token = gate.beginConsent()
        // Stop SDK auto-refresh before presenting privacy choices.
        clearLoadedAds()
        publish(busy = true, error = null)
        return token
    }

    private fun completeConsent(activity: Activity, token: Long, error: FormError?) {
        scope.launch {
            if (closed || activity.isDestroyed || activity.isFinishing) return@launch
            if (!gate.finishConsent(token, consent.canRequestAds())) return@launch
            val message =
                error?.let {
                    "Advertising privacy settings could not be updated. You can keep using the app and retry later."
                }
            if (!gate.canInitialize) clearLoadedAds()
            publish(busy = gate.canInitialize, error = message)
            if (!gate.canInitialize) return@launch
            if (!activity.awaitResumed() || closed || token != gate.generation) return@launch
            try {
                SharedAdsSdk.initialize(appContext)
                if (closed || token != gate.generation) return@launch
                gate.initialized()
                publish(busy = false, error = message)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                if (!closed && token == gate.generation) {
                    publish(
                        busy = false,
                        error = "Ads are unavailable. You can keep using the app.",
                    )
                }
            }
        }
    }

    private fun publish(busy: Boolean, error: String?) {
        mutableState.value =
            AdsUiState(
                requestReady = gate.canRequest,
                privacyOptionsRequired =
                    consent.privacyOptionsRequirementStatus ==
                        ConsentInformation.PrivacyOptionsRequirementStatus.REQUIRED,
                busy = busy,
                error = error,
                generation = gate.generation,
                rewardedReady = rewarded != null && gate.canRequest,
            )
    }

    internal fun canRequest(generation: Long): Boolean =
        gate.canRequest && generation == gate.generation && consent.canRequestAds()

    internal fun onInvalidated(listener: () -> Unit): () -> Unit {
        invalidationListeners.add(listener)
        return { invalidationListeners.remove(listener) }
    }

    fun close() {
        if (closed) return
        closed = true
        gate.close()
        clearBanner()
        clearNative()
        interstitial = null
        appOpen = null
        rewarded = null
        rewardedLoadingGeneration = null
        loadingGeneration = null
        invalidationListeners.toList().forEach { it() }
        invalidationListeners.clear()
        mutableState.value =
            state.value.copy(
                requestReady = false, busy = false, generation = gate.generation, rewardedReady = false,
            )
        scope.cancel()
    }
}

private suspend fun Activity.awaitResumed(): Boolean {
    if (isDestroyed || isFinishing) return false
    val owner = this as? LifecycleOwner ?: return false
    val state =
        owner.lifecycle.currentStateFlow.first {
            it == Lifecycle.State.DESTROYED || it.isAtLeast(Lifecycle.State.RESUMED)
        }
    return state != Lifecycle.State.DESTROYED && !isDestroyed && !isFinishing
}

/**
 * Process-wide initialization; no Activity is retained and recreated screens cannot initialize
 * twice.
 */
private object SharedAdsSdk {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var result: Deferred<Unit>? = null

    suspend fun initialize(context: Context) {
        val pending =
            synchronized(this) {
                result
                    ?: scope
                        .async {
                            // Conservative Meta setting; 0/0 delegates location determination to
                            // Meta.
                            // Not a substitute for UMP or dashboard Additional Consent
                            // configuration.
                            AdSettings.setDataProcessingOptions(arrayOf("LDU"), 0, 0)
                            suspendCancellableCoroutine<Unit> { continuation ->
                                MobileAds.initialize(context.applicationContext) {
                                    if (continuation.isActive) continuation.resume(Unit)
                                }
                            }
                        }
                        .also { result = it }
            }
        try {
            pending.await()
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            synchronized(this) { if (result === pending) result = null }
            throw failure
        }
    }
}
