# Alpha device test record

## Alpha 1
Tester reported 9/9 smoke checks passed: relaunch, home/category navigation, search, product details, cart add/remove, address selection, checkout without payment, previous order history, and 5–10 minutes of normal use. Installation and login also reported successful. Whether both opt-in privacy patches were selected has not been confirmed; network-level privacy efficacy and real payments remain unverified.

## Alpha 2 candidates
- Reduce app haptic feedback: target classes2.dex, static helper a(Context), 5 registers; actual Vibrator.vibrate call observed.
- Reduce repeating Lottie animations: classes.dex setRepeatCount(int), 4 registers; ValueAnimator.setRepeatCount observed. Other pathways untouched.
- Hide app-rating dialog: classes2.dex quick-delivery dispatcher h(...), 37 registers; OPEN_APP_RATING_DIALOG case constructs BlinkitAppRatingDialogFragment. Insert return only before that construction, not at dispatcher entry.
- Rename app to Blinkit Patched: original binary manifest contains application and three launcher aliases with shared label resource; set literal label on these four elements. Fixed label for this alpha, custom option not yet implemented.

All new patches opt-in, exact build bound, runtime untested. Test individually before testing combined. Verify icon/launcher name, interaction vibration, animation completion, and other dialog behavior. Do not treat absent rating prompt as proof unless the same prompt is reproduced on stock. Keep authentication/payment/integrity behavior unchanged. No real purchase needed. Shopping UI, autoplay, theme, custom icon/splash and remaining roadmap not implemented.
