# vts:) patches — Blinkit 0.0.1 (unofficial)

Experimental Morphe patches for the supplied Blinkit 18.44.0 ARM64 build 280180440. Not affiliated with Blinkit or Morphe. Original APK not distributed. All patches opt-in. Preserve original animations; no auth, payment, integrity or order tracking changes.

## Alpha 5 candidate

- Reduce nonessential analytics: five named AppsFlyer marketing/browsing events at two app wrappers; not all tracking.
- Hide app-rating dialog: existing verified branch, efficacy not reproduced.
- Disable optional update reminders: only Blinkit OPTIONAL Play Store prompt entry; mandatory and rollback unchanged.
- Custom app name: string option, app plus launcher aliases.
- Custom app icon: custom hex colors or original/HFS/Diwali presets; same appearance for all three aliases. Arbitrary photo import not available in this candidate.
- Complete themed app icon support: add stock monochrome to HFS pair; other four already have it.
- AppsFlyer advertising identifier opt-out (existing independent optional patch).
- Reduce app haptic feedback (existing independent optional patch, previously device-tested).

Automatic pricing and separate calculator launcher removed per tester request. Alpha 4.1 applied and installed, but no pricing label visible. See docs/device-tests.md. Alpha 5 requires build, device and feature-specific validation.

## Alpha 6 candidate

Alpha 5 tester reported 35/36 pass; scrolling not verified. Retains all eight Alpha 5 patches and adds two independent opt-in video comfort patches: Mute shopping videos by default and Show shopping video controls. Exact getter fields and Compose conversion call sites inspected in the supplied APK. Configured videos only; null configurations and other renderers not covered. No autoplay, looping, speed, animation or transactional changes. Device testing pending.

## Alpha 6.1 candidate

Two additional opt-in patches: Prefer 120 Hz refresh rate (same resolution, best supported rate up to 120 Hz, OS may override); In-app icon picker (profile button, Android 13+, switch patch-selected icon or bundled HFS/Diwali, restore automatic behavior). Custom HEX and PNG are not runtime options. Existing animations and transaction logic untouched. Device testing pending.

## Alpha 7 candidate

Replace the missing in-app icon button with a centralized Settings entry in Profile, using direct legacy/Compose initialization hooks and a legacy layout-specific button. Internal Settings activity (not exported, no launcher). Includes actual patch-selection metadata, bundled icon picker and live high-refresh preference. All other options are patch-time only; no false switches. Retains 12 selectable patches. Device test required.

## Alpha 8 candidate

Remove custom app name; 11 selectable patches remain. Replace floating Profile Settings with a native Compose header component inserted into the profile list after profile_header, or first position if absent. Local action is intercepted only at the exact settings marker and only opened from profile activities. Legacy profile uses an inline row before its RecyclerView. Settings redesigned with original Okra fonts and compact rows, live video/haptic/refresh switches, bundled icon picker and details page. Other controls remain patch-time. Native component requires a suitable live header template; if unavailable, original list is unchanged. Device verification pending.

## Alpha 9 candidate

Retains Alpha 8 native Profile Settings and all 11 selectable patches. In Settings → Custom icon, preview and select four user-approved designs from the first icon batch: Midnight Gold (1), Grocery Classic (2), Rose Minimal (4), Festive Glow (5). Original options available below; selection changes only the app's own launcher aliases atomically on Android 13+. Existing selection indices preserved. Actual WebP assets (128×128, compressed from approved artwork) bundled, not redrawn. New artwork uses static launcher resources; stock themed/adaptive icon support retained for original choices, but the four custom designs do not have separate themed layers. Device application and resource compilation remain to be verified. Product detail video controls reported missing in Alpha 8; no unverified broad player hook introduced.

## Alpha 10 candidate

Fixes the reported nested white circle and small custom icon by using four 216×216 border-free adaptive icon foregrounds generated from the original approved designs. Separate color background and adaptive mask XML, existing alias IDs and icon choices unchanged. The Settings page, legacy row, patch details and icon gallery follow Blinkit's effective light/dark choice, including System Default. New optional patch `Default to system appearance` changes only the missing `is_follow_system` boolean fallback from false to true. Existing explicit selections are preserved. Total 12 selectable patches. No new custom monochrome, product video or runtime privacy features; existing patches retained. Build and actual device testing pending.

