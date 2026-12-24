package com.a4sizepaper.typing.texttopdf.ui

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.border
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.material3.LocalContentColor
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.geometry.Offset
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Block
import androidx.compose.material.icons.rounded.Build
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.a4sizepaper.typing.texttopdf.billing.BillingController
import com.a4sizepaper.typing.texttopdf.billing.BillingUiState
import com.a4sizepaper.typing.texttopdf.billing.PlanKind
import com.a4sizepaper.typing.texttopdf.billing.ProCatalog
import com.a4sizepaper.typing.texttopdf.billing.ProFeature
import com.a4sizepaper.typing.texttopdf.billing.ProPlanOption

@Composable
internal fun ProBadge(
    modifier: Modifier = Modifier,
    compact: Boolean = false,
) {
    val dark = AppTheme.colors == DarkColors
    val bg = if (dark) Color(0xFF3E2D12) else Color(0xFFFFF1CC)
    val fg = if (dark) Color(0xFFFFD166) else Color(0xFF7A4B00)
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = bg,
        border = BorderStroke(1.dp, fg.copy(alpha = 0.28f)),
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 6.dp else 8.dp,
                vertical = if (compact) 2.dp else 3.dp,
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
            Icon(
                Icons.Rounded.WorkspacePremium,
                contentDescription = null,
                modifier = Modifier.size(if (compact) 11.dp else 13.dp),
                tint = fg,
            )
            Text(
                "PRO",
                color = fg,
                fontSize = if (compact) 9.sp else 11.sp,
                fontWeight = FontWeight.ExtraBold,
                letterSpacing = 0.4.sp,
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ProPaywallSheet(
    feature: ProFeature,
    billingState: BillingUiState,
    onDismiss: () -> Unit,
    onSelectAndBuy: (ProPlanOption) -> Unit,
    onRestore: () -> Unit,
    onRetryLoadPlans: () -> Unit,
    onOpenPrivacy: () -> Unit,
    rewardAvailable: Boolean = false,
    rewardMinutes: Int = 0,
    onWatchAd: () -> Unit = {},
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Gold.night,
        contentColor = Gold.text,
        dragHandle = null,
    ) {
        ProPaywallContent(
            feature, billingState, onDismiss, onSelectAndBuy, onRestore, onRetryLoadPlans, onOpenPrivacy,
            rewardAvailable, rewardMinutes, onWatchAd, Modifier.navigationBarsPadding(),
        )
    }
}

/**
 * One question at a time: what you get, which plan, one button. The price terms of the chosen plan stand right under
 * the button, and the button stays on screen while the part above it scrolls.
 */
@Composable
internal fun ProPaywallContent(
    feature: ProFeature,
    billingState: BillingUiState,
    onDismiss: () -> Unit,
    onSelectAndBuy: (ProPlanOption) -> Unit,
    onRestore: () -> Unit,
    onRetryLoadPlans: () -> Unit,
    onOpenPrivacy: () -> Unit,
    rewardAvailable: Boolean,
    rewardMinutes: Int,
    onWatchAd: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val hindi = LocalHindi.current
    val plans = billingState.plans
    var chosenId by rememberSaveable { mutableStateOf<String?>(null) }
    val chosen = plans.firstOrNull { it.id == chosenId } ?: plans.firstOrNull()
    val busy = billingState.purchasing || billingState.restoring
    val scroll = rememberScrollState()

    // A warm light behind the emblem, fading into the dark sheet.
    val glow = Brush.radialGradient(listOf(Color(0xFF6B4A14), Color(0x006B4A14)), Offset(LocalDensity.current.run { 200.dp.toPx() }, 0f), LocalDensity.current.run { 300.dp.toPx() })
    CompositionLocalProvider(LocalContentColor provides Gold.text) {
    Column(modifier.fillMaxWidth().background(Gold.night).background(glow)) {
        Column(
            Modifier.weight(1f, fill = false).verticalScroll(scroll).padding(horizontal = 22.dp),
        ) {
            Box(Modifier.fillMaxWidth().padding(top = 10.dp)) {
                IconButton(onClick = onDismiss, modifier = Modifier.align(Alignment.TopEnd).offset(x = 12.dp)) {
                    Icon(Icons.Rounded.Close, tr("Close", "बंद करें"), tint = Gold.quiet)
                }
                // On a short screen the plans matter more than the emblem.
                if (LocalConfiguration.current.screenHeightDp >= 640) Box(
                    Modifier.align(Alignment.TopCenter).padding(top = 14.dp).riseIn().size(64.dp).clip(RoundedCornerShape(20.dp)).background(Gold.brush).shineOnce(500),
                    contentAlignment = Alignment.Center,
                ) { Icon(Icons.Rounded.WorkspacePremium, null, Modifier.size(36.dp), tint = Gold.onGold) }
            }
            Spacer(Modifier.height(14.dp))
            Text(
                "A4 Paper Typing Pro",
                Modifier.fillMaxWidth(), color = Gold.bright, textAlign = TextAlign.Center,
                style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold,
            )
            Text(
                if (hindi) feature.titleHi else feature.titleEn,
                Modifier.fillMaxWidth(), textAlign = TextAlign.Center,
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold,
            )
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Benefit(Icons.Rounded.Edit, tr("Edit & sign", "एडिट और साइन"), 1)
                Benefit(Icons.Rounded.Build, tr("All PDF tools", "सभी PDF टूल"), 2)
                Benefit(Icons.Rounded.Block, tr("No ads", "बिना विज्ञापन"), 3)
            }
            Spacer(Modifier.height(20.dp))
            when {
                plans.isNotEmpty() -> Column(Modifier.selectableGroup(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    plans.forEach { plan -> PlanCard(plan, plan.id == chosen?.id, hindi) { chosenId = plan.id } }
                }
                billingState.loadingPlans -> Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                    val label = tr("Loading plans", "प्लान आ रहे हैं")
                    CircularProgressIndicator(Modifier.size(28.dp).semantics { contentDescription = label }, color = Gold.bright, strokeWidth = 3.dp)
                }
                else -> Text(
                    tr("Plans could not be loaded. Check your internet and Google Play.", "प्लान नहीं आ पाए। इंटरनेट और Google Play देखें।"),
                    style = MaterialTheme.typography.bodyMedium,
                    color = Gold.quiet,
                )
            }
            billingState.statusMessage?.let { StatusText(it, billingState.statusIsError) }
            Spacer(Modifier.height(16.dp))
        }

        Column(
            Modifier.fillMaxWidth().padding(horizontal = 24.dp).padding(bottom = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Only when plans continue below the fold.
            if (scroll.canScrollForward) {
                HorizontalDivider(color = Gold.line)
                Spacer(Modifier.height(12.dp))
            }
            if (chosen != null) {
                GoldButton(
                    when {
                        billingState.purchasing -> tr("Opening Google Play…", "Google Play खुल रहा है…")
                        chosen.hasFreeTrial -> tr("Start free trial", "मुफ़्त ट्रायल शुरू करें")
                        else -> tr("Get Pro", "Pro लें")
                    },
                    !busy, billingState.purchasing,
                ) { onSelectAndBuy(chosen) }
                Spacer(Modifier.height(8.dp))
                Text(
                    planTerms(chosen, hindi),
                    style = MaterialTheme.typography.bodySmall,
                    color = Gold.quiet,
                    textAlign = TextAlign.Center,
                )
            } else if (!billingState.loadingPlans) {
                GoldButton(tr("Try again", "फिर कोशिश करें"), true, false, onRetryLoadPlans)
            }
            if (rewardAvailable) {
                TextButton(onClick = onWatchAd, enabled = !busy, modifier = Modifier.heightIn(min = 48.dp), colors = ButtonDefaults.textButtonColors(contentColor = Gold.bright)) {
                    Icon(Icons.Rounded.PlayCircle, null, Modifier.size(20.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(tr("Watch an ad, $rewardMinutes min free", "विज्ञापन देखें, $rewardMinutes मिनट मुफ़्त"))
                }
            }
            val uriHandler = LocalUriHandler.current
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                FooterLink(tr("Restore", "पुरानी खरीद"), !busy, onRestore)
                FooterLink(tr("Terms", "शर्तें")) { runCatching { uriHandler.openUri("https://play.google.com/about/play-terms/") } }
                FooterLink(tr("Privacy", "गोपनीयता"), onClick = onOpenPrivacy)
            }
        }
    }
    }
}

@Composable
private fun RowScope.Benefit(icon: ImageVector, text: String, order: Int) {
    Column(Modifier.weight(1f).riseIn(order), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(46.dp).background(Gold.bright.copy(alpha = .12f), CircleShape).border(1.dp, Gold.bright.copy(alpha = .3f), CircleShape),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, null, Modifier.size(21.dp), tint = Gold.bright) }
        Spacer(Modifier.height(8.dp))
        Text(text, style = MaterialTheme.typography.labelLarge, textAlign = TextAlign.Center)
    }
}

