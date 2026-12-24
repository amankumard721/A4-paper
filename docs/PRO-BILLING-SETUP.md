# A4 Paper Typing Pro — Play Console Billing Setup Guide

This document lists the exact Google Play Console product identifiers and release checks wired into the app (`com.a4sizepaper.typing.texttopdf`).

## 1. Exact Product IDs to Create in Play Console

### Option A: Subscriptions (*Monetize with Play → Products → Subscriptions*)
Create **one subscription** with exact Product ID:
- **Product ID:** `lekhak_pro`
- **Name:** `A4 Paper Typing Pro`

Inside `lekhak_pro`, add Base Plans (all eligible plans appear automatically in the app):
1. **Base Plan ID:** `yearly` *(Best Value)*
   - Billing period: `1 year` (`Auto-renewing` or `Prepaid`)
   - Suggested India price: `₹299` / year
2. **Base Plan ID:** `monthly`
   - Billing period: `1 month` (`Auto-renewing` or `Prepaid`)
   - Suggested India price: `₹49` / month
3. *(Optional)* Add a **Free Trial** or **Introductory Offer** inside either base plan in Play Console — the app automatically detects eligible offers and shows *"Start free trial"* / intro pricing.

### Option B (Optional): Lifetime One-Time Purchase (*Monetize with Play → Products → In-app products*)
If you also want a one-time Lifetime option alongside Monthly/Yearly:
- **Product ID:** `lekhak_pro_lifetime`
- **Name:** `A4 Paper Typing Pro (Lifetime)`
- **Suggested India price:** `₹499` (or `₹399`)

> Note: You can publish with **only** `lekhak_pro` subscriptions (`monthly` + `yearly`), or both subscriptions and `lekhak_pro_lifetime`. The Paywall automatically displays whichever active products Play Store returns.

---

## 2. Which Features Are Gated as PRO vs Free

| Feature | Tier | Where |
| --- | --- | --- |
| A4 Paper Typing, Formatting, Tables & Images | **Free** | Home / Editor |
| Ready-made Templates | **Free** | Templates tab |
| Camera Scan to PDF & Image/Word/Excel to PDF | **Free** | Home / Scanner / PDF Tools |
| PDF Reader, Search, Copy Text, Save/Share/Print | **Free** | PDF Reader (`PdfScreen`) |
| **Edit PDF Text** (edit imported PDF text in A4 editor) | **PRO** | PDF Reader → More menu / Marking bar |
| **Annotate & Sign PDF** (pen, highlighter, eraser, save marked copy) | **PRO** | PDF Reader → Annotate FAB |
| **Merge, Split, Compress, Remove & Manage PDF Pages** | **PRO** | Home Quick Actions, PDF Tools, Reader menu |
| **100% Ad-Free Experience** (no banner, interstitial, or app-open ads) | **PRO** | Entire app |

---

## 3. Why Play Console Showed "Upload APK with BILLING Permission" / Empty Subscriptions

Google Play Billing (`com.android.billingclient:billing:9.1.0`) is now integrated into the app (`com.android.vending.BILLING` is merged automatically into the build).
1. Build a signed release AAB (`./gradlew :app:bundleRelease`) and upload it to **Internal Testing** (or Closed Testing) in Google Play Console.
2. Once uploaded, Play Console activates Subscriptions / In-app products creation for your app.
3. Add your Gmail under **Setup → License testing** in Play Console so you can test real Google Play purchase sheets without paying real money.

---

## 4. Play Store Policy & Data Safety Reminder

- **Merchant Account:** Make sure your Google Payments Merchant Profile (bank + tax/PAN details) is verified in Play Console before activating paid products.
- **Data Safety Form:** If you enable paid subscriptions/in-app products in Play Console, declare **Financial info → Purchase history** (Collected, Required when user purchases, Purpose: App functionality / Fraud prevention) handled through Google Play Billing.
- **Privacy Policy:** The in-app privacy dialog and `privacy-policy-repo/a4-paper-typing/index.html` must include the Google Play Billing disclosure before publishing an updated release.

## Purchase lifecycle and license testing

The app verifies purchases against the app's Play licensing key before acknowledging and granting access. A verified purchase keeps access available for up to 72 hours without Play validation. Restore purchase refreshes Play ownership. Play can auto-refund unacknowledged purchases. Manage or cancel opens Play's subscription management screen.

Use a license-testing account on an internal Play build for these cases.

| Case | Expected result |
| --- | --- |
| Approved purchase and a repeated callback | Pro activates and successful acknowledgment is deduplicated |
| Pending payment | Access begins after Play confirms payment |
| Declined payment or dismissed sheet | The purchase button becomes available again |
| Rotate, background-return or force-stop after purchase | Pro remains active and Play is queried on resume |
| Refund with revoke | Pro clears after Play returns the updated ownership |
| Restore after reinstall, with the same Play account | The active entitlement is restored |
| Offline after verified purchase | Subscription: the signed cache is honored for up to 72 hours. Lifetime: stays unlocked offline until Play reports a change |
