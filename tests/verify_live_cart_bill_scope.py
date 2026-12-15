"""Freeze all device-approved map and unrelated patch code."""
from pathlib import Path
import subprocess
BASE="06c9de93533243b1cc2ece55e91ef441a5de2c19"
ext="extensions/extension/src/main/java/dev/vtsal/blinkit/extension/"
allowed={ext+x for x in ("LiveCartValue.java","CartValuePolicy.java","CartBillPolicy.java","NativeCartBill.java","CartPillGlow.java","LocalCartStrip.java","PatchSettingsActivity.java")}
allowed.add("patches/src/main/kotlin/dev/vtsal/blinkit/patches/LiveCartValuePatch.kt")
changed=set(subprocess.check_output(["git","diff","--name-only",BASE,"HEAD","--","patches","extensions"],text=True).splitlines())
assert changed<=allowed, changed-allowed
def old(path):
    return subprocess.check_output(["git","show",BASE+":"+path],text=True)
def new(path):
    return Path(path).read_text()
settings=ext+"PatchSettingsActivity.java"
assert new(settings)==old(settings).replace('            toggle("Show live cart value","cart_value");','            toggle("Show live cart value","cart_value");\n            addRow("Cart bill details","Recent confirmed bill and charge breakdown",()->LiveCartValue.showBill(this));')
glow=ext+"CartPillGlow.java"
assert new(glow)==old(glow).replace("                    if(target.isAttachedToWindow())watch.attach(target);","                    if(target.isAttachedToWindow())watch.attach(target);\n                    NativeCartBill.attachDetails(target);")
local=ext+"LocalCartStrip.java"
assert new(local)==old(local).replace("            pill.setClickable(true);pill.setFocusable(true);pill.setOnClickListener(v->click.run());","            pill.setClickable(true);pill.setFocusable(true);pill.setOnClickListener(v->click.run());\n            NativeCartBill.attachDetails(pill);")
bill=new(ext+"NativeCartBill.java")
for forbidden in ("http://","https://","URLConnection","execute(","enqueue(","startActivity(","getSharedPreferences(","android.util.Log"):
    assert forbidden not in bill,forbidden
assert 'CartItemsUpdateAction$Add' in bill and 'CartItemsUpdateAction$Delete' in bill
assert 'data==q.cartData.get()' in bill
assert 'CartBillPolicy.fresh' in bill
assert 'CartBillPolicy.matches(q.basket,basket(rows,false))' in bill
print("All map code and unrelated patches unchanged. Native bill observation only; no new network calls.")
