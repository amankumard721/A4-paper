package com.a4sizepaper.typing.texttopdf.billing

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.annotation.MainThread
import com.a4sizepaper.typing.texttopdf.BuildConfig
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.PurchasesUpdatedListener
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

data class BillingUiState(
    val hasPlayEntitlement: Boolean = false,
    val debugOverride: Boolean = false,
    val activeProductId: String? = null,
    val autoRenewing: Boolean = false,
    val plans: List<ProPlanOption> = emptyList(),
    val loadingPlans: Boolean = false,
    val purchasing: Boolean = false,
    val restoring: Boolean = false,
    val billingAvailable: Boolean = true,
    val statusMessage: String? = null,
    val statusIsError: Boolean = false,
) {
    val isPro: Boolean
        get() = hasPlayEntitlement || (BuildConfig.DEBUG && debugOverride)
}

@MainThread
class BillingController(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var closed = false
    private var started = false
    private var connecting = false
    private val pendingConnectContinuations = mutableListOf<(Boolean) -> Unit>()
    private val productDetailsById = mutableMapOf<String, ProductDetails>()
    private val acknowledgments = PurchaseAcknowledgments()
    private var connectionAttempt = 0L
    private var purchaseFlowLaunched = false
    private var purchaseWatchdog: Job? = null
    private var recentGrantAt = -GRANT_GRACE_MS
    private var retryPurchaseQuery: Job? = null
    private val initialEntitlement = verifiedCache()
    private var hasVerifiedCache = initialEntitlement.active

    private val mutableState =
        MutableStateFlow(
            BillingUiState(
                hasPlayEntitlement = initialEntitlement.active,
                debugOverride = BuildConfig.DEBUG && prefs.getBoolean(KEY_DEBUG_PRO, false),
                activeProductId = initialEntitlement.productId,
                autoRenewing = initialEntitlement.autoRenewing,
            )
        )
    val state: StateFlow<BillingUiState> = mutableState.asStateFlow()

    private val purchasesUpdatedListener = PurchasesUpdatedListener { result, purchases ->
        if (closed) return@PurchasesUpdatedListener
        resetPurchaseFlow()
        when (result.responseCode) {
            BillingClient.BillingResponseCode.OK -> {
                val list = purchases.orEmpty().filter(PlayPurchaseVerification::isVerified)
                val hasPending = list.any { it.purchaseState == Purchase.PurchaseState.PENDING }
                val summary = ProCatalog.evaluatePurchases(list.map(Purchase::toSnapshot))
                list
                    .filter {
                        it.purchaseState == Purchase.PurchaseState.PURCHASED &&
                            it.products.any { id -> id in ProProducts.knownProductIds }
                    }
                    .forEach(::acknowledgeIfNeeded)
                if (summary.active) {
                    recentGrantAt = android.os.SystemClock.elapsedRealtime()
                    persistPlayEntitlement(list, summary)
                    mutableState.value =
                        mutableState.value.copy(
                            hasPlayEntitlement = true,
                            activeProductId = summary.productId,
                            autoRenewing = summary.autoRenewing,
                            purchasing = false,
                            statusMessage = null,
                            statusIsError = false,
                        )
                } else if (hasPending) {
                    mutableState.value =
                        mutableState.value.copy(
                            purchasing = false,
                            statusMessage = MSG_PENDING,
                            statusIsError = false,
                        )
                } else if (!purchases.isNullOrEmpty()) {
                    // Play reports a purchase we could not verify. Never leave a paying user silent.
                    Log.w(TAG, "Play returned a purchase that failed verification")
                    mutableState.value =
                        mutableState.value.copy(
                            purchasing = false,
                            statusMessage = MSG_UNVERIFIED,
                            statusIsError = true,
                        )
                } else {
                    mutableState.value = mutableState.value.copy(purchasing = false)
                }
            }
            BillingClient.BillingResponseCode.USER_CANCELED -> {
                mutableState.value = mutableState.value.copy(purchasing = false, statusMessage = null)
            }
            BillingClient.BillingResponseCode.ITEM_ALREADY_OWNED -> {
                mutableState.value = mutableState.value.copy(purchasing = false)
                scope.launch { refreshPurchases(explicitRestore = true) }
            }
            BillingClient.BillingResponseCode.BILLING_UNAVAILABLE -> {
                mutableState.value =
                    mutableState.value.copy(
                        purchasing = false,
                        billingAvailable = false,
                        statusMessage = MSG_BILLING_UNAVAILABLE,
                        statusIsError = true,
                    )
            }
            else -> {
                Log.w(TAG, "Purchase update failed code=${result.responseCode} msg=${result.debugMessage}")
                mutableState.value =
                    mutableState.value.copy(
                        purchasing = false,
                        statusMessage = MSG_PURCHASE_FAILED,
                        statusIsError = true,
                    )
            }
        }
    }

    private val billingClient: BillingClient =
        BillingClient.newBuilder(appContext)
            .setListener(purchasesUpdatedListener)
            .enablePendingPurchases(
                PendingPurchasesParams.newBuilder()
                    .enableOneTimeProducts()
                    .enablePrepaidPlans()
                    .build()
            )
            .enableAutoServiceReconnection()
            .build()

    fun start() {
        if (closed || started) return
        started = true
        scope.launch {
            if (ensureConnected()) {
                refreshPurchases(explicitRestore = false)
                loadPlansInternal()
            }
        }
    }

    fun onResume() {
        if (closed) return
        if (purchaseFlowLaunched) resetPurchaseFlow()
        if (hasVerifiedCache && !verifiedCache().active) {
            hasVerifiedCache = false
            mutableState.value = mutableState.value.copy(hasPlayEntitlement = false, activeProductId = null, autoRenewing = false)
        }
        if (!started) {
            start()
            return
        }
        scope.launch {
            if (ensureConnected()) {
                refreshPurchases(explicitRestore = false)
                if (mutableState.value.plans.isEmpty() && !mutableState.value.loadingPlans) {
                    loadPlansInternal()
                }
            }
        }
    }

    fun reloadPlans() {
        if (closed) return
        scope.launch {
            mutableState.value = mutableState.value.copy(statusMessage = null, statusIsError = false)
            if (ensureConnected()) {
                loadPlansInternal()
            } else {
                mutableState.value =
                    mutableState.value.copy(
                        loadingPlans = false,
                        statusMessage = MSG_BILLING_UNAVAILABLE,
                        statusIsError = true,
                    )
            }
        }
    }

    fun restorePurchases() {
        if (closed || mutableState.value.restoring) return
        scope.launch {
            mutableState.value =
                mutableState.value.copy(restoring = true, statusMessage = null, statusIsError = false)
            if (!ensureConnected()) {
                mutableState.value =
                    mutableState.value.copy(
                        restoring = false,
                        statusMessage = MSG_BILLING_UNAVAILABLE,
                        statusIsError = true,
                    )
                return@launch
            }
            refreshPurchases(explicitRestore = true)
        }
    }

    fun launchPurchase(
        activity: Activity,
        option: ProPlanOption,
    ) {
        if (closed || mutableState.value.purchasing || activity.isFinishing || activity.isDestroyed) return
        val details = productDetailsById[option.productId]
        if (details == null) {
            mutableState.value =
                mutableState.value.copy(
                    statusMessage = MSG_PLAN_NOT_READY,
                    statusIsError = true,
                )
            reloadPlans()
            return
        }
        scope.launch {
            mutableState.value =
                mutableState.value.copy(purchasing = true, statusMessage = null, statusIsError = false)
            if (!ensureConnected()) {
                mutableState.value =
                    mutableState.value.copy(
                        purchasing = false,
                        statusMessage = MSG_BILLING_UNAVAILABLE,
                        statusIsError = true,
                    )
                return@launch
            }
            val productParamsBuilder =
                BillingFlowParams.ProductDetailsParams.newBuilder().setProductDetails(details)
            if (option.isSubscription) {
                val token = option.offerToken
                if (token.isNullOrBlank()) {
                    mutableState.value =
                        mutableState.value.copy(
                            purchasing = false,
                            statusMessage = MSG_PLAN_NOT_READY,
                            statusIsError = true,
                        )
                    return@launch
                }
                productParamsBuilder.setOfferToken(token)
            }
            val flowParams =
                BillingFlowParams.newBuilder()
                    .setProductDetailsParamsList(listOf(productParamsBuilder.build()))
                    .build()
            val launchResult = billingClient.launchBillingFlow(activity, flowParams)
            if (launchResult.responseCode == BillingClient.BillingResponseCode.OK) {
                if (mutableState.value.purchasing) {
                    purchaseFlowLaunched = true
                    purchaseWatchdog?.cancel()
                    purchaseWatchdog = scope.launch {
                        delay(PURCHASE_FLOW_TIMEOUT_MS)
                        purchaseWatchdog = null
                        resetPurchaseFlow()
                        refreshPurchases(explicitRestore = false)
                    }
                }
            } else {
                Log.w(
                    TAG,
                    "launchBillingFlow failed code=${launchResult.responseCode} msg=${launchResult.debugMessage}",
                )
                mutableState.value =
                    mutableState.value.copy(
                        purchasing = false,
                        statusMessage = MSG_PURCHASE_FAILED,
                        statusIsError = true,
                    )
            }
        }
    }

    fun setDebugOverride(enabled: Boolean) {
        if (!BuildConfig.DEBUG || closed) return
        prefs.edit().putBoolean(KEY_DEBUG_PRO, enabled).apply()
        mutableState.value = mutableState.value.copy(debugOverride = enabled)
    }

    fun clearStatus() {
        if (mutableState.value.statusMessage != null) {
            mutableState.value = mutableState.value.copy(statusMessage = null, statusIsError = false)
        }
    }

    fun openManageSubscriptions(context: Context) {
        val pkg = context.packageName
        val specificUrl =
            "https://play.google.com/store/account/subscriptions?sku=${ProProducts.SUBSCRIPTION_ID}&package=$pkg"
        val fallbackUrl = "https://play.google.com/store/account/subscriptions"
        val startedSpecific =
            runCatching {
                val intent =
                    Intent(Intent.ACTION_VIEW, Uri.parse(specificUrl)).apply {
                        if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                context.startActivity(intent)
                true
            }.getOrDefault(false)
        if (!startedSpecific) {
            runCatching {
                val fallback =
                    Intent(Intent.ACTION_VIEW, Uri.parse(fallbackUrl)).apply {
                        if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                context.startActivity(fallback)
            }
        }
    }

    private suspend fun ensureConnected(): Boolean {
        if (closed) return false
        if (billingClient.isReady) return true
        return withTimeoutOrNull(BILLING_QUERY_TIMEOUT_MS) {
            suspendCancellableCoroutine<Boolean> { cont ->
                val callback: (Boolean) -> Unit = { ok -> if (cont.isActive) cont.resume(ok) }
                pendingConnectContinuations.add(callback)
                cont.invokeOnCancellation {
                    scope.launch {
                        pendingConnectContinuations.remove(callback)
                        if (pendingConnectContinuations.isEmpty()) {
                            connecting = false
                            connectionAttempt++
                        }
                    }
                }
                if (connecting) return@suspendCancellableCoroutine
                connecting = true
                val attempt = ++connectionAttempt
                try {
                    billingClient.startConnection(
                        object : BillingClientStateListener {
                            override fun onBillingSetupFinished(result: BillingResult) {
                                scope.launch {
                                    if (attempt != connectionAttempt) return@launch
                                    connecting = false
                                    val ok = !closed && result.responseCode == BillingClient.BillingResponseCode.OK
                                    if (result.responseCode == BillingClient.BillingResponseCode.BILLING_UNAVAILABLE) {
                                        mutableState.value = mutableState.value.copy(billingAvailable = false)
                                    } else if (ok) {
                                        mutableState.value = mutableState.value.copy(billingAvailable = true)
                                    } else {
                                        Log.w(
                                            TAG,
                                            "Billing setup failed code=${result.responseCode} msg=${result.debugMessage}",
                                        )
                                    }
                                    drainConnectContinuations(ok)
                                }
                            }

                            override fun onBillingServiceDisconnected() {
                                scope.launch {
                                    if (attempt != connectionAttempt) return@launch
                                    connecting = false
                                    drainConnectContinuations(false)
                                }
                            }
                        }
                    )
                } catch (e: Exception) {
                    Log.w(TAG, "Billing startConnection threw", e)
                    connecting = false
                    drainConnectContinuations(false)
                }
            }
        } ?: false
    }

    private fun drainConnectContinuations(connected: Boolean) {
        val waiting = pendingConnectContinuations.toList()
        pendingConnectContinuations.clear()
        waiting.forEach { it(connected) }
    }

    private suspend fun loadPlansInternal() {
        if (closed) return
        mutableState.value = mutableState.value.copy(loadingPlans = true)
        val subs = queryProductDetails(ProProducts.SUBSCRIPTION_ID, BillingClient.ProductType.SUBS)
        val inApp = queryProductDetails(ProProducts.LIFETIME_PRODUCT_ID, BillingClient.ProductType.INAPP)
        if (closed) return
        (subs + inApp).forEach { productDetailsById[it.productId] = it }
        // A failed refresh must not empty a paywall that already shows valid plans.
        val options = ProCatalog.buildPlanOptions(subs, inApp).ifEmpty { mutableState.value.plans }
        mutableState.value =
            mutableState.value.copy(
                plans = options,
                loadingPlans = false,
            )
    }

    private suspend fun queryProductDetails(
        productId: String,
        productType: String,
    ): List<ProductDetails> =
        withTimeoutOrNull(BILLING_QUERY_TIMEOUT_MS) {
            suspendCancellableCoroutine<List<ProductDetails>> { cont ->
                val params =
                    QueryProductDetailsParams.newBuilder()
                        .setProductList(
                            listOf(
                                QueryProductDetailsParams.Product.newBuilder()
                                    .setProductId(productId)
                                    .setProductType(productType)
                                    .build()
                            )
                        )
                        .build()
                billingClient.queryProductDetailsAsync(params) { result, queryResult ->
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        if (cont.isActive) cont.resume(queryResult.productDetailsList)
                    } else {
                        Log.w(
                            TAG,
                            "queryProductDetails($productId) code=${result.responseCode} msg=${result.debugMessage}",
                        )
                        if (cont.isActive) cont.resume(emptyList())
                    }
                }
            }
        } ?: emptyList()

    private suspend fun refreshPurchases(explicitRestore: Boolean) {
        if (closed) return
        val subs = queryActivePurchases(BillingClient.ProductType.SUBS)
        val inApp = queryActivePurchases(BillingClient.ProductType.INAPP)
        if (closed) return

        val allPurchases = (subs.second + inApp.second).filter(PlayPurchaseVerification::isVerified)
        allPurchases
            .filter {
                it.purchaseState == Purchase.PurchaseState.PURCHASED &&
                    it.products.any { id -> id in ProProducts.knownProductIds }
            }
            .forEach(::acknowledgeIfNeeded)

        val summary = ProCatalog.evaluatePurchases(allPurchases.map(Purchase::toSnapshot))
        val bothQueriesSucceeded = subs.first && inApp.first
        if (summary.active) {
            persistPlayEntitlement(allPurchases, summary)
            mutableState.value =
                mutableState.value.copy(
                    hasPlayEntitlement = true,
                    activeProductId = summary.productId,
                    autoRenewing = summary.autoRenewing,
                    restoring = false,
                    statusMessage = if (explicitRestore) MSG_RESTORED else mutableState.value.statusMessage,
                    statusIsError = false,
                )
        } else if (bothQueriesSucceeded) {
            val elapsed = android.os.SystemClock.elapsedRealtime() - recentGrantAt
            if (elapsed in 0 until GRANT_GRACE_MS) {
                mutableState.value = mutableState.value.copy(restoring = false)
                if (retryPurchaseQuery?.isActive != true) {
                    retryPurchaseQuery = scope.launch {
                        delay(GRANT_GRACE_MS - elapsed)
                        refreshPurchases(explicitRestore = false)
                    }
                }
                return
            }
            persistPlayEntitlement(allPurchases, summary)
            mutableState.value =
                mutableState.value.copy(
                    hasPlayEntitlement = false,
                    activeProductId = null,
                    autoRenewing = false,
                    restoring = false,
                    statusMessage = if (explicitRestore) MSG_NO_PURCHASES else mutableState.value.statusMessage,
                    statusIsError = false,
                )
        } else {
            mutableState.value =
                mutableState.value.copy(
                    restoring = false,
                    statusMessage = if (explicitRestore) MSG_RESTORE_FAILED else mutableState.value.statusMessage,
                    statusIsError = explicitRestore,
                )
        }
    }

    private suspend fun queryActivePurchases(productType: String): Pair<Boolean, List<Purchase>> =
        withTimeoutOrNull(BILLING_QUERY_TIMEOUT_MS) {
            suspendCancellableCoroutine<Pair<Boolean, List<Purchase>>> { cont ->
                val params = QueryPurchasesParams.newBuilder().setProductType(productType).build()
                billingClient.queryPurchasesAsync(params) { result, purchases ->
                    if (result.responseCode == BillingClient.BillingResponseCode.OK) {
                        if (cont.isActive) cont.resume(true to purchases)
                    } else {
                        Log.w(
                            TAG,
                            "queryPurchases($productType) code=${result.responseCode} msg=${result.debugMessage}",
                        )
                        if (cont.isActive) cont.resume(false to emptyList())
                    }
                }
            }
        } ?: false to emptyList()

    private fun acknowledgeIfNeeded(purchase: Purchase) {
        val token = purchase.purchaseToken
        if (!acknowledgments.begin(token, purchase.isAcknowledged)) return
        val params =
            AcknowledgePurchaseParams.newBuilder()
                .setPurchaseToken(purchase.purchaseToken)
                .build()
        scope.launch {
            var acknowledged = false
            try {
                val result = withTimeoutOrNull(BILLING_QUERY_TIMEOUT_MS) {
                    suspendCancellableCoroutine<BillingResult> { continuation ->
                        billingClient.acknowledgePurchase(params) { response ->
                            if (continuation.isActive) continuation.resume(response)
                        }
                    }
                }
                acknowledged = result?.responseCode == BillingClient.BillingResponseCode.OK
                if (!acknowledged) Log.w(TAG, "Purchase acknowledgment will retry on the next refresh")
            } catch (error: RuntimeException) {
                if (error is kotlinx.coroutines.CancellationException) throw error
                Log.w(TAG, "Could not acknowledge purchase", error)
            } finally {
                acknowledgments.finish(token, acknowledged)
            }
        }
    }

    private fun resetPurchaseFlow() {
        purchaseFlowLaunched = false
        purchaseWatchdog?.cancel()
        purchaseWatchdog = null
        mutableState.value = mutableState.value.copy(purchasing = false)
    }

    private fun verifiedCache(): EntitlementSummary {
        val payload = prefs.getString(KEY_SIGNED_PURCHASE, null) ?: return EntitlementSummary(active = false)
        val signature = prefs.getString(KEY_SIGNATURE, null) ?: return EntitlementSummary(active = false)
        val purchase = runCatching { Purchase(payload, signature) }.getOrNull()
        if (purchase == null || !PlayPurchaseVerification.isVerified(purchase)) return EntitlementSummary(active = false)
        val summary = ProCatalog.evaluatePurchases(listOf(purchase.toSnapshot()))
        val age = System.currentTimeMillis() - prefs.getLong(KEY_VERIFIED_AT, 0L)
        return if (ProCatalog.offlineCacheIsValid(summary.productId, age)) summary
        else EntitlementSummary(active = false)
    }

    private fun persistPlayEntitlement(purchases: List<Purchase>, summary: EntitlementSummary) {
        val purchase = purchases.firstOrNull {
            it.purchaseState == Purchase.PurchaseState.PURCHASED && summary.productId in it.products
        }
        hasVerifiedCache = purchase != null
        prefs.edit()
            .remove("has_pro")
            .remove("active_product")
            .remove("auto_renewing")
            .putString(KEY_SIGNED_PURCHASE, purchase?.originalJson)
            .putString(KEY_SIGNATURE, purchase?.signature)
            .putLong(KEY_VERIFIED_AT, if (purchase == null) 0L else System.currentTimeMillis())
            .apply()
    }

    fun close() {
        if (closed) return
        closed = true
        drainConnectContinuations(false)
        runCatching { billingClient.endConnection() }
        scope.cancel()
    }

    companion object {
        private const val TAG = "A4Billing"
        private const val PREFS_NAME = "pro_entitlements"
        private const val KEY_SIGNED_PURCHASE = "signed_purchase"
        private const val KEY_SIGNATURE = "purchase_signature"
        private const val KEY_VERIFIED_AT = "purchase_verified_at"
        private const val GRANT_GRACE_MS = 30_000L
        private const val BILLING_QUERY_TIMEOUT_MS = 10_000L
        private const val PURCHASE_FLOW_TIMEOUT_MS = 120_000L
        private const val KEY_DEBUG_PRO = "debug_pro"

        internal const val MSG_PENDING = "pending"
        internal const val MSG_UNVERIFIED = "unverified"
        internal const val MSG_BILLING_UNAVAILABLE = "unavailable"
        internal const val MSG_PURCHASE_FAILED = "purchase_failed"
        internal const val MSG_PLAN_NOT_READY = "plan_not_ready"
        internal const val MSG_RESTORED = "restored"
        internal const val MSG_NO_PURCHASES = "no_purchases"
        internal const val MSG_RESTORE_FAILED = "restore_failed"
    }
}
