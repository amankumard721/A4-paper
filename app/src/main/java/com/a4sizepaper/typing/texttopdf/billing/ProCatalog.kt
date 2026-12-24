package com.a4sizepaper.typing.texttopdf.billing

import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import kotlin.math.roundToInt

/**
 * Product IDs to configure in Google Play Console:
 * - Subscription (`lekhak_pro`): configure Base Plans such as `monthly` and `yearly` (or prepaid).
 * - One-time product (`lekhak_pro_lifetime`): optional lifetime unlock.
 */
object ProProducts {
    const val SUBSCRIPTION_ID = "lekhak_pro"
    const val LIFETIME_PRODUCT_ID = "lekhak_pro_lifetime"
    const val BASE_PLAN_MONTHLY = "monthly"
    const val BASE_PLAN_YEARLY = "yearly"

    val knownProductIds = setOf(SUBSCRIPTION_ID, LIFETIME_PRODUCT_ID)
}

/** What the user was about to do when Pro came up; the heading of the purchase sheet. */
enum class ProFeature(val titleEn: String, val titleHi: String) {
    EDIT_PDF("Edit PDF text", "PDF का टेक्स्ट बदलें"),
    ANNOTATE_PDF("Write on and sign PDFs", "PDF पर लिखें और साइन करें"),
    PDF_TOOLS("Unlock all PDF tools", "सभी PDF टूल खोलें"),
    AD_FREE("Use the app without ads", "बिना विज्ञापन ऐप चलाएँ"),
}

enum class PlanKind {
    YEARLY,
    MONTHLY,
    WEEKLY,
    PREPAID,
    SUBSCRIPTION,
    LIFETIME,
}

data class ProPlanOption(
    val id: String,
    val productId: String,
    val isSubscription: Boolean,
    val basePlanId: String?,
    val offerToken: String?,
    val kind: PlanKind,
    val formattedPrice: String,
    val priceMicros: Long,
    val billingPeriodIso: String?,
    val recurrenceMode: Int,
    val introPrice: String? = null,
    val introPeriodIso: String? = null,
    val introCycles: Int = 0,
    val hasFreeTrial: Boolean = false,
    val savingsPercent: Int? = null,
    val productName: String? = null,
    val introductoryPhases: List<PricingPhaseSnapshot> = emptyList(),
    val currencyCode: String? = null,
)

internal data class SubscriptionOfferSnapshot(
    val basePlanId: String,
    val offerId: String?,
    val offerToken: String,
    val phases: List<PricingPhaseSnapshot>,
)

data class PricingPhaseSnapshot(
    val formattedPrice: String,
    val priceMicros: Long,
    val billingPeriodIso: String,
    val billingCycleCount: Int,
    val recurrenceMode: Int,
    val currencyCode: String? = null,
)

internal data class PurchaseSnapshot(val products: List<String>, val purchased: Boolean, val autoRenewing: Boolean)

internal fun Purchase.toSnapshot() =
    PurchaseSnapshot(products, purchaseState == Purchase.PurchaseState.PURCHASED, isAutoRenewing)

internal data class EntitlementSummary(
    val active: Boolean,
    val productId: String? = null,
    val autoRenewing: Boolean = false,
)