## Alpha 10.1 hotfix
Replace new color-table values with four file-based solid-color drawable backgrounds to address ARSCLib's undefined color entry during full APK resource rebuild. Adaptive foregrounds and all other Alpha 10 functionality unchanged. Actual patching must be retested.

## Alpha 11 candidate

Custom icon gallery now uses a rounded, fully themed custom dialog with native-style fixed header/footer, dedicated Cancel/Apply icon buttons, and selection/window animations. Profile and patch Settings activity transitions are scoped to those screens; OS reduced-motion setting respected. Both video patches and their in-app controls removed; original video playback untouched. New optional `Order Again opens order history` patch intercepts only the explicit Home bottom-tab click matching exact visible Order Again title and calls the existing login-required Your orders route; normal tab behavior remains fallback. Native history opens as a separate screen, not a fabricated or embedded duplicate list. 11 selectable patches. Device testing required.

## Alpha 12 candidate

Replaces the Alpha 11 Order Again activity shortcut with an in-tab native fragment substitution. The original tab selection, fragment manager, cache, lifecycle, and navigation remain in control. Exact original authenticated order-history model is resolved via the stock model resolver and only expected history endpoints and fragment classes accepted; if login or model checks fail, use stock fragment. Closing transitions on Profile and Settings use a single 150 ms outgoing translation, no incoming fade. Opening transitions and gallery unchanged. Device verification required, including logout/account changes and repeat tab switching.

## Alpha 13 candidate
Fix the Alpha 12 history URL validation to accept the exact original login-required widgetized order_history deeplink in addition to previously accepted native layout paths. Original APK's widgetized resolver passes the complete route into ApiParams, whose getUrl returns the field directly. Retain native fragment factory and existing account/model checks, no new network client or login bypass. Add local session-only stage diagnostics to Patch details (fixed status text only, never account or order data). Keep the proven opening transitions and remove the custom closing override, allowing the original theme/Android to handle close and predictive back. Device verification required.

## Alpha 13.1 hotfix
Alpha 13 device feedback confirms native history in Order Again with bottom navigation retained. Apply a dynamic top inset only to the marked embedded history root view (legacy or Compose); preserve native margins, bottom navigation and standalone Profile history. Restore a 220 ms full-width outgoing slide for Profile close on Android 34+, leaving proven opening and Settings close unchanged. Actual device rendering and frame smoothness still require verification. Search placeholder and order-history data/rendering logic unchanged.

## Alpha 13.2 release candidate
Alpha 13.1 tester reports layout and animation fixes working. Rename the native Profile entry and internal title to Patches Settings, remove Patch details and explanatory footer (retain unofficial version row and functional controls). Stop the exact grocery-order/e-gift-card rotating hint pair at native Compose and legacy presentation binding, using a single fixed grocery hint; all other search animations, actions and endpoints preserved. Remove unused calculator code/tests and replace outdated CI calculator test with scoped hint policy tests. All 11 opt-in patches retained. This is not the final release: verify actual patching, search behavior, regression and account/session isolation on device.

## Blinkit 0.0.1 — first release build

Independent vts:) patches for use with Morphe. Not affiliated with Blinkit or the Morphe project. The app name remains Blinkit. Supported target: original Blinkit 18.44.0, build 280180440, ARM64 APKM; Morphe Patcher 2.8.2. All eleven opt-in patches and tested behavior retained. Settings has a centered drawn back icon, single-line refresh and haptic toggles, independent branding, and user-initiated GitHub/Telegram links. The refresh toggle requests the highest supported same-resolution rate up to 120 Hz; Android/device policies may override it. Community support: https://t.me/vtspatches. GitHub: https://github.com/Vtsalparmar/blinkit-morphe-patches. Release version 0.0.1; release title Blinkit 0.0.1. Build and verify on development branch before publishing a release. No original APK distributed.
