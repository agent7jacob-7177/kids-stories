# Android release (Play upload bundle)

Workflow: `.github/workflows/android-release.yml` (task 1988), the same shape as in our other apps.

## Cut a release

- **Build only:** Actions tab > android-release > Run workflow, with `version` and `track` = `none` (the default). It builds the current main head and uploads nothing to Play.
- **Tag:** `git tag android-v1.0.0 && git push origin android-v1.0.0`. A tag run also makes a draft GitHub release and uploads to Internal testing.
- `versionCode` = major x 10000 + minor x 100 + patch (`1.0.0` = `10000`); minor and patch are 0-99. Play refuses a versionCode it has seen before.
- **Above the test builds:** test APKs from `scripts/publish_test_apk.sh` use the commit count as versionCode. The workflow refuses a version whose code is not above it.
- **Gate:** the commit must be on main and every other check on it must have passed. CI is path-filtered, so a docs-only head commit has no app checks: start CI on main by hand first.
- **Output:** the `release-aab` artifact holds the signed AAB, its sha256 and `mapping.txt`.

## Upload to Play

The `play` job needs three things first: the app created in Play Console (#1989), a first AAB uploaded there by hand, and the `PLAY_SERVICE_ACCOUNT_JSON` secret. Until then use `track` = `none`. Uploads to `alpha` (Closed testing) arrive as a draft to send for review in Play Console.

## Signing

- **Upload key:** a PKCS12 keystore of its own, in the secrets `ANDROID_UPLOAD_KEYSTORE_BASE64`, `ANDROID_UPLOAD_KEYSTORE_PASSWORD`, `ANDROID_UPLOAD_KEY_ALIAS` and `ANDROID_UPLOAD_KEY_PASSWORD`. The workflow fails if the AAB is not signed with it. Play App Signing holds the app signing key.
- **Test key:** the `KS_*` variables sign test APKs only. When both are set, the upload key wins.
- An installed test APK has another signature, so it must be uninstalled before the Play version installs.
- The owner keeps the originals and an offline backup. A lost upload key can be reset in Play Console, which takes a support request and some days.