internal object ProCatalog {
    fun buildPlanOptions(
        subscriptionDetails: List<ProductDetails>,
        inAppDetails: List<ProductDetails>,
    ): List<ProPlanOption> {
        val rawSubs =
            subscriptionDetails
                .filter { it.productId == ProProducts.SUBSCRIPTION_ID }
                .flatMap { details ->
                    details.subscriptionOfferDetails.orEmpty().map { offer ->
                        SubscriptionOfferSnapshot(
                            basePlanId = offer.basePlanId,
                            offerId = offer.offerId,
                            offerToken = offer.offerToken,
                            phases =
                                offer.pricingPhases.pricingPhaseList.map { phase ->
                                    PricingPhaseSnapshot(
                                        formattedPrice = phase.formattedPrice,
                                        priceMicros = phase.priceAmountMicros,
                                        billingPeriodIso = phase.billingPeriod,
                                        billingCycleCount = phase.billingCycleCount,
                                        recurrenceMode = phase.recurrenceMode,
                                        currencyCode = phase.priceCurrencyCode,
                                    )
                                },
                        )
                    }
                }
        val productName = subscriptionDetails.firstOrNull { it.productId == ProProducts.SUBSCRIPTION_ID }?.name
        val subOptions = buildSubscriptionOptions(ProProducts.SUBSCRIPTION_ID, rawSubs)
            .map { it.copy(productName = productName) }
        val lifetimeOptions =
            inAppDetails
                .filter { it.productId == ProProducts.LIFETIME_PRODUCT_ID }
                .mapNotNull { details ->
                    val offer = details.oneTimePurchaseOfferDetails ?: return@mapNotNull null
                    ProPlanOption(
                        id = "inapp:${details.productId}",
                        productId = details.productId,
                        isSubscription = false,
                        basePlanId = null,
                        offerToken = null,
                        kind = PlanKind.LIFETIME,
                        formattedPrice = offer.formattedPrice,
                        priceMicros = offer.priceAmountMicros,
                        billingPeriodIso = null,
                        recurrenceMode = ProductDetails.RecurrenceMode.NON_RECURRING,
                        productName = details.name,
                    )
                }
        return (subOptions + lifetimeOptions).sortedBy { planSortOrder(it) }
    }

    internal fun buildSubscriptionOptions(
        productId: String,
        offers: List<SubscriptionOfferSnapshot>,
    ): List<ProPlanOption> {
        if (offers.isEmpty()) return emptyList()
        val selectedByBasePlan =
            offers.groupBy { it.basePlanId }.values.mapNotNull { group ->
                // Prefer an eligible promotional/trial offer if Google Play returned one for this base plan.
                val chosen =
                    group.firstOrNull { offer -> offer.phases.size > 1 && offer.phases.first().priceMicros == 0L }
                        ?: group.firstOrNull { !it.offerId.isNullOrBlank() && it.phases.isNotEmpty() }
                        ?: group.firstOrNull { it.phases.isNotEmpty() }
                        ?: return@mapNotNull null
                toPlanOption(productId, chosen)
            }
        val monthlyMicros =
            selectedByBasePlan
                .firstOrNull { it.kind == PlanKind.MONTHLY && it.priceMicros > 0L }
                ?.priceMicros
        return selectedByBasePlan.map { option ->
            val savings =
                if (option.kind == PlanKind.YEARLY && monthlyMicros != null && option.priceMicros > 0L) {
                    val annualAtMonthlyRate = monthlyMicros * 12.0
                    val pct = (((annualAtMonthlyRate - option.priceMicros) / annualAtMonthlyRate) * 100.0).roundToInt()
                    pct.takeIf { it in 5..95 }
                } else {
                    null
                }
            option.copy(savingsPercent = savings)
        }
    }

    private fun toPlanOption(productId: String, offer: SubscriptionOfferSnapshot): ProPlanOption? {
        val phases = offer.phases
        if (phases.isEmpty()) return null
        val recurringPhase = phases.last()
        val introPhase = if (phases.size > 1) phases.first() else null
        val isPrepaid = recurringPhase.recurrenceMode == ProductDetails.RecurrenceMode.NON_RECURRING
        val kind =
            when {
                isPrepaid -> PlanKind.PREPAID
                offer.basePlanId.equals(ProProducts.BASE_PLAN_YEARLY, ignoreCase = true) ||
                    recurringPhase.billingPeriodIso == "P1Y" -> PlanKind.YEARLY
                offer.basePlanId.equals(ProProducts.BASE_PLAN_MONTHLY, ignoreCase = true) ||
                    recurringPhase.billingPeriodIso == "P1M" -> PlanKind.MONTHLY
                recurringPhase.billingPeriodIso == "P1W" -> PlanKind.WEEKLY
                else -> PlanKind.SUBSCRIPTION
            }
        return ProPlanOption(
            id = "subs:${offer.basePlanId}",
            productId = productId,
            isSubscription = true,
            basePlanId = offer.basePlanId,
            offerToken = offer.offerToken,
            kind = kind,
            formattedPrice = recurringPhase.formattedPrice,
            priceMicros = recurringPhase.priceMicros,
            billingPeriodIso = recurringPhase.billingPeriodIso,
            recurrenceMode = recurringPhase.recurrenceMode,
            introPrice = introPhase?.formattedPrice,
            introPeriodIso = introPhase?.billingPeriodIso,
            introCycles = introPhase?.billingCycleCount ?: 0,
            hasFreeTrial = introPhase != null && introPhase.priceMicros == 0L,
            introductoryPhases = phases.dropLast(1),
            currencyCode = recurringPhase.currencyCode,
        )
    }

