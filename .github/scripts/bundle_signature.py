#!/usr/bin/env python3
"""MorpheSig1 ZIP-comment signing using OpenSSL Ed25519.
Format reference: MorpheApp/morphe-patcher PatchBundleSignature.kt.
No private key is printed, committed, or passed on a command line.
"""
import argparse
import base64
import hashlib
import io
import os
from pathlib import Path
import secrets
import struct
import subprocess
import tempfile
import zipfile

MAGIC = b"MorpheSig1"
PRIVATE_PREFIX = bytes.fromhex("302e020100300506032b657004220420")
PUBLIC_PREFIX = bytes.fromhex("302a300506032b6570032100")


def decode(value, length):
    raw = base64.b64decode(value.strip(), validate=True)
    if len(raw) != length:
        raise ValueError("Invalid Ed25519 key or signature length")
    return raw


def encode(value):
    return base64.b64encode(value).decode("ascii")


def openssl(*args, data=None):
    return subprocess.run(["openssl", *args], input=data, capture_output=True,
                          check=True).stdout


def private_file(directory, seed):
    path = Path(directory) / "private.der"
    fd = os.open(path, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
    with os.fdopen(fd, "wb") as stream:
        stream.write(PRIVATE_PREFIX + seed)
    return path


def public_key(seed):
    with tempfile.TemporaryDirectory() as directory:
        private = private_file(directory, seed)
        raw = openssl("pkey", "-inform", "DER", "-in", str(private),
                      "-pubout", "-outform", "DER")
    if not raw.startswith(PUBLIC_PREFIX) or len(raw) != len(PUBLIC_PREFIX) + 32:
        raise ValueError("Unexpected public key format")
    return raw[len(PUBLIC_PREFIX):]


def split_zip(raw):
    # ZIP EOCD and its comment must end at the physical end of the archive.
    for offset in range(len(raw) - 22, max(-1, len(raw) - 22 - 65535 - 1), -1):
        if raw[offset:offset+4] != b"PK\x05\x06":
            continue
        size = struct.unpack_from("<H", raw, offset + 20)[0]
        if offset + 22 + size == len(raw):
            with zipfile.ZipFile(io.BytesIO(raw)) as archive:
                if archive.testzip() is not None:
                    raise ValueError("Corrupt ZIP entry")
            return raw[:offset+20] + b"\0\0", raw[offset+22:]
    raise ValueError("Not a complete ZIP archive")


def message(unsigned):
    return MAGIC + hashlib.sha256(unsigned).digest()


def sign(raw, seed, expected_public):
    unsigned, comment = split_zip(raw)
    if comment:
        raise ValueError("Signing requires an unsigned archive with no ZIP comment")
    if public_key(seed) != expected_public:
        raise ValueError("Private key does not match the committed public key")
    with tempfile.TemporaryDirectory() as directory:
        private = private_file(directory, seed)
        msg = Path(directory) / "message"
        msg.write_bytes(message(unsigned))
        signature = openssl("pkeyutl", "-sign", "-rawin", "-keyform", "DER",
                            "-inkey", str(private), "-in", str(msg))
    if len(signature) != 64:
        raise ValueError("Unexpected signature length")
    comment = MAGIC + b" " + encode(expected_public).encode() + b" " + encode(signature).encode()
    return unsigned[:-2] + struct.pack("<H", len(comment)) + comment


def verify(raw, expected_public=None):
    unsigned, comment = split_zip(raw)
    if not comment:
        if expected_public is not None:
            raise ValueError("Expected a signed bundle")
        return None
    parts = comment.split(b" ")
    if len(parts) != 3 or parts[0] != MAGIC:
        raise ValueError("Unrecognized ZIP comment")
    pub, signature = decode(parts[1], 32), decode(parts[2], 64)
    if expected_public is not None and pub != expected_public:
        raise ValueError("Unexpected signing key")
    with tempfile.TemporaryDirectory() as directory:
        pubfile, msg, sig = (Path(directory) / name for name in ("public.der", "message", "signature"))
        pubfile.write_bytes(PUBLIC_PREFIX + pub)
        msg.write_bytes(message(unsigned))
        sig.write_bytes(signature)
        openssl("pkeyutl", "-verify", "-rawin", "-pubin", "-keyform", "DER",
                "-inkey", str(pubfile), "-in", str(msg), "-sigfile", str(sig))
    return pub


def keygen(directory):
    directory.mkdir(parents=True, exist_ok=True)
    private, public = directory / "morphe-signing.key", directory / "morphe-signing.pub"
    if private.exists() or public.exists():
        raise ValueError("Refusing to replace an existing signing key")
    seed = secrets.token_bytes(32)
    pub = public_key(seed)
    fd = os.open(private, os.O_WRONLY | os.O_CREAT | os.O_EXCL, 0o600)
    with os.fdopen(fd, "w") as stream:
        stream.write(encode(seed) + "\n")
    with public.open("x") as stream:
        stream.write(encode(pub) + "\n")
    print("Created key files. Keep the private key offline; commit only the public key.")


def self_test():
    # RFC 8032 test-vector seed, for tests only; never a production signing key.
    seed = bytes.fromhex("9d61b19deffd5a60ba844af492ec2cc44449c5697b326919703bac031cae7f60")
    pub = bytes.fromhex("d75a980182b10ab7d54bfed3c964073a0ee172f3daa62325af021a68f707511a")
    assert public_key(seed) == pub
    buf = io.BytesIO()
    with zipfile.ZipFile(buf, "w") as archive:
        archive.writestr("classes.dex", b"test payload")
    original = buf.getvalue()
    assert verify(original) is None
    signed = sign(original, seed, pub)
    assert verify(signed, pub) == pub and split_zip(signed)[0] == original
    for invalid in (signed[:-1], signed[:-3] + b"AAAA", original):
        try:
            verify(invalid, pub)
        except (ValueError, subprocess.CalledProcessError, zipfile.BadZipFile):
            pass
        else:
            raise AssertionError("Invalid signature accepted")
    # Alter the payload while keeping the ZIP internally valid and copy its comment.
    forged = io.BytesIO()
    with zipfile.ZipFile(forged, "w") as archive:
        archive.writestr("classes.dex", b"tampered payload")
        archive.comment = split_zip(signed)[1]
    try:
        verify(forged.getvalue(), pub)
    except subprocess.CalledProcessError:
        pass
    else:
        raise AssertionError("Tampered bundle accepted")
    print("MorpheSig1 key derivation, round-trip and tamper checks passed")


def main():
    parser = argparse.ArgumentParser()
    sub = parser.add_subparsers(dest="command", required=True)
    sub.add_parser("self-test")
    gen = sub.add_parser("keygen")
    gen.add_argument("directory", type=Path)
    for command in ("sign", "verify"):
        action = sub.add_parser(command)
        action.add_argument("bundle", type=Path)
        action.add_argument("--public", type=Path, required=command == "sign")
    args = parser.parse_args()
    if args.command == "self-test":
        self_test()
    elif args.command == "keygen":
        keygen(args.directory)
    else:
        raw = args.bundle.read_bytes()
        pub = decode(args.public.read_text(), 32) if args.public else None
        if args.command == "sign":
            seed = decode(os.environ["MORPHE_SIGNING_KEY"], 32)
            signed = sign(raw, seed, pub)
            verify(signed, pub)
            # Replace only after signature verification, never expose a partial bundle.
            with tempfile.NamedTemporaryFile(dir=args.bundle.parent, delete=False) as out:
                out.write(signed)
                temp = Path(out.name)
            try:
                temp.replace(args.bundle)
            finally:
                temp.unlink(missing_ok=True)
        else:
            result = verify(raw, pub)
            print("Bundle signature verified" if result else "Unsigned bundle: ZIP verified")


if __name__ == "__main__":
    try:
        main()
    except (KeyError, ValueError, OSError, subprocess.CalledProcessError, zipfile.BadZipFile):
        if len(os.sys.argv)>1 and os.sys.argv[1]=="self-test":
            raise  # only public test-vector material is used here
        raise SystemExit("Bundle signing or verification failed; check key configuration and archive integrity")
