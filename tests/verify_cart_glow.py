from pathlib import Path
base=Path("extensions/extension/src/main/java/dev/vtsal/blinkit/extension")
glow=(base/"CartPillGlow.java").read_text()
cart=(base/"LiveCartValue.java").read_text()
patch=Path("patches/src/main/kotlin/dev/vtsal/blinkit/patches/LiveCartValuePatch.kt").read_text()
assert "pillCall.startRegister == 2 && pillCall.registerCount == 6" in patch
assert "pillBackground.index to glowHook" in patch
assert glow.count("drawContent.invoke(draw)")==1
assert 'getField("a").get(null)' in glow
assert "Paint.Style.STROKE" in glow and "Paint.Style.FILL" not in glow
assert "canvas.clipRect(0,0,w,h)" in glow
assert "v.getOverlay().remove(halo)" in glow
assert "now-lastComposeDraw>90" in glow
assert "ValueAnimator.areAnimatorsEnabled()" in glow
assert "CartPillGlow.bindLegacy(view)" in cart
assert "old.amount!=null&&snapshot.amount!=null" in cart
assert all(x not in glow for x in ["getDecorView","WindowManager","setBackground(","setPadding(","setLayoutParams("])
print("Cart border-only drawing, exact modifier, lifecycle and bounded pulse source guards passed")
