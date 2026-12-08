# Alpha device test record

## Alpha 1
Tester reported 9/9 smoke checks passed: relaunch, home/category navigation, search, product details, cart add/remove, address selection, checkout without payment, previous order history, and 5–10 minutes of normal use. Installation and login also reported successful. Whether both opt-in privacy patches were selected has not been confirmed; network-level privacy efficacy and real payments remain unverified.

## Alpha 2 candidates
- Reduce app haptic feedback: target classes2.dex, static helper a(Context), 5 registers; actual Vibrator.vibrate call observed.
- Reduce repeating Lottie animations: classes.dex setRepeatCount(int), 4 registers; ValueAnimator.setRepeatCount observed. Other pathways untouched.
- Hide app-rating dialog: classes2.dex quick-delivery dispatcher h(...), 37 registers; OPEN_APP_RATING_DIALOG case constructs BlinkitAppRatingDialogFragment. Insert return only before that construction, not at dispatcher entry.
- Rename app to Blinkit Patched: original binary manifest contains application and three launcher aliases with shared label resource; set literal label on these four elements. Fixed label for this alpha, custom option not yet implemented.

All new patches opt-in, exact build bound, runtime untested. Test individually before testing combined. Verify icon/launcher name, interaction vibration, animation completion, and other dialog behavior. Do not treat absent rating prompt as proof unless the same prompt is reproduced on stock. Keep authentication/payment/integrity behavior unchanged. No real purchase needed. Shopping UI, autoplay, theme, custom icon/splash and remaining roadmap not implemented.

## Alpha 2 results
Tester reports PASS on all six patches applied, installation, launcher rename, login/homepage, reduced haptics, normal animations, search/cart/checkout and no crash/freeze. Rating suppression and privacy effectiveness still need targeted verification. Tester explicitly requests preserving original animations. Remove Lottie repeat cap in Alpha 3 and use original APKM as input.

## Alpha 3 test plan
Enable Smart shopping tools and other desired opt-in patches. Check original Blinkit launcher and separate Smart Shopping launcher entry. Launch tools; compare ₹30/500 ml with ₹56/1 L (₹60/L vs ₹56/L), discount ₹200 to ₹150 (25%), budget ₹1000/₹850 (₹150 remaining), price ₹100 to ₹80 (20% drop). Test mixed units and zero quantity rejection. Check stock animations, original login, search, cart and checkout without purchase. Manual calculator only, no data auto-import, no payment change. New feature requires device validation.

## Alpha 3 launcher defect / Alpha 3.1 candidate
Tester sees Smart Shopping in app drawer, but tapping it foregrounds normal Blinkit, including when Blinkit is already running. Calculator screen inaccessible. Alpha 3 manifest omitted independent task affinity and launch mode. Alpha 3.1 gives the calculator a distinct task affinity and singleTask mode with reparenting disabled; original Blinkit activities and animations unchanged. This addresses a plausible Android task-reuse cause, not yet proven on the tester's launcher. Verify with Blinkit open, after removing both tasks from Recents, and after switching between icons. If launcher still sends wrong component, investigate explicit in-app entry. Automatic product-card integration remains pending.

## Alpha 3.1 results
18/23 checks PASS, including patch/install, launcher rename, Smart Shopping opening independently, login/home/category/search/product/cart/address/checkout without payment/history, original animations, reduced haptics, relaunch, stability. Five manual calculations not verified. Tester requests automatic in-app features only, no manual input or separate launcher. Privacy and rating efficacy still unverified.

## Alpha 4 candidate
Original APK bundle/base SHA256 confirmed again. Inspected four Compose card mapping methods: horizontal (25 registers), small (45), unbounded (47), vertical aspiration v3 (46). Each uses card v0, UnitOfMeasureData.f() title, and immediate TextData converter. Insert a UI-only label copy after title move-result before converter. Reflectively read priceContainer.price.title.text and mrp.text; accept strict single quantity and numeric price; copy style and base metadata. Never change original model, cart or server values. No launcher activity in patch. Tests: search 500 ml milk, 1 kg rice, 250 g item, multi-pack and loose-weight items; check actual label and arithmetic, clipping, scrolling, login, checkout without paying, original animations, absence of extra launcher. Other card formats and advanced shopping integrations pending.

## Alpha 4.1 matcher hotfix
Tester reported Alpha 4 patch application failed at horizontal renderer: expected one quantity converter, found zero. Re-inspected original APK (bundle SHA-256 d433a0655859ad21a3cdd37d34ccfc6a52541c5b4a01733a3453b41897d83c04). Horizontal quantity getter at code-unit 55, move-result-object v3 at 58, goto +2 at 59, null fallback move-object v3,v2 at 60, converter at 61. Original matcher incorrectly expected immediate converter. Corrected horizontal match to require that precise branch shape and inject after move-result, before goto; null fallback unchanged. Other three mapper patterns remain immediate. Local DEX inspection reproduced revised pattern and found exactly one hit per method: horizontal injection code-unit 59, small 203, unbounded 977, vertical aspiration 220. Static matcher verification only; actual Morphe patch application and visual rendering remain pending. No animation changes or payment/model mutation.

## Alpha 4.1 device results
21/30 checks passed: all six patches applied, horizontal matcher error resolved, installation, rename, separate launcher removed, original price unchanged, no clipping, login/home/category/search/details/cart/address/checkout without payment/order history, stock animations, reduced haptics, smooth scrolling/relaunch/stability. Nine pricing checks not verified; tester reports no visible pricing enhancements and no longer considers them necessary. Compilation and patch application do not establish UI functionality. Pause pricing work and await user selection of practical high-feasibility alternatives; preserve all animations. Privacy and rating suppression remain unverified.
