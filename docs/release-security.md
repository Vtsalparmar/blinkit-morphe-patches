# Release security and device approval

## Candidate verification

Development CI builds Android DEX, verifies all 14 patches and exact APKM target, checks artwork and regression tests, and uploads the MPP plus generated metadata and SHA256SUMS. Download the actual MPP, not the outer ZIP. Verify its SHA-256 and record the workflow run ID before device tests. A release uses the exact candidate bytes and requires explicit device approval. The release workflow is manual. It defaults to verification-only on main or blinkit-development; actual publishing requires main and the publish checkbox. Publication uses the REST asset digest and browser download URL, checks the previous signing key and version, and verifies the live source metadata after the push.

## Optional publisher signing (MorpheSig1)

The format matches Morphe's Ed25519 ZIP-comment signature. The signing script has a public test vector and tamper checks. No production key is checked into the project.

1. On a trusted device with Python 3 and OpenSSL 3, run `python3 .github/scripts/bundle_signature.py keygen /path/to/private-backup`. For an Android terminal such as Termux, use a directory in the terminal's private home.
2. Keep an offline backup of `morphe-signing.key`. Never send it in chat, commit it or include it in logs.
3. Add the file's contents as repository Actions secret `MORPHE_SIGNING_KEY` in GitHub Settings > Secrets and variables > Actions.
4. Commit only `morphe-signing.pub` at the repository root on the development branch. The next development candidate is signed, checked against that public key and its final SHA-256 is recorded.
5. Verify the signed candidate in Morphe and approve its new SHA-256. Release verifies the signature again and publishes the public key in bundle metadata. Do not switch back to unsigned bundles after users have pinned the key.

Until steps 1–4 are completed the bundle is unsigned. A missing secret with a committed public key fails closed. Pull request builds never use the signing secret and are not eligible release candidates.

## Branch protection

An administrator should protect main against force pushes and deletion, and configure required review/status checks only with a tested release-metadata write path. The current publication workflow pushes metadata to main after publishing; a rule that blocks this push without a deliberate exception will break source updates. The new pull request test trigger permits CI checks on main-bound PRs. For a solo-maintained repository, begin with deletion and force-push prevention. Review collaborator access and secret permissions independently. No administration settings are changed by this file.

## Remaining device coverage

See docs/device-tests.md. CPU, memory, battery, startup timing, themed launchers, screen sizes, TalkBack, independent patch combinations, native checkout, and network interruption require a real APK/device. Automated tests do not establish device results.
