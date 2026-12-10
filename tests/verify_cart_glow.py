from pathlib import Path
base=Path("extensions/extension/src/main/java/dev/vtsal/blinkit/extension")
glow=(base/"CartPillGlow.java").read_text()
cart=(base/"LiveCartValue.java").read_text()
patch=Path("patches/src/main/kotlin/dev/vtsal/blinkit/patches/LiveCartValuePatch.kt").read_text()
assert "pillCall.startRegister == 2 && pillCall.registerCount == 6" in patch
assert "pillClip.index to glowHook" in patch
assert "clipCall.registerC == 3 && clipCall.registerD == 8" in patch
assert "pillClip.index < pillBackground.index" in patch
assert glow.count("drawContent.invoke(draw)")==1
assert 'getField("a").get(null)' in glow
assert "Paint.Style.STROKE" in glow and "Paint.Style.FILL" not in glow
assert "canvas.clipRect(0,0,w,h)" in glow
assert "v.getOverlay().remove(halo)" in glow
assert "now-lastComposeDraw>90" in glow
assert "ValueAnimator.areAnimatorsEnabled()" in glow
assert "CartPillGlow.bindLegacy(view)" in cart
assert "snapshot.amount!=null&&snapshot.quantity>0&&!old.equals(snapshot)" in cart
assert "NATIVE_PILL_ID=0x7f0b05aa" in glow and "owner.findViewById(NATIVE_PILL_ID)" in glow
assert 'pill="r"' not in glow and 'pill="d"' not in glow
assert "Border and outer halo drawn" in glow and "Modifier failed:" in glow
assert "HALO_DP=8f" in glow and "c.clipOutPath(interior)" in glow
assert "outer(canvas,w,h,d,strength,1f)" in glow
assert "h.getOverlay().add(bloom)" in glow and "h.getOverlay().remove(bloom)" in glow
assert "tree=null;removeBloom()" in glow and "if(!show){removeBloom()" in glow
assert "a!=v.getRootView()&&a.getId()!=android.R.id.content" in glow
assert "setClipChildren(" not in glow and "setClipToPadding(" not in glow
assert all(x not in glow for x in ["getDecorView","WindowManager","setBackground(","setPadding(","setLayoutParams("])
print("Cart border-only drawing, exact modifier, lifecycle and bounded pulse source guards passed")
