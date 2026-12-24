# Fix list — A4 Paper Typing 2.0.4 (code 17)

Review of the uncommitted working tree (28 modified files + new `scannerpdf/`, `billing/`, `ProPaywallSheet.kt`, `PdfImageCompression.kt`, `LegacyWordReader.kt`).
Build evidence at time of review: `:app:compileDebugKotlin` OK, `:app:testDebugUnitTest` OK, `:app:lintDebug` OK (115 issues; 28 are only "newer version available"). Nothing was run on a device or emulator.

Priority legend: **P0** release blocker (data loss / broken core / privacy) · **P1** must fix before Play upload · **P2** should fix · **P3** cleanup, tests, docs.
Tick items as they land. Every item names the file and the concrete change, so it can be worked without re-deriving the analysis.

---

## P0 — release blockers

- [x] **F1 · Rename silently replaces an existing file (data loss).**
  [`SuiteHomeScreen.kt:1167`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/scannerpdf/screens/SuiteHomeScreen.kt#L1167)
  `File(src.parentFile, "$cleanInput.${src.extension}")` + `renameTo(dst)`; POSIX `rename(2)` replaces the target without a prompt, so renaming `A.pdf` to `B.pdf` destroys `B.pdf`.
  Fix: if `dst.exists()`, refuse or auto-suffix ` (2)`; use `Files.move(staged, dst)` only after that check. The result screen already guards this ([`SuiteToolResultScreen.kt:253`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/scannerpdf/screens/SuiteToolResultScreen.kt#L253)) — copy that pattern.

- [x] **F2 · Scanned pages ignore EXIF orientation → sideways PDFs.**
  [`SuiteScannerOcrScreen.kt:1058`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/scannerpdf/screens/SuiteScannerOcrScreen.kt#L1058)
  `decodeSampledBitmap` is plain `BitmapFactory.decodeFile`; the package has no `ExifInterface` and no `ImageCapture.setTargetRotation(display.rotation)` (verified by grep). CameraX writes rotation in the JPEG EXIF tag, so review preview and every exported page are rotated ~90° on most phones.
  Fix: set `targetRotation` from the display when building `ImageCapture` ([`:670`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/scannerpdf/screens/SuiteScannerOcrScreen.kt#L670)), and/or apply EXIF rotation in `decodeSampledBitmap`. Also mirror-correct the front camera.
  Verify: one back-camera and one front-camera scan on a physical device.

- [x] **F3 · Multi-select delete has no confirmation.**
  [`SuiteHomeScreen.kt:297`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/scannerpdf/screens/SuiteHomeScreen.kt#L297)
  The Delete button immediately calls `deleteDocumentFile` for every selected path. Single-file delete (`:1182`) does ask. One mis-tap destroys many imported documents.
  Fix: route multi-delete through the same `PremiumModalDialog` confirmation, listing the count.

- [x] **F4 · Camera is bound to the Activity and never unbound.**
  [`SuiteScannerOcrScreen.kt:663-679`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/scannerpdf/screens/SuiteScannerOcrScreen.kt#L663-L679)
  Binding happens in the `AndroidView` factory; there is no `DisposableEffect` `onDispose` that calls `provider.unbindAll()`. In this single-Activity app the Activity stays RESUMED after leaving the scanner, so the camera stays open (privacy indicator, battery, camera busy for other apps).
  Fix: remember the `ProcessCameraProvider`, `unbindAll()` in `onDispose`, or bind to a lifecycle that stops with the screen.

---

## P1 — security, privacy, correctness

- [x] **F5 · Pro entitlement is an unverified plaintext boolean.**
  [`BillingController.kt:66`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/billing/BillingController.kt#L66)
  `hasPlayEntitlement = prefs.getBoolean("has_pro", false)`; no `purchase.signature`/`originalJson` check anywhere in the file (acknowledgment is implemented correctly at `:481-493`).
  Fix: verify signature against the Play Console RSA key in `ProCatalog` (unit-testable), store `verifiedAt` and fail closed after ~3 days offline. Client-only is still bypassable, but today it is zero effort.

- [x] **F6 · Billing calls have no timeout and `purchasing` can stay true forever.**
  [`BillingController.kt:234`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/billing/BillingController.kt#L234), [`ProPaywallSheet.kt:349`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/ui/ProPaywallSheet.kt#L349)
  `ensureConnected`/`queryPurchasesAsync`/`queryProductDetailsAsync` suspend with no `withTimeout`; if the `PurchasesUpdatedListener` callback is lost (rotation, Play process death) the CTA and Restore stay disabled. `refreshPurchases` never clears `purchasing`.
  Fix: `withTimeout(10_000)` on each suspend call, and reset `purchasing = false` at the start of `refreshPurchases` and on resume.

- [x] **F7 · Resume-time sync can revoke a just-granted purchase.**
  [`MainActivity.kt:48`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/MainActivity.kt#L48)
  `onPostResume` → `refreshPurchases` → `queryPurchasesAsync` is eventually consistent; an early `OK` + empty list writes `has_pro = false` right after the listener granted Pro.
  Fix: keep a "granted within last 30 s" guard before any clearing write. Verify on device.

- [x] **F8 · Hindi watermark / added text crashes (WinAnsi font).**
  [`PdfToolkitEngine.kt:326`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/scannerpdf/pdf/PdfToolkitEngine.kt#L326)
  `PDType1Font.HELVETICA_BOLD` + `showText()` cannot encode Devanagari → `IllegalArgumentException` for the default use case of a Hindi-first app.
  Fix: reuse the bitmap-text fallback that `applyTextEdits` already has (`:524`) for watermarks and `ADD_TEXT`, or embed a Unicode font.

- [x] **F9 · `imagesToPdf` builds pages from raw pixels and decodes unbounded.**
  [`PdfToolkitEngine.kt:172`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/scannerpdf/pdf/PdfToolkitEngine.kt#L172)
  `PDPage(PDRectangle(bmp.width, bmp.height))` turns a 4000×3000 photo into a 4000×3000 **pt** (~55 inch) page, and `decodeFile` without `inSampleSize` is ~48 MB ARGB per image.
  Fix: `inJustDecodeBounds` + `inSampleSize` cap (~2000 px), then scale into an A4 `PDRectangle` (or a chosen page size).

- [x] **F10 · "Lock PDF" accepts an empty password and reports success.**
  [`SuiteToolsScreen.kt:480`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/scannerpdf/screens/SuiteToolsScreen.kt#L480) (validation at `:486` covers only `TEXT_TO_PDF`), [`PdfToolkitEngine.kt:150`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/scannerpdf/pdf/PdfToolkitEngine.kt#L150)
  Fix: require a minimum length (e.g. 4) for LOCK/UNLOCK before running.

- [x] **F11 · External "open with" hijacks the current screen (singleTask).**
  [`AndroidManifest.xml:32`](../app/src/main/AndroidManifest.xml#L32), [`AppScreens.kt:160-180`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/ui/AppScreens.kt#L160-L180)
  `launchMode="singleTask"` plus the external-document effect means a file opened from another app switches `screen` to `suite_viewer`/`suite_office` from wherever the user is. No flush/confirm before the switch was found.
  Fix: if a document is currently open with unsaved state, confirm first (or defer the request); otherwise revert to the default launch mode.

- [x] **F12 · Temp files are never deleted on success.**
  `selected_photo_*` ([`CustomGalleryPickerSheet.kt:62`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/scannerpdf/components/CustomGalleryPickerSheet.kt#L62)), `scan_*`/`final_scan_*`/`id_combined_*` ([`SuiteScannerOcrScreen.kt:616`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/scannerpdf/screens/SuiteScannerOcrScreen.kt#L616), `:1086`), `insert_*` ([`SuitePdfPageManagerScreen.kt:84`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/scannerpdf/screens/SuitePdfPageManagerScreen.kt#L84)), `unlocked_*` ([`SuiteModals.kt:481`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/scannerpdf/components/SuiteModals.kt#L481)).
  Fix: one session cache dir per flow (`cache/scan-session-<id>/`), delete after the PDF is written and in `onDispose`/error paths. 40 shared photos can be 200 MB+ otherwise.

- [x] **F13 · PDF tools save in place with no atomic replace or output guard.**
  [`PdfToolkitEngine.kt`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/scannerpdf/pdf/PdfToolkitEngine.kt) `save(output)` at `:119,156,164,181,236,294,335,532,558`
  A process death mid-save corrupts the previous result; an `input == output` caller silently truncates the source.
  Fix: `require(input != output)` in every engine entry point, write to `<name>.tmp`, then `Files.move(REPLACE_EXISTING)`.

- [x] **F14 · MLKit recognizers are created per capture and never closed; OCR runs on every capture.**
  [`SuiteScannerOcrScreen.kt:256,316,318`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/scannerpdf/screens/SuiteScannerOcrScreen.kt#L316-L318), `SuiteToolsScreen.kt:164`, `SuitePdfTextEditorScreen.kt:134`
  Fix: one recognizer per screen in `remember` + `close()` in `DisposableEffect`; run text recognition only when the capture mode is OCR/import, not for every scan.

---

## P2 — robustness and UX

- [x] **F15 · Non-ASCII (Hindi) file names get flattened.**
  [`DeviceDocRepository.kt:232`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/scannerpdf/data/DeviceDocRepository.kt#L232) `Regex("[^a-zA-Z0-9._ -]")` → `मेरा दस्तावेज़.pdf` becomes `______ _____.pdf`. Use `[^\p{L}\p{N}._ -]`.

- [x] **F16 · Unknown extension is imported as `.pdf`.**
  [`DeviceDocRepository.kt:243-250`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/scannerpdf/data/DeviceDocRepository.kt#L243-L250) falls through to `"pdf"` for any other MIME → later fails with a PDF parse error. Reject unknown types with a clear message, or route to TXT.

- [x] **F17 · Back during scan review throws away all captures.**
  [`SuiteScannerOcrScreen.kt`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/scannerpdf/screens/SuiteScannerOcrScreen.kt) has no `BackHandler`; add confirm-discard in review mode, and go back to camera instead of home.

- [x] **F18 · Preview re-renders on every slider tick.**
  [`SuiteScannerOcrScreen.kt:353,562-573`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/scannerpdf/screens/SuiteScannerOcrScreen.kt#L562-L573) — dragging brightness spawns overlapping 1600 px decode+transform jobs. Debounce with `snapshotFlow`/`collectLatest`, or apply brightness/contrast in the painter.

- [x] **F19 · Signature strokes overwrite each other (stale closure).**
  [`SuiteScannerOcrScreen.kt:456,464`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/scannerpdf/screens/SuiteScannerOcrScreen.kt#L456-L464) — `pointerInput(safeIdx)` closes over `cur`; the second stroke writes `cur.copy(...)` from the old snapshot. Read `scannedPages[safeIdx]` inside the callback.

- [x] **F20 · Renderer built inside `remember` (ANR + state write in composition).**
  [`SuitePdfPageManagerScreen.kt:102-116`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/scannerpdf/screens/SuitePdfPageManagerScreen.kt#L102-L116) and `SuitePdfTextEditorScreen.kt:90`, plus viewer bitmaps never recycled (`SuitePdfViewerScreen.kt:1204`).
  Fix: build in `LaunchedEffect` + `withContext(IO)` with a loading state; recycle page bitmaps in `onDispose`.

- [x] **F21 · Print ignores the selected page range; PDF→Word overwrites.** `SuitePdfViewerScreen.kt` print adapter always prints all pages; `:909` writes `<name>.docx` over an existing same-stem file.

- [x] **F22 · Manifest cleanup (44 of the 115 lint issues).**
  [`AndroidManifest.xml:159`](../app/src/main/AndroidManifest.xml#L159) `mimeType="*/*"` makes the "PDF Reader" alias match `.pptx/.txt` too; `:144` `BROWSABLE` on a `content` scheme is meaningless; `pathSuffix` (`:79-92,118-135`) needs API 31 while `minSdk` is 26 → ignored on Android 8–11; Word and Excel filters are literally duplicated (`:79-92` twice).
  Fix: one filter per alias, keep only `pathPattern`, drop `pathSuffix`, drop `BROWSABLE`, replace `*/*` with the concrete types. Lint should drop to ~70.

- [x] **F23 · `largeHeap="true"` is a band-aid.** [`AndroidManifest.xml:17`](../app/src/main/AndroidManifest.xml#L17) — remove it once F9/F20 decode caps are in; keeping it hides OOM instead of fixing it.

- [x] **F24 · FileProvider exposes the whole cache.** [`file_paths.xml`](../app/src/main/res/xml/file_paths.xml) `<cache-path name="cache" path="."/>`. Narrow to a dedicated subdir used for sharing.

- [x] **F25 · Ad retries on NO_FILL.** [`AdsController.kt:63-67`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/ads/AdsController.kt#L63-L67) retries (15 s → 120 s) on any failure; a `NO_FILL` (code 3) is not an error and aggressive retry burns quota / risks invalid-traffic flags. Branch on `LoadAdError.code` and back off much longer (or not at all) for no-fill.

- [x] **F26 · Paywall compliance and a11y.** [`ProPaywallSheet.kt`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/ui/ProPaywallSheet.kt): add Terms link next to Privacy, a "manage/cancel subscription" link, use Play's localized product titles (plan names are hardcoded), render subscription offers verbatim (`isoPeriodLabel` can print `P1Y6M`), and give the plan cards `selectable`/selected semantics so TalkBack announces the choice.

- [x] **F27 · Dead code from the Pro/ads work.** `ADMOB_APP_OPEN_ID` in [build.gradle.kts](../app/build.gradle.kts) is no longer referenced anywhere; `pendingSuccessAction` in `BillingController` is never populated; `SuiteHomeScreen.kt:1244` `val out` unused; "PDF to Image" and "PDF to Long Image" are the same action; `rotationDeg % 360` can be negative.

- [x] **F28 · Carry-over items from the previous review (still open).**
  Zoom re-render capped at 1600 px ([`PdfContinuousReader.kt:142`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/ui/PdfContinuousReader.kt#L142)); `state.layoutInfo` read in composition ([`:150`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/ui/PdfContinuousReader.kt#L150), still lint-flagged); `null == null` leak in the post-save ad condition ([`AppScreens.kt:748`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/ui/AppScreens.kt#L748)); `readerBanner?.invoke(true)` ignores hidden controls ([`PdfScreen.kt:709`](../app/src/main/java/com/a4sizepaper/typing/texttopdf/ui/PdfScreen.kt#L709)); ACTION_EDIT imports a copy and never writes back; `LegacyWordReader` has no test and aborts instead of truncating at the 20 000-paragraph cap.

---

## P3 — tests and docs

- [ ] **F29 · Tests for the new subsystems.** `scannerpdf/` is ~7 900 lines with zero unit tests (only `ProCatalogTest`, `AdsRequestGateTest` and one instrumented smoke test exist). Highest value first: `PdfToolkitEngine` round-trips (split/remove/rotate/lock/watermark/compress, and the `input == output` guard), `DeviceDocRepository` naming/collision/`importUriDetailed` rejection, the rename/delete guards from F1/F3, and the pure parts of the OCR pipeline (transform, page ordering).
- [x] **F30 · `evaluatePurchases` tests.** PENDING filtered, unknown product ignored, LIFETIME preferred over SUBS, empty → inactive, revoke → false, double-delivery ack dedupe. Make it testable by taking a `PurchaseSnapshot` instead of the final `Purchase` (same trick already used for `SubscriptionOfferSnapshot`).
- [x] **F31 · Docs.** [`README.md:3`](../README.md#L3) still says 1.7.1 (12) — app is 2.0.4 (17), and the feature list has no scan suite, OCR, Pro, `.doc`, PPTX/TXT. [`ADS-SETUP.md:7`](../docs/ADS-SETUP.md#L7) still claims no interstitial/app-open ads. [`SCANNER-IMPLEMENTATION.md`](../docs/SCANNER-IMPLEMENTATION.md) describes the deleted MLKit document-scanner activity. [`PRO-BILLING-SETUP.md`](../docs/PRO-BILLING-SETUP.md) says `billing-ktx` but the build uses `billing`, and it omits acknowledgment/auto-refund, restore, and the license-tester matrix (declined card, PENDING, refund → revoke). Add one doc for the in-app scan suite.
- [x] **F32 · Repo hygiene.** `artifacts/` (255 MB of APKs, ignored by `*.apk`) and `artifacts/A4-home-dark-theme-source.zip` (untracked) should be ignored as a directory or moved out of the repo; two 110 MB debug APKs sit at the repo root.

---

## Verify on a physical device (cannot be proven from source)

1. Scan orientation: back camera + front camera, portrait and landscape (F2).
2. Leave the scanner screen and confirm the camera indicator turns off (F4).
3. Buy Pro with a license tester, then force-stop / rotate / background-return and confirm Pro is not revoked (F5/F7).
4. Banner appears on Home, Documents, PDF reader and scanner only when visible; nothing on Pro (F25).
5. Open a PDF/DOCX from Files while an unsaved document is open (F11).
6. Lock a PDF with a 4+ char password and confirm it prompts on open (F10).

## Suggested order

1. F1, F3, F4, F2 (data loss / privacy / core scanning) — smallest diffs, biggest risk removed.
2. F10, F9, F8, F12, F13 (destructive PDF tools) — one pass over `PdfToolkitEngine`.
3. F5, F6, F7 (billing correctness and security) — needs a Play test-account round.
4. F11, F14, F15, F16 (integration and leaks).
5. F22, F23, F24 + F28 (manifest, lint, carry-overs).
6. F29, F30, F31, F32 (tests and docs) — start F29 alongside step 1 so the fixes ship with tests.

## Implementation follow-up

Checked items have their source changes in place. The real-phone checks above still apply.

F28 has the reader, ads, copy semantics and legacy truncation changes. Legacy DOC fixtures verify Windows-1252 and Hindi text and the 20,000-paragraph limit. F29 adds regression coverage for PDF outputs and printing, plus Android smoke coverage for names, compression, EXIF and watermarking. The full device test matrix still needs execution.

- Existing filenames are protected during rename and tool exports. Bulk delete asks for confirmation. PDF outputs use staged files and a new filename when the requested path is taken.
- Capture releases CameraX when the camera view leaves composition. Image processing applies EXIF orientation and bounds bitmap allocations. OCR runs when selected, and the scanner and OCR tools release their recognizers.
- External PDF, Word and Excel entry points keep the editor open until the user confirms the switch and pending edits are saved. Office and PDF markup operate on copies. New PDF passwords require four characters. Unlock still accepts short passwords used on existing files.
- Print writes only selected pages. The paywall shows Play product details and a manage/cancel link. Billing validates signed purchases and defers clearing a new entitlement while Play ownership updates.
- The real-phone checks above remain the device verification list. Automated coverage includes PDF split and page edits, collision protection, password handling, selected print ranges, and Play purchase signature and acknowledgment behavior.

## Build verification

- Version 2.0.4 (17), package com.a4sizepaper.typing.texttopdf, built as a debug APK and R8-enabled Play upload bundle.
- 60 unit tests passed, one skipped, and Android lint completed with zero errors and 69 warnings.
- Verified APK signature and ZIP alignment, expected Play upload certificate, and 16 KB ELF LOAD alignment of all 10 arm64 and x86_64 libraries. The merged release manifest has no broad storage or photo-access permission.
- The APK installed on the emulator. Android resolved PDF, Word, Excel and TXT to the expected activities. Instrumented smoke tests could not complete because process startup timed out while Android was reading DEX. System Settings also timed out on the same emulator.
- The connected phone had production 2.0.1 from Google Play. The new build's camera, complete Open With flow, Android Print, live ads and Play license-purchase tests remain to be run on the phone with a Play-signed test install.
