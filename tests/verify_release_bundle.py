"""Verify Android-ready MPP and generated metadata before semantic-release publishes."""
import json
import re
import struct
import hashlib
import sys
import zipfile
import zlib
from pathlib import Path

from verify_amoled_apk_contract import read_dex

version = sys.argv[1]
bundle = Path(f"patches/build/libs/patches-{version}.mpp")
metadata = json.loads(Path("patches-list.json").read_text())
assert metadata["version"] == version, "Patch-list version mismatch"
assert len(metadata["patches"]) == 44 and all("Fixed Order Again tab" not in p["name"] for p in metadata["patches"])
assert json.loads(Path("patches-bundle.json").read_text())["version"] == version
packages = {c["packageName"] for p in metadata["patches"] for c in p.get("compatiblePackages") or []}
assert {"com.grofers.customerapp", "com.grofers.customerapp.lit"} <= packages
with zipfile.ZipFile(bundle) as z:
    assert z.testzip() is None
    ext = z.read("extensions/extension.mpe")
    for prefix in ("morphe blinkit ", "morphe blinkit lit "):
        assert (prefix + version).encode() in ext
    manifest = z.read("META-INF/MANIFEST.MF").decode()
    assert f"Version: {version}" in manifest.splitlines()
    for name in ("classes.dex", "extensions/extension.mpe"):
        data = z.read(name)
        assert data.startswith(b"dex\n") and len(data) >= 112, name
        assert struct.unpack_from("<I", data, 32)[0] == len(data), name
        assert hashlib.sha1(data[32:]).digest() == data[12:32], name
        assert zlib.adler32(data[12:]) == struct.unpack_from("<I", data, 8)[0], name
    # Blinkit's own classes have shortened member names. A direct use such as kotlin/Unit;->INSTANCE
    # works in this build and fails inside the app, so the extension must look those members up there.
    fields, methods = read_dex(ext)[3:]
    own = re.compile(r"L(dev/vtsal|app/template|android|java|javax|org/json|org/intellij|org/jetbrains)/|\[")
    direct = sorted({f"{owner}->{name}" for owner, name, *_ in fields + methods if not own.match(owner)})
    assert not direct, f"The extension uses app classes directly: {direct}"
    for asset in ("index.html", "map.js", "maplibre-gl.js", "maplibre-gl.css", "LICENSE.txt"):
        name = f"blinkit/osm/{asset}"
        assert z.read(name) == (Path("patches/src/main/resources") / name).read_bytes(), name
print(f"Verified Android bundle and generated metadata for {version}")