    private fun planSortOrder(option: ProPlanOption): Int =
        when (option.kind) {
            PlanKind.YEARLY -> 0
            PlanKind.MONTHLY -> 1
            PlanKind.LIFETIME -> 2
            PlanKind.PREPAID -> 3
            PlanKind.WEEKLY -> 4
            PlanKind.SUBSCRIPTION -> 5
        }

    /** Lifetime buyers keep Pro while offline; subscriptions need a Play check every three days. */
    fun offlineCacheIsValid(productId: String?, ageMs: Long): Boolean =
        productId == ProProducts.LIFETIME_PRODUCT_ID || ageMs in 0..SUBSCRIPTION_OFFLINE_MS

    private const val SUBSCRIPTION_OFFLINE_MS = 3L * 24 * 60 * 60 * 1000

    /** "≈ ₹25" for a yearly plan, or null when Play supplied no usable price. */
    fun monthlyEquivalent(option: ProPlanOption, locale: java.util.Locale = java.util.Locale.getDefault()): String? {
        if (option.kind != PlanKind.YEARLY || option.priceMicros <= 0L) return null
        val code = option.currencyCode?.takeIf { it.isNotBlank() } ?: return null
        return runCatching {
            java.text.NumberFormat.getCurrencyInstance(locale).apply {
                currency = java.util.Currency.getInstance(code)
                maximumFractionDigits = if (option.priceMicros >= 120_000_000L) 0 else 2
                minimumFractionDigits = 0
            }.format(option.priceMicros / 12.0 / 1_000_000.0)
        }.getOrNull()
    }

    fun evaluatePurchases(purchases: List<PurchaseSnapshot>): EntitlementSummary {
        val valid =
            purchases.filter { purchase ->
                purchase.purchased &&
                    purchase.products.any { it in ProProducts.knownProductIds }
            }
        if (valid.isEmpty()) return EntitlementSummary(active = false)
        val preferred =
            valid.firstOrNull { ProProducts.LIFETIME_PRODUCT_ID in it.products }
                ?: valid.first()
        val productId = if (ProProducts.LIFETIME_PRODUCT_ID in preferred.products) ProProducts.LIFETIME_PRODUCT_ID else ProProducts.SUBSCRIPTION_ID
        return EntitlementSummary(
            active = true,
            productId = productId,
            autoRenewing = productId == ProProducts.SUBSCRIPTION_ID && preferred.autoRenewing,
        )
    }

    fun isoPeriodLabel(iso: String?, hindi: Boolean): String {
        val code = iso.orEmpty().trim()
        if (code.isEmpty()) return ""
        if (!Regex("^P(?:[0-9]+[YMWD])+$").matches(code)) return code
        return Regex("([0-9]+)([YMWD])").findAll(code).joinToString(" ") { phase ->
            val count = phase.groupValues[1].toIntOrNull() ?: 1
            periodUnit(count, phase.groupValues[2], hindi)
        }
    }

    private fun periodUnit(count: Int, unit: String, hindi: Boolean): String {
        return if (hindi) {
            when (unit) {
                "D" -> if (count == 1) "दिन" else "$count दिन"
                "W" -> if (count == 1) "सप्ताह" else "$count सप्ताह"
                "M" -> if (count == 1) "महीना" else "$count महीने"
                "Y" -> if (count == 1) "साल" else "$count साल"
                else -> ""
            }
        } else {
            when (unit) {
                "D" -> if (count == 1) "day" else "$count days"
                "W" -> if (count == 1) "week" else "$count weeks"
                "M" -> if (count == 1) "month" else "$count months"
                "Y" -> if (count == 1) "year" else "$count years"
                else -> ""
            }
        }
    }
}
