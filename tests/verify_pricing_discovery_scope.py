from pathlib import Path
import subprocess
BASE="06c9de93533243b1cc2ece55e91ef441a5de2c19"
ext="extensions/extension/src/main/java/dev/vtsal/blinkit/extension/"
allowed={ext+x for x in ("PricingContract.java","NativeCheckoutBill.java","NativeBillSnapshot.java","ParsedPricingShape.java","PatchSettingsActivity.java","LiveCartValue.java","CartValuePolicy.java")}
allowed.add("patches/src/main/kotlin/dev/vtsal/blinkit/patches/LiveCartValuePatch.kt")
changed=set(subprocess.check_output(["git","diff","--name-only",BASE,"HEAD","--","patches","extensions"],text=True).splitlines())
assert changed<=allowed,changed-allowed
s=Path(ext+"NativeCheckoutBill.java").read_text()
for bad in ("URLConnection","HttpClient","startActivity(","execute(","enqueue(","getSharedPreferences(","android.util.Log","setField("):
    assert bad not in s,bad
for required in ("t.version!=generation","t.context.equals(context())","q.context.equals(context())","age<TTL","params.get()==params","CartItemsUpdateAction$","CartSessionMapAction$"):
    assert required in s,required
assert not Path(ext+"NativePricingProbe.java").exists()
print("Working maps and unrelated patches unchanged; native bill context and no-new-request contracts verified.")
