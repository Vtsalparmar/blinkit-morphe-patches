from pathlib import Path
import re

base = Path("extensions/extension/src/main/java/dev/vtsal/blinkit/extension")
sources = {p.name: p.read_text() for p in base.glob("*.java")}
controller = sources["SpendingDashboardActivity.java"]
nav = sources["InsightsNavigation.java"]
settings = sources["PatchSettingsActivity.java"]
sync = sources["NativeHistorySync.java"]
patch = Path("patches/src/main/kotlin/dev/vtsal/blinkit/patches/SpendingDashboardPatch.kt").read_text()
# Regression guards for the Activity-to-controller migration. Actual
# compilation and physical device navigation are separate checks.
assert "extends Activity" not in controller
assert "instanceof SpendingDashboardActivity" not in "".join(sources.values())
assert "SpendingDashboardActivity.class" not in "".join(sources.values())
assert "InsightsNavigation.open(this)" not in settings
assert "onInsightsOpened()" in controller and "static void onInsightsOpened()" in sync
assert "startActivity(" not in nav
assert "new SpendingDashboardActivity(activity,mount" in nav
assert "InsightsNavigation.tab(" not in controller
assert "beforeNativeTab" in patch and "consumeBack" in patch
assert "dispatchLocal" in patch and 'name = "dispatchTouchEvent"' in patch
assert "bind(Landroid/view/ViewGroup;Landroid/app/Activity;)V" in patch
assert "original[i].setSelected(" not in nav
assert 'field(binding,"b")' in nav and 'field(binding,"d")' in nav
assert 'createElement("activity")' not in patch
print("Insights Activity migration and native navigation source guards passed")

assert 'getMethod("w2").invoke(model)' in nav
assert 'field(bar,"U0")' in nav and 'field(bar,"y")' in nav and "indicatorCopy.set(rect)" in nav
assert "roundRectCalls.last()" in patch and 'paintRef.name == "y"' in patch
assert "beforeDraw" not in patch and "afterDraw" not in patch
assert "draw.addInstructions" not in patch
assert "drawImpl.replaceInstruction(indicatorIndex, BuilderInstruction35c(" in patch
assert "listOf(12, 5, 0, 2, 11)" in patch
assert "Opcode.INVOKE_STATIC, call.registerCount, call.registerC, call.registerD" in patch
assert "call.registerE, call.registerF, call.registerG" in patch
assert "rect==s.nativeIndicator&&paint==s.nativeIndicatorPaint" in nav
assert "canvas.drawRoundRect(target,rx,ry,paint)" in nav
assert "animateClose" in nav and "ValueAnimator.areAnimatorsEnabled()" in nav
assert "InsightsHeader" in nav and "Color.TRANSPARENT" in controller

assert "View nativeTitle=(View)title" in nav and 'get(nativeTitle,"getTextSize")' in nav
assert "activeVisual" in nav and "InsightsTabGlyph" in nav
assert "calendarModel.cellLabel(day)" in controller and "₹0 = no orders" not in controller
