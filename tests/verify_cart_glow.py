from pathlib import Path
base=Path("extensions/extension/src/main/java/dev/vtsal/blinkit/extension")
glow=(base/"CartPillGlow.java").read_text()
cart=(base/"LiveCartValue.java").read_text()
patch=Path("patches/src/main/kotlin/dev/vtsal/blinkit/patches/LiveCartValuePatch.kt").read_text()
assert "pillCall.startRegister == 2 && pillCall.registerCount == 6" in patch
assert "pillClip.index to glowHook" in patch
assert "clipCall.registerC == 3 && clipCall.registerD == 8" in patch
assert "val clipCandidates = code.withIndex().filter" in patch
assert "index < pillBackground.index" in patch
assert "(clipResult as? OneRegisterInstruction)?.registerA == 3" in patch
assert "check(clipCandidates.size == 1)" in patch
assert "val pillClip = clipCandidates.single()" in patch
assert "val pillClip = code.withIndex().single" not in patch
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
assert "HALO_DP=12f" in glow and "c.clipOutPath(interior)" in glow
assert "dark?DARK_HALO:LIGHT_HALO" in glow and "for(int i=24;i>=1;i--)" in glow
assert "CartPillGlow.install(app)" in cart and "SettingsStyle.dark(v.getContext())" in glow
assert "outer(canvas,w,h,d,strength,1f,dark())" in glow
assert "h.getOverlay().add(bloom)" in glow and "h.getOverlay().remove(bloom)" in glow
assert "tree=null;removeBloom()" in glow and "if(!show){removeBloom()" in glow
assert "a!=v.getRootView()&&a.getId()!=android.R.id.content" in glow
assert "setClipChildren(" not in glow and "setClipToPadding(" not in glow
assert all(x not in glow for x in ["getDecorView","WindowManager","setBackground(","setPadding(","setLayoutParams("])
print("Cart border-only drawing, exact modifier, lifecycle and bounded pulse source guards passed")

# Raw instruction words re-read from target 18.44.0 original APK.
# Both have the same method reference; only the earlier call belongs to pill.
fixture=[(499,[0x2071,0x4f91,0x0083,0x030c]),(949,[0x2071,0x4f91,0x006e,0x060c])]
def clip_match(entry):
    offset,(opcode,method,args,result)=entry
    return offset<543 and opcode==0x2071 and method==0x4f91 and (args&15)==3 and ((args>>4)&15)==8 and (result&255)==0x0c and (result>>8)==3
assert [offset for offset,words in fixture if clip_match((offset,words))]==[499]
print("Original APK duplicate clip operand fixture passed")

# Compare cumulative stroke opacity at the same distances for both modes.
def halo_alpha(distance,reach,layers,base,weight):
    remaining=1.0
    for i in range(layers,0,-1):
        r=i/layers
        if reach*r>=distance:
            a=round(base+weight*(1-r)**2)
            remaining*=1-a/255
    return 1-remaining
for distance in (2,4,6):
    old=halo_alpha(distance,8,16,1.5,4)
    assert halo_alpha(distance,12,24,1.5,12)>2*old
    assert halo_alpha(distance,12,24,2,15)>2*old
print("Stronger theme-aware halo opacity fixture passed")
