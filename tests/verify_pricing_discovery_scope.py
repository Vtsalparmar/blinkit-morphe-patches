from pathlib import Path
import subprocess
BASE="06c9de93533243b1cc2ece55e91ef441a5de2c19"
ext="extensions/extension/src/main/java/dev/vtsal/blinkit/extension/"
allowed={ext+x for x in ("PricingContract.java","NativePricingProbe.java","ParsedPricingShape.java","PatchSettingsActivity.java")}
allowed.add("patches/src/main/kotlin/dev/vtsal/blinkit/patches/LiveCartValuePatch.kt")
changed=set(subprocess.check_output(["git","diff","--name-only",BASE,"HEAD","--","patches","extensions"],text=True).splitlines())
assert changed<=allowed,changed-allowed
p=ext+"NativePricingProbe.java"
s=Path(p).read_text()
for bad in ("URLConnection","HttpClient","startActivity(","execute(","enqueue(","getSharedPreferences(","android.util.Log","setField("):
    assert bad not in s,bad
print("Probe-only scope: working map code, cart subtotal implementation and all unrelated patches unchanged.")
