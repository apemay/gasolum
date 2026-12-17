# Publishing Gasolum

This document collects the steps to produce a signed release and to submit the
app to F-Droid and IzzyOnDroid.

> **Note:** the repository is still private and nothing has been pushed yet.
> The URLs below use `github.com/apemay/gasolum` as the final location.

## 1. Version

`versionCode` and `versionName` live in `app/build.gradle.kts`. F-Droid maps
each published tag to the `versionCode` in that tag, so **never reuse a
`versionCode`** and bump both values before tagging.

## 2. Release keystore (once)

```sh
keytool -genkeypair -v -keystore gasolum-release.jks -alias gasolum \
  -keyalg RSA -keysize 4096 -validity 10000
```

Keep the `.jks` file and its passwords **outside the repository**. Create a
`keystore.properties` (git-ignored) from `keystore.properties.example`:

```
storeFile=/absolute/path/to/gasolum-release.jks
storePassword=...
keyAlias=gasolum
keyPassword=...
```

Without that file the release build still works but produces an **unsigned**
APK, which is what contributors and pull-request checks use.

## Current release state

- Release target: `1.0.0` (`versionCode 4`).
- Local keystore generated for signing tests; it is **not** in the repository.
- Signed ARM release APK: about 26 MB.
- Core tests, backup round-trip/legacy tests, lint and release build pass.
- Fastlane metadata and screenshots are present for all seven languages.

## 3. Build

```sh
./gradlew test
./gradlew :app:assembleRelease
```

Output: `app/build/outputs/apk/release/app-release.apk` (or
`app-release-unsigned.apk` if there is no keystore).

Checks before publishing:

- `versionCode`/`versionName` updated.
- `fastlane/metadata/android/<locale>/changelogs/<versionCode>.txt` exists.
- APK size below 30 MB (currently ~26 MB with ARM ABIs).
- The APK contains `Gasolum/<versionName> (+https://github.com/apemay/gasolum)`;
  the release workflow checks this automatically. Do not hardcode version
  strings in HTTP clients: the value is derived from `BuildConfig.VERSION_NAME`.
- No `usesCleartextTraffic`, no GMS/Firebase in the merged manifest.
- Brand new install and upgrade over the previous version both work.

## 3b. GitHub Actions release (automatic)

The repository contains `.github/workflows/release.yml`. Pushing a tag such as
`v1.0.0` builds, tests, lints, signs and publishes a GitHub Release with:

- `gasolum-1.0.0.apk`
- `gasolum-1.0.0.apk.sha256`

Add these **Actions secrets** before pushing the tag:

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | `base64 -w 0 keys/gasolum-release.jks` |
| `KEYSTORE_PASSWORD` | keystore password |
| `KEY_ALIAS` | `gasolum` |
| `KEY_PASSWORD` | key password |

The workflow refuses to publish if the tag (`v1.0.0`) does not match
`versionName` (`1.0.0`). The release APK must be signed with the same keystore
as future updates.

For the first release we can also publish manually: build locally, create the
tag and GitHub Release, then attach the APK and its `.sha256`.

## 4. Tag and release

```sh
git checkout main
git merge --no-ff develop
git tag -a v1.0.0 -m "Gasolum 1.0.0"
git push origin main --follow-tags
```

On GitHub: create the release, attach the signed APK, its SHA-256 and the
changelog text from fastlane.

## 5. F-Droid

1. Fork `fdroiddata` and add `metadata/io.github.apemay.gasolum.yml`:

   ```yaml
   Categories:
     - Navigation
     - Travel & Local
   License: GPL-3.0-only
   AuthorName: apemay
   SourceCode: https://github.com/apemay/gasolum
   IssueTracker: https://github.com/apemay/gasolum/issues
   RepoType: git
   Repo: https://github.com/apemay/gasolum

   Builds:
     - versionName: 1.0.0
       versionCode: 4
       commit: v1.0.0
       subdir: app
       gradle:
         - yes
   ```

2. The build server uses its own keystore; no signing config is needed.
3. Justify in the merge request the third-party endpoints (MITECO, Roulez-Éco,
   DGEG, Geofabrik, OpenFreeMap) and why they are configurable.
4. `AntiFeatures:` should stay empty: the app has no trackers, no ads and the
   tile/style URL can be changed in Settings.

Run `fdroid lint io.github.apemay.gasolum` before opening the merge request
if you have `fdroidserver` installed.

## 6. IzzyOnDroid

IzzyOnDroid hosts the APK you sign yourself (limit: 30 MB per APK). Request
inclusion at <https://codeberg.org/IzzyOnDroid/repodata/issues> with the
GitHub release URL. Fastlane metadata is already included.

## 7. Reproducible builds (optional but recommended)

The project does not enable baseline profiles, `vcsInfo` or native symbol
stripping changes. If reproducible builds are pursued:

- use build-tools 34 (newer `apksigner` breaks `apksigcopier`);
- keep `dependenciesInfo` disabled;
- pin the JDK (21) and Gradle (9.9.4) versions;
- publish the resulting APK hash in the release notes.
