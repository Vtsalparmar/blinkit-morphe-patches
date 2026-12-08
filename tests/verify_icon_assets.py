import glob, hashlib, zipfile
from pathlib import Path
EXPECTED = {
    "midnight": "fff30415037f515feac13da9b007403d34ca2e22",
    "grocery": "59f55ebfaf22426e83aae902d6fb9d861449a55f",
    "rose": "d74c7bfef5fe6ceb74119754ea9229c5182fda8d",
    "festive": "4721d4d87b60064172798b63afb6cae9a5dd61ea",
}
files = glob.glob("patches/build/libs/*.mpp")
assert len(files) == 1, files
with zipfile.ZipFile(files[0]) as z:
    assert z.testzip() is None
    for name, expected in EXPECTED.items():
        path = f"blinkit/icons/{name}.webp"
        data = z.read(path)
        assert data[:4] == b"RIFF" and data[8:12] == b"WEBP", path
        actual = hashlib.sha1(f"blob {len(data)}\0".encode() + data).hexdigest()
        assert actual == expected, (path, actual)
        assert data == Path("patches/src/main/resources", path).read_bytes(), path
        print("Verified approved artwork:", name, len(data), actual)
