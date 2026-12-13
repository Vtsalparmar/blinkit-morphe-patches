# Validation

## Blinkit 0.0.1

Target: Blinkit 18.44.0, build 280180440, ARM64-v8a APKM. Morphe Manager 2.10.2; Patcher 2.8.2.

| Check | Result |
| --- | --- |
| Final device checklist | 15/15 reported passed |
| GitHub compilation | Passed |
| Search hint policy | 8 automated cases passed |
| Icon resources | 8 WebP hashes verified |
| MPP integrity | Archive and manifest verified |

Device checks covered patch selection, installation, original app name, toolbar alignment, settings labels, independent branding, support links, order history and search, animations and stability.

Approved source commit: `91101e145c68bc9edbae8be8d467dafa8af6cda1`.

Tested MPP SHA-256: `216efe46e2a0d2ff0f605e9858a3c5941332b7d09051543948e66db19831fdcb`.

Cross-device coverage, instrumented network/privacy testing, full security review, memory profiling and real payment transactions have not been independently established.

## Blinkit 0.0.2 development candidate

The exact tested Blinkit 18.44.0 ARM64 build 280180440 is marked supported instead of experimental in all seven compatibility declarations covering eleven selectable patches. No target expansion, hook changes, resource changes, preference changes or behavior changes. Gradle version and Settings subtitle updated to 0.0.2. CI generates patch metadata and checks every target, ABI, build number, experimental flag and opt-in default. Test local MPP import in Morphe Manager, exact APKM selection without experimental warning, all eleven patches, patching and installation, Settings subtitle and core app regression. Verify unsupported builds still warn. Public 0.0.1 stays unchanged pending approval. Release metadata generated in CI only, not manually edited.

### 0.0.2 packaging correction

The first CI artifact was a JVM-only MPP: generating the patch list after buildAndroid reran the jar task and overwrote the Android-ready file, removing classes.dex. Stage the Android-ready MPP before generating metadata, validate both DEX files and their checksums, and upload only the staged Android bundle. No patch implementation changes. Retest Manager loading and compatibility before publication.

### 0.0.2 release approval

Corrected candidate from run 48157941900 passed device detection, all eleven patches, compatibility warning removal, patching, installation, existing features and crash checks. User subsequently confirmed the experimental label was no longer visible and approved release. Final release changes only patch descriptions; source comparison and CI checks gate publication. The text-only final bundle has not been separately device-tested. The exact device-tested candidate SHA-256 was `5b87cf789d91a2eb74d63a44ba24366e33eeb6fce57e4d076de45bc0bb7d44c5`.

## Blinkit 0.0.3

User approved a naming-only follow-up release. Two patch titles and the bundle and Settings version strings change. Exact source comparison against published 0.0.2, metadata and Android DEX checks gate publication. Separate device testing has not been performed. Renamed patches may require reselection in Manager.


## Blinkit 0.0.4

Device-approved candidate: Alpha 37, commit `b09593a5459ed544947ad533bc9e2e3cc1f89a88`, workflow run 48633678195. Device tester confirmed the final glow and Order Again cart fixes. Candidate MPP SHA-256: `48dd6b78579fa3eec6ac2cd5eabd628b1ae81f894ff2e56a11a5794d6660fa03`. Candidate verified byte-for-byte against the downloaded artifact, including both DEX checksums and signatures. Stable preparation changes only patch descriptions, release tests, release configuration and documentation; runtime implementation remains frozen. The rebuilt release candidate may have a different hash and is not separately device-tested. Missing years are inferred from order sequence; available history may be incomplete. Independent cross-device, battery, performance and payment testing has not been performed. See candidate notes for technical details.

## Blinkit 0.0.5 development candidate (unreleased)

Changes are on the development branch only. Do not publish until the exact final MPP has passed device testing. Use the artifact matching the final commit and record its SHA-256 and successful CI run ID; the manual release workflow publishes that exact artifact, not a rebuild.

Device checklist:
- Sync on startup, interrupted network, retry, reopen, and multiple history pages; confirm old complete totals survive incomplete refresh.
- Compare order totals, dates and duplicate handling against native order history, including cancellation and available yearless cards.
- Same item count with different products/prices, rapid add/remove, offers and return from checkout; confirm subtotal agrees with native cart and that Order Again/Insights still have a working cart entry while sources update.
- Patch all 14, then settings without Custom app icon; confirm gallery and native icon behavior follow selection. Test original icon and approved choices with themed launchers.
- Refresh ON/OFF, foreground switching and native behavior restoration on 60/90/120 Hz displays.
- Check light/dark appearance, app navigation, checkout without payment, large fonts, TalkBack, and low-end device performance. Do not record private user data.

Full-year inference, account-switch UI handling and unknown-versus-zero display policy are unchanged by project decision. Actual device, network, battery and memory profiling remain pending.

Themed icon expectation: when both Custom app icon and Complete themed app icon support are selected, themed launchers use the original Blinkit monochrome glyph for the four custom artwork variants; normal-color launchers retain the exact approved artwork. Check all four custom choices in normal and themed modes, plus the themed-only and custom-only patch combinations. No new custom monochrome artwork was inferred from opaque images.

## 18.45.1 port candidate (unreleased; device verification required)

Target: Blinkit 18.45.1, build 280180451, ARM64-v8a APKM. Existing 18.44.0 approval does not apply to the new target. Verify all 14 patches on Morphe Manager 2.10.2 / Patcher 2.8.2. Check update installation from the old patched version with the same APK signing key, sign-in, Home and Profile, new Christmas icon and legacy seasonal launcher recovery, native Order Again, all cart variants and checkout, Insights automatic history sync, theme switching, optional updates, haptics and refresh rate. The Manager experimental flag is disabled to permit normal device testing and selection. This is not device approval. Do not publish until the exact non-experimental MPP is successfully patched, installed and tested by the maintainer.

### 18.45.1 glass navigation selection regression
Open Insights from Home, Order Again, Categories and Print. The existing native selection pill must spring to Insights; the prior tab must no longer retain the pill. Tap every native tab, use back, rapidly alternate tabs, and repeat with system animations disabled, dark theme and after rotation. Ensure native bar background, glass treatment, cart and other tabs are unchanged. The new hook feeds only the measured local View into the native spring geometry; it does not add a fake native tab or change selected models. Legacy indicator rendering is retained when glass mode is off. Device verification remains required.

### Insights tap feedback regression
Tap and hold Insights, release, cancel a drag outside its bounds, and alternate with native tabs. No independent rectangular or circular ripple/flash should appear on Insights; only the existing native moving selection pill should animate. Confirm touch and accessibility activation remain functional.