/** The one thing to press. */
@Composable
private fun GoldButton(text: String, enabled: Boolean, loading: Boolean, onClick: () -> Unit) {
    val source = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick, enabled = enabled, interactionSource = source, shape = RoundedCornerShape(18.dp),
        color = Color.Transparent, contentColor = Gold.onGold,
        modifier = Modifier.pressScale(source, .97f).fillMaxWidth().alpha(if (enabled || loading) 1f else .5f),
    ) {
        Row(
            Modifier.background(Gold.brush).shineOnce(1300).heightIn(min = 56.dp).padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
        ) {
            if (loading) {
                CircularProgressIndicator(Modifier.size(18.dp), color = Gold.onGold, strokeWidth = 2.dp)
                Spacer(Modifier.width(10.dp))
            }
            Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun FooterLink(text: String, enabled: Boolean = true, onClick: () -> Unit) {
    TextButton(onClick, enabled = enabled, colors = ButtonDefaults.textButtonColors(contentColor = Gold.quiet)) {
        Text(text, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
private fun StatusText(code: String, error: Boolean) {
    val text = when (code) {
        BillingController.MSG_PENDING -> tr("Payment is pending. Pro opens once Google Play confirms it.", "भुगतान की पुष्टि बाकी है। पुष्टि होते ही Pro चालू हो जाएगा।")
        BillingController.MSG_BILLING_UNAVAILABLE -> tr("Google Play payment is not available. Sign in to the Play Store.", "Google Play का भुगतान उपलब्ध नहीं है। Play Store में साइन इन करें।")
        BillingController.MSG_PLAN_NOT_READY -> tr("The plan is still loading. Try again in a moment.", "प्लान अभी आ रहा है। थोड़ी देर में फिर कोशिश करें।")
        BillingController.MSG_RESTORED -> tr("Pro is active again.", "Pro फिर से चालू हो गया।")
        BillingController.MSG_NO_PURCHASES -> tr("No Pro purchase was found on this Google account.", "इस Google खाते पर Pro की कोई खरीद नहीं मिली।")
        BillingController.MSG_RESTORE_FAILED -> tr("Could not check with Google Play. Try again.", "Google Play से जाँच नहीं हो सकी। फिर कोशिश करें।")
        BillingController.MSG_UNVERIFIED -> tr(
            "Your purchase could not be verified. Tap Restore, or contact support with your order number.",
            "खरीद की पुष्टि नहीं हो सकी। ‘पुरानी खरीद’ दबाएँ या ऑर्डर नंबर के साथ सपोर्ट से संपर्क करें।",
        )
        else -> tr("The purchase was not completed.", "खरीद पूरी नहीं हो सकी।")
    }
    Text(
        text,
        Modifier.padding(top = 12.dp).fillMaxWidth()
            .background(if (error) Color(0xFF47211F) else Gold.card, RoundedCornerShape(12.dp)).padding(12.dp),
        style = MaterialTheme.typography.bodySmall,
        color = if (error) Color(0xFFFFB4AE) else Gold.text,
    )
}

/** The full price terms of one plan, including every introductory step. */
internal fun planTerms(plan: ProPlanOption, hindi: Boolean): String {
    if (plan.kind == PlanKind.LIFETIME) return if (hindi) "एक बार भुगतान, हमेशा के लिए" else "Pay once, keep forever"
    fun perPeriod(price: String, iso: String?): String {
        val period = ProCatalog.isoPeriodLabel(iso, hindi)
        return if (period.isEmpty()) price else "$price / $period"
    }
    val steps = plan.introductoryPhases.map { phase ->
        val count = phase.billingCycleCount
        val period = ProCatalog.isoPeriodLabel(phase.billingPeriodIso, hindi)
        when {
            phase.priceMicros == 0L -> (if (count > 1) "$count × $period" else period) + if (hindi) " मुफ़्त" else " free"
            count > 1 -> perPeriod(phase.formattedPrice, phase.billingPeriodIso) + if (hindi) " ($count बार)" else " ($count payments)"
            else -> perPeriod(phase.formattedPrice, phase.billingPeriodIso)
        }
    } + perPeriod(plan.formattedPrice, plan.billingPeriodIso)
    val price = steps.joinToString(if (hindi) ", फिर " else ", then ")
    val renewal = when {
        plan.kind == PlanKind.PREPAID -> if (hindi) "अपने आप दोबारा नहीं कटेगा" else "Does not renew"
        hindi -> "रद्द करने तक अपने आप जारी रहेगा"
        else -> "Renews automatically until you cancel"
    }
    return "$price\n$renewal"
}

@Composable
private fun PlanCard(plan: ProPlanOption, selected: Boolean, hindi: Boolean, onClick: () -> Unit) {
    val period = ProCatalog.isoPeriodLabel(plan.billingPeriodIso, hindi)
    val title = when (plan.kind) {
        PlanKind.YEARLY -> if (hindi) "सालाना" else "Yearly"
        PlanKind.MONTHLY -> if (hindi) "मासिक" else "Monthly"
        PlanKind.WEEKLY -> if (hindi) "साप्ताहिक" else "Weekly"
        PlanKind.PREPAID -> if (hindi) "$period का पास" else "Pass for $period"
        PlanKind.LIFETIME -> if (hindi) "हमेशा के लिए" else "Lifetime"
        PlanKind.SUBSCRIPTION -> period.ifEmpty { "Pro" }
    }
    val tag = when {
        plan.hasFreeTrial -> if (hindi) "मुफ़्त ट्रायल" else "Free trial"
        plan.savingsPercent != null -> if (hindi) "${plan.savingsPercent}% बचत" else "Save ${plan.savingsPercent}%"
        else -> null
    }
    Surface(
        modifier = Modifier.fillMaxWidth().selectable(selected, role = Role.RadioButton, onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = animateColorAsState(if (selected) Color(0xFF3A2D13) else Gold.card, label = "plan").value,
        contentColor = Gold.text,
        border = BorderStroke(if (selected) 2.dp else 1.dp, animateColorAsState(if (selected) Gold.bright else Gold.line, label = "planLine").value),
    ) {
        Row(Modifier.heightIn(min = 64.dp).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected, null, colors = RadioButtonDefaults.colors(selectedColor = Gold.bright, unselectedColor = Gold.quiet))
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                tag?.let {
                    Text(
                        it, Modifier.background(Gold.brush, CircleShape).padding(horizontal = 9.dp, vertical = 2.dp),
                        style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = Gold.onGold, maxLines = 1,
                    )
                }
            }
            Text(plan.formattedPrice, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}
