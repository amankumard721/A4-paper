package com.a4sizepaper.typing.texttopdf.billing

import com.android.billingclient.api.ProductDetails
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ProCatalogTest {
    @Test
    fun yearlySavingsAreCalculatedRelativeToMonthlyPlan() {
        val offers =
            listOf(
                SubscriptionOfferSnapshot(
                    basePlanId = ProProducts.BASE_PLAN_MONTHLY,
                    offerId = null,
                    offerToken = "tok-monthly",
                    phases =
                        listOf(
                            PricingPhaseSnapshot(
                                formattedPrice = "₹50.00",
                                priceMicros = 50_000_000L,
                                billingPeriodIso = "P1M",
                                billingCycleCount = 0,
                                recurrenceMode = ProductDetails.RecurrenceMode.INFINITE_RECURRING,
                            )
                        ),
                ),
                SubscriptionOfferSnapshot(
                    basePlanId = ProProducts.BASE_PLAN_YEARLY,
                    offerId = null,
                    offerToken = "tok-yearly",
                    phases =
                        listOf(
                            PricingPhaseSnapshot(
                                formattedPrice = "₹300.00",
                                priceMicros = 300_000_000L,
                                billingPeriodIso = "P1Y",
                                billingCycleCount = 0,
                                recurrenceMode = ProductDetails.RecurrenceMode.INFINITE_RECURRING,
                            )
                        ),
                ),
            )

        val options = ProCatalog.buildSubscriptionOptions(ProProducts.SUBSCRIPTION_ID, offers)
        assertEquals(2, options.size)
        val yearly = options.first { it.kind == PlanKind.YEARLY }
        val monthly = options.first { it.kind == PlanKind.MONTHLY }
        assertEquals(50, yearly.savingsPercent)
        assertNull(monthly.savingsPercent)
    }

    @Test
    fun promotionalTrialOfferIsPreferredForSameBasePlan() {
        val offers =
            listOf(
                SubscriptionOfferSnapshot(
                    basePlanId = ProProducts.BASE_PLAN_YEARLY,
                    offerId = null,
                    offerToken = "tok-base",
                    phases =
                        listOf(
                            PricingPhaseSnapshot(
                                formattedPrice = "₹299.00",
                                priceMicros = 299_000_000L,
                                billingPeriodIso = "P1Y",
                                billingCycleCount = 0,
                                recurrenceMode = ProductDetails.RecurrenceMode.INFINITE_RECURRING,
                            )
                        ),
                ),
                SubscriptionOfferSnapshot(
                    basePlanId = ProProducts.BASE_PLAN_YEARLY,
                    offerId = "free-trial-7d",
                    offerToken = "tok-trial",
                    phases =
                        listOf(
                            PricingPhaseSnapshot(
                                formattedPrice = "Free",
                                priceMicros = 0L,
                                billingPeriodIso = "P7D",
                                billingCycleCount = 1,
                                recurrenceMode = ProductDetails.RecurrenceMode.FINITE_RECURRING,
                            ),
                            PricingPhaseSnapshot(
                                formattedPrice = "₹299.00",
                                priceMicros = 299_000_000L,
                                billingPeriodIso = "P1Y",
                                billingCycleCount = 0,
                                recurrenceMode = ProductDetails.RecurrenceMode.INFINITE_RECURRING,
                            ),
                        ),
                ),
            )

        val options = ProCatalog.buildSubscriptionOptions(ProProducts.SUBSCRIPTION_ID, offers)
        assertEquals(1, options.size)
        val chosen = options.single()
        assertEquals("tok-trial", chosen.offerToken)
        assertTrue(chosen.hasFreeTrial)
        assertEquals("P7D", chosen.introPeriodIso)
        assertEquals("₹299.00", chosen.formattedPrice)
    }

    @Test
    fun prepaidPlanMapsToPrepaidKindWithoutTrial() {
        val offers =
            listOf(
                SubscriptionOfferSnapshot(
                    basePlanId = "prepaid-3m",
                    offerId = null,
                    offerToken = "tok-prepaid",
                    phases =
                        listOf(
                            PricingPhaseSnapshot(
                                formattedPrice = "₹129.00",
                                priceMicros = 129_000_000L,
                                billingPeriodIso = "P3M",
                                billingCycleCount = 1,
                                recurrenceMode = ProductDetails.RecurrenceMode.NON_RECURRING,
                            )
                        ),
                )
            )

        val options = ProCatalog.buildSubscriptionOptions(ProProducts.SUBSCRIPTION_ID, offers)
        val plan = options.single()
        assertEquals(PlanKind.PREPAID, plan.kind)
        assertFalse(plan.hasFreeTrial)
        assertEquals("P3M", plan.billingPeriodIso)
    }

    @Test
    fun isoPeriodLabelsFormatEnglishAndHindi() {
        assertEquals("month", ProCatalog.isoPeriodLabel("P1M", hindi = false))
        assertEquals("महीना", ProCatalog.isoPeriodLabel("P1M", hindi = true))
        assertEquals("3 months", ProCatalog.isoPeriodLabel("P3M", hindi = false))
        assertEquals("7 दिन", ProCatalog.isoPeriodLabel("P7D", hindi = true))
        assertEquals("year", ProCatalog.isoPeriodLabel("P1Y", hindi = false))
    }

    @Test
    fun lifetimeBuyersKeepProOfflineButSubscriptionsAreRechecked() {
        val month = 30L * 24 * 60 * 60 * 1000
        assertTrue(ProCatalog.offlineCacheIsValid(ProProducts.LIFETIME_PRODUCT_ID, month))
        assertTrue(ProCatalog.offlineCacheIsValid(ProProducts.SUBSCRIPTION_ID, 60_000L))
        assertFalse(ProCatalog.offlineCacheIsValid(ProProducts.SUBSCRIPTION_ID, month))
        assertFalse(ProCatalog.offlineCacheIsValid(null, month))
    }

    @Test
    fun yearlyPlanShowsMonthlyEquivalent() {
        fun plan(kind: PlanKind, currency: String?) =
            ProPlanOption(
                id = "x", productId = ProProducts.SUBSCRIPTION_ID, isSubscription = true, basePlanId = "yearly",
                offerToken = "t", kind = kind, formattedPrice = "₹299.00", priceMicros = 299_000_000L,
                billingPeriodIso = "P1Y", recurrenceMode = ProductDetails.RecurrenceMode.INFINITE_RECURRING,
                currencyCode = currency,
            )
        val india = java.util.Locale.forLanguageTag("en-IN")
        assertTrue(ProCatalog.monthlyEquivalent(plan(PlanKind.YEARLY, "INR"), india)!!.contains("25"))
        assertNull(ProCatalog.monthlyEquivalent(plan(PlanKind.MONTHLY, "INR"), india))
        assertNull(ProCatalog.monthlyEquivalent(plan(PlanKind.YEARLY, null), india))
    }
}
