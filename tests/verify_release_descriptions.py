import json
import re
import subprocess
import sys
import zipfile
from pathlib import Path

# The device-approved candidate may differ only in these patch descriptions.
approved = "953b05af86b21981f579ae0c6cab1f2503192933"
root = "patches/src/main/kotlin/dev/vtsal/blinkit/patches/"
allowed = ["patches/src/main/kotlin/dev/vtsal/blinkit/patches/BrandingPatches.kt","patches/src/main/kotlin/dev/vtsal/blinkit/patches/ComfortPatches.kt","patches/src/main/kotlin/dev/vtsal/blinkit/patches/ExperiencePatches.kt","patches/src/main/kotlin/dev/vtsal/blinkit/patches/OptionalUpdatePatch.kt","patches/src/main/kotlin/dev/vtsal/blinkit/patches/OrderHistoryPatch.kt","patches/src/main/kotlin/dev/vtsal/blinkit/patches/PrivacyPatches.kt","patches/src/main/kotlin/dev/vtsal/blinkit/patches/SystemAppearancePatch.kt"]
expected = {
    "Custom app icon": "Choose a seasonal launcher icon or customize its colors.",
    "Complete themed app icon support": "Adds missing monochrome icon layers for supported themed launchers.",
    "Reduce app haptic feedback": "Reduces vibration from a targeted app feedback helper.",
    "Hide app-rating dialog": "Hides the app-rating prompt without affecting other alerts.",
    "Prefer 120 Hz refresh rate": "Requests the highest supported refresh rate up to 120 Hz.",
    "In-app patch settings": "Adds Patches Settings with custom icons and refresh rate and haptic controls.",
    "Disable optional update reminders": "Hides optional update prompts. Mandatory updates are unaffected.",
    "Order history inside Order Again": "Fixes the Order Again tab with native order history and a grocery search hint.",
    "AppsFlyer advertising identifier opt-out": "Requests advertising identifier opt-out from AppsFlyer. Does not block all tracking.",
    "Reduce nonessential analytics": "Filters five nonessential AppsFlyer analytics events.",
    "Default to system appearance": "Follows the system theme by default. Keeps manual light or dark choices."
}
changed = subprocess.check_output(["git", "diff", "--name-only", approved, "HEAD", "--", "patches", "extensions", "gradle", "gradle.properties", "build.gradle.kts", "settings.gradle.kts", "gradlew", "gradlew.bat"], text=True).splitlines()
assert set(changed) == set(allowed), changed
def without_descriptions(source):
    return re.sub(r'(?m)^(\s*description = )"[^"\n]*",\s*$', r'\1"",', source)
for path in allowed:
    before = subprocess.check_output(["git", "show", f"{approved}:{path}"], text=True)
    after = Path(path).read_text()
    assert without_descriptions(before) == without_descriptions(after), path
if len(sys.argv) > 1:
    metadata = json.loads(Path("patches-list.json").read_text())
    actual = {patch["name"]: patch["description"] for patch in metadata["patches"]}
    assert actual == expected, actual
    with zipfile.ZipFile(sys.argv[1]) as bundle:
        dex = bundle.read("classes.dex")
        for description in expected.values():
            assert description.encode() in dex, description
    print("All eleven descriptions match generated metadata and Android DEX.")
print("Runtime sources match the device-approved candidate apart from descriptions.")
