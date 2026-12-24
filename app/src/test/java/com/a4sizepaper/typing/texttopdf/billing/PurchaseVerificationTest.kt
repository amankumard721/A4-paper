package com.a4sizepaper.typing.texttopdf.billing

import java.security.KeyPairGenerator
import java.security.Signature
import java.util.Base64
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PurchaseVerificationTest {
    @Test
    fun rejectsModifiedPurchaseAndMalformedKey() {
        val keys = KeyPairGenerator.getInstance("RSA").apply { initialize(2048) }.generateKeyPair()
        val payload = "signed Play purchase"
        val signature = Signature.getInstance("SHA1withRSA").apply {
            initSign(keys.private)
            update(payload.toByteArray(Charsets.UTF_8))
        }.sign()
        val encoder = Base64.getEncoder()
        val encodedSignature = encoder.encodeToString(signature)
        val encodedKey = encoder.encodeToString(keys.public.encoded)
        assertTrue(PlayPurchaseVerification.verifySignature(payload, encodedSignature, encodedKey))
        assertFalse(PlayPurchaseVerification.verifySignature("modified", encodedSignature, encodedKey))
        assertFalse(PlayPurchaseVerification.verifySignature(payload, encodedSignature, "bad key"))
    }

    @Test
    fun ignoresPendingUnknownAndRevokedPurchasesAndPrefersLifetime() {
        val monthly = PurchaseSnapshot(listOf(ProProducts.SUBSCRIPTION_ID), true, true)
        val lifetime = PurchaseSnapshot(listOf(ProProducts.LIFETIME_PRODUCT_ID), true, false)
        val pending = lifetime.copy(purchased = false)
        val other = lifetime.copy(products = listOf("other"))
        assertFalse(ProCatalog.evaluatePurchases(listOf(pending, other)).active)
        assertFalse(ProCatalog.evaluatePurchases(emptyList()).active)
        assertEquals(ProProducts.SUBSCRIPTION_ID, ProCatalog.evaluatePurchases(listOf(monthly)).productId)
        val combined = ProCatalog.evaluatePurchases(listOf(monthly, lifetime))
        assertEquals(ProProducts.LIFETIME_PRODUCT_ID, combined.productId)
        assertFalse(combined.autoRenewing)
    }
    @Test fun repeatedAcknowledgmentIsDeduplicatedAndFailedAttemptsCanRetry() {
        val acknowledgments = PurchaseAcknowledgments()
        org.junit.Assert.assertTrue(acknowledgments.begin("same-token", alreadyAcknowledged = false))
        org.junit.Assert.assertFalse(acknowledgments.begin("same-token", alreadyAcknowledged = false))
        acknowledgments.finish("same-token", success = false)
        org.junit.Assert.assertTrue(acknowledgments.begin("same-token", alreadyAcknowledged = false))
        acknowledgments.finish("same-token", success = true)
        org.junit.Assert.assertFalse(acknowledgments.begin("same-token", alreadyAcknowledged = false))
        org.junit.Assert.assertFalse(acknowledgments.begin("confirmed-by-play", alreadyAcknowledged = true))
    }
}
