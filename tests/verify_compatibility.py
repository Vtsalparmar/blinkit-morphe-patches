import json
from pathlib import Path

metadata = json.loads(Path("patches-list.json").read_text())
expected_version = next(line.split("=", 1)[1].strip() for line in Path("gradle.properties").read_text().splitlines() if line.split("=", 1)[0].strip() == "version")
assert metadata["version"] == expected_version, metadata["version"]
patches = metadata["patches"]
assert len(patches) == 14, len(patches)
for patch in patches:
    assert patch["default"] is True, patch["name"]
    packages = patch["compatiblePackages"]
    assert len(packages) == 1, patch["name"]
    package = packages[0]
    assert package["packageName"] == "com.grofers.customerapp", patch["name"]
    assert package["apkFileType"] == "APKM", patch["name"]
    targets = package["targets"]
    assert len(targets) == 1, patch["name"]
    target = targets[0]
    assert target["version"] == "18.45.1", patch["name"]
    assert target["versionCodes"] == {"ARM64_V8A": 280180451}, patch["name"]
    assert target["isExperimental"] is True, patch["name"]
    print("Experimental exact target:", patch["name"])
print("All fourteen patches validated against generated metadata.")
