package com.a4sizepaper.typing.texttopdf

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.a4sizepaper.typing.texttopdf.ads.AdsController
import com.a4sizepaper.typing.texttopdf.billing.BillingController
import com.a4sizepaper.typing.texttopdf.ui.LekhakApp
import com.a4sizepaper.typing.texttopdf.ui.MainViewModel
import dagger.hilt.android.AndroidEntryPoint

@AndroidEntryPoint
class MainActivity : ComponentActivity() {
    private val model: MainViewModel by viewModels()
    private lateinit var ads: AdsController
    private lateinit var billing: BillingController
    private var pushRegistrationStarted = false
    private val notificationPermission = registerForActivityResult(
        androidx.activity.result.contract.ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startPushRegistration()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        splash.setOnExitAnimationListener { provider ->
            provider.view.animate().alpha(0f).setDuration(160L)
                .withEndAction { provider.remove() }
                .start()
        }
        ads = AdsController(applicationContext)
        billing = BillingController(applicationContext)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
        )
        if (savedInstanceState == null) receiveDocument(intent)
        setContent { LekhakApp(model, ads, billing) }
    }

    override fun onPostResume() {
        super.onPostResume()
        if (::billing.isInitialized) billing.onResume()
        if (androidx.core.app.NotificationManagerCompat.from(this).areNotificationsEnabled()) {
            startPushRegistration()
        } else if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) !=
                android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            // Not on top of the welcome screens: people refuse a prompt they have no context for.
            if (model.prefs.value?.onboarded != true) return
            val preferences = getSharedPreferences("push_preferences", MODE_PRIVATE)
            if (!preferences.getBoolean("permission_requested", false)) {
                preferences.edit().putBoolean("permission_requested", true).apply()
                notificationPermission.launch(android.Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun startPushRegistration() {
        if (pushRegistrationStarted) return
        pushRegistrationStarted = true
        registerForPushUpdates(this)
    }

    override fun onDestroy() {
        if (::ads.isInitialized) ads.close()
        if (::billing.isInitialized) billing.close()
        super.onDestroy()
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        receiveDocument(intent)
    }

    private fun receiveDocument(intent: android.content.Intent?) {
        val action = intent?.action ?: return
        val componentName = intent.component?.className.orEmpty()
        val mime = intent.type?.lowercase().orEmpty()
        if (mime.startsWith("image/") &&
            (action == android.content.Intent.ACTION_SEND ||
                action == android.content.Intent.ACTION_SEND_MULTIPLE) ||
            componentName.endsWith(".MakePdf")
        ) {
            val photos = if (action == android.content.Intent.ACTION_SEND_MULTIPLE) {
                androidx.core.content.IntentCompat.getParcelableArrayListExtra(
                    intent, android.content.Intent.EXTRA_STREAM, android.net.Uri::class.java
                ).orEmpty()
            } else {
                listOfNotNull(
                    androidx.core.content.IntentCompat.getParcelableExtra(
                        intent, android.content.Intent.EXTRA_STREAM, android.net.Uri::class.java
                    ) ?: intent.data
                )
            }
            val clip = intent.clipData
            val received = (photos + (0 until (clip?.itemCount ?: 0)).mapNotNull { clip?.getItemAt(it)?.uri }).distinct()
            if (received.isNotEmpty()) {
                model.offerScannerPhotos(received)
                return
            }
        }
        val uri =
            when (action) {
                android.content.Intent.ACTION_VIEW,
                android.content.Intent.ACTION_EDIT ->
                    intent.data ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
                android.content.Intent.ACTION_SEND ->
                    androidx.core.content.IntentCompat.getParcelableExtra(
                        intent,
                        android.content.Intent.EXTRA_STREAM,
                        android.net.Uri::class.java,
                    ) ?: intent.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.uri
                    ?: intent.data
                else -> null
            }
        if (uri == null && action == android.content.Intent.ACTION_SEND) {
            // Plain text shared from WhatsApp, a browser and so on carries no file at all.
            intent.getCharSequenceExtra(android.content.Intent.EXTRA_TEXT)?.toString()
                ?.takeIf { it.isNotBlank() }
                ?.let { model.sharedText.value = it }
            return
        }
        uri?.let {
            if (componentName.endsWith(".OpenWord") || componentName.endsWith(".OpenExcel")) {
                val fmt = if (componentName.endsWith(".OpenExcel")) {
                    com.a4sizepaper.typing.texttopdf.data.ImportFormat.EXCEL
                } else {
                    com.a4sizepaper.typing.texttopdf.data.ImportFormat.WORD
                }
                model.offerImport(it, format = fmt, external = true, intentMime = intent.type)
                return
            }
            model.offerExternalDocument(it)
        }
    }
}
