package com.a4sizepaper.typing.texttopdf.billing

import com.a4sizepaper.typing.texttopdf.BuildConfig
import com.android.billingclient.api.Purchase
import org.json.JSONObject
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

internal object PlayPurchaseVerification {
    // App-specific RSA public key from Play Console > Monetization setup > Licensing.
    private const val PLAY_PUBLIC_KEY = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA3HsDMho6/QKjFjvAcue2SswYP3K4q5XG1NXPg455OO3o2LtMZYeQPsMdGrAbCKOIEtu6WxIigTumW61pd4izzOZzDjNKbNW27gyi02bwqSc84gRCIuZ1P+Da0CPoKulSWK7o/uxZyLn/D1Cypd4Lc/yCGyVrueF9LGOPBYinKL48o90e/sGQPX458c8bysiDVlx78arqgH1IEyE6L3hNiJnP2HhLtxL+zQ21pVGPfNzMQBgxO1WqJug4QKPxNaQQ+zAHDuYSRJLUTIoNE94emkm4DwXtNrvZAiM8ICoEo6EPilwfF20shkBg2YSFpFk71C8sC4137/kE/5HDk4IlhwIDAQAB"

    fun isVerified(purchase: Purchase): Boolean =
        runCatching {
            JSONObject(purchase.originalJson).optString("packageName") == BuildConfig.APPLICATION_ID &&
                verifySignature(purchase.originalJson, purchase.signature, PLAY_PUBLIC_KEY)
        }.getOrDefault(false)

    internal fun verifySignature(payload: String, signature: String, publicKey: String): Boolean =
        runCatching {
            val decoder = Base64.getDecoder()
            val key = KeyFactory.getInstance("RSA").generatePublic(X509EncodedKeySpec(decoder.decode(publicKey)))
            Signature.getInstance("SHA1withRSA").apply {
                initVerify(key)
                update(payload.toByteArray(Charsets.UTF_8))
            }.verify(decoder.decode(signature))
        }.getOrDefault(false)
}

/** Track in-process acknowledgment attempts by Play purchase token. */
internal class PurchaseAcknowledgments {
    private val inFlight = mutableSetOf<String>()
    private val confirmed = mutableSetOf<String>()

    fun begin(token: String, alreadyAcknowledged: Boolean): Boolean =
        !alreadyAcknowledged && token !in confirmed && inFlight.add(token)

    fun finish(token: String, success: Boolean) {
        inFlight.remove(token)
        if (success) confirmed.add(token)
    }
}
