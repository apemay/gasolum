# Publishing Gasolum

This document collects the steps to produce a signed release and to submit the
app to F-Droid and IzzyOnDroid.

The repository is public at <https://github.com/apemay/gasolum> and was made
public on **2026-12-13**. The default integration branch is `develop`; releases
are merged into `main` and tagged.

## 1. Version

`versionCode` and `versionName` live in `app/build.gradle.kts`. F-Droid maps each
published tag to the `versionCode` in that tag, so **never reuse a
`versionCode`** and bump both values before tagging.

Current release target: **1.1.0** (`versionCode 5`).

## 2. Release keystore (once)

```sh
keytool -genkeypair -v -keystore gasolum-release.jks -alias gasolum \
  -keyalg RSA -keysize 4096 -validity 10000
```

Keep the `.jks` file and its passwords **outside the repository**. Create a
`keystore.properties` (git-ignored) from `keystore.properties.example`:

```properties
storeFile=/absolute/path/to/gasolum-release.jks
storePassword=...
keyAlias=gasolum
keyPassword=...
```

Without that file the release build still works but produces an **unsigned**
APK, which is what contributors, F-Droid and pull-request checks use.

## 3. Build and checks

```sh
./gradlew test
./gradlew :app:assembleRelease
```

Output: `app/build/outputs/apk/release/app-release.apk` (or
`app-release-unsigned.apk` if there is no keystore).

Before tagging:

- `versionCode`/`versionName` updated.
- `fastlane/metadata/android/<locale>/changelogs/<versionCode>.txt` exists.
- APK size below 30 MB (the signed ARM APK is about 27 MB; only arm64-v8a and
  armeabi-v7a are packaged).
- The APK contains `Gasolum/<versionName> (+https://github.com/apemay/gasolum)`.
  The release workflow checks this automatically.
- No `usesCleartextTraffic`, no GMS/Firebase in the merged manifest.
- A fresh install and an upgrade over the previous version both work.
- The optional `price-archive` branch exists if the archive fallback is meant to
  be live. Run the Price archive workflow once after the branch is pushed; until
  then the app falls back to the official feeds.
- Store screenshots in `fastlane` are currently from **1.0.0**. Update them when
  official screenshots for the new map legend, brand logos and current-location
  marker are available.

## 3b. GitHub Actions release

`.github/workflows/release.yml` runs when a tag such as `v1.1.0` is pushed. It
tests, lints, signs and publishes a GitHub Release with:

- `gasolum-1.1.0.apk`
- `gasolum-1.1.0.apk.sha256`

Add these **Actions secrets** before pushing the tag:

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | `base64 -w 0 keys/gasolum-release.jks` |
| `KEYSTORE_PASSWORD` | keystore password |
| `KEY_ALIAS` | `gasolum` |
| `KEY_PASSWORD` | key password |

The workflow refuses to publish when the tag does not match `versionName`. The
release body is read from
`fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`.

## 4. Tag and release

```sh
git checkout main
git merge --no-ff develop
git tag -a v1.1.0 -m "Gasolum 1.1.0"
git push origin main --follow-tags
```

Wait for the Release workflow to finish before opening store inclusion requests.

## 5. F-Droid

### Timing rule

F-Droid's [inclusion policy](https://f-droid.org/en/docs/Inclusion_Policy/)
normally requires at least **six months of public development** unless the app
has proven users or the author already maintains other apps on F-Droid. The repository was made public on 2026-12-13, so the
threshold is **2027-06-13** unless F-Droid grants an exception. The inclusion
request can be opened earlier to start the conversation, but do not be surprised
if F-Droid asks for the remaining public-development time.

### Metadata

The ready-to-copy F-Droid metadata and the inclusion-request texts are
maintainer-private material kept outside this public repository. The public
repository documents only the build facts. Key details:

- Metadata path in `fdroiddata`: `metadata/io.github.apemay.gasolum.yml`.
- Category: `Navigation` (F-Droid does not have a `Travel & Local` category).
- Builds run from the repository root with `gradle: - yes` and tags `v1.0.0`
  and `v1.1.0`; **there is no `subdir`**, and the buildserver needs JDK 21 and
  Android SDK 36.
- `AutoUpdateMode: Version` and `UpdateCheckMode: Tags` are set.
- The F-Droid server uses its own signing key; no keystore is needed in metadata.
- The project needs a buildserver with **JDK 21** and **Android SDK 36**
  (AGP 9.5.3, Gradle wrapper 9.9.4, Kotlin 2.5.0).

### Anti-features and network

There are no ads, trackers, analytics or accounts. The app uses no proprietary
libraries and no GMS/Firebase.

The default map stack is OpenFreeMap. Optional features use:

- Esri World Imagery satellite tiles (non-free network service, optional);
- a GitHub price-archive branch (optional, non-default fallback);
- Photon and Overpass (optional, off by default or user-triggered);
- BRouter segment downloads and Geofabrik extracts (on demand, user-triggered).

The submission metadata leaves `AntiFeatures` commented out; see
<https://f-droid.org/en/docs/Anti-Features/>. The maintainer-private inclusion
request asks F-Droid to decide whether the optional Esri layer warrants the
`NonFreeNet` label. The default map and core price flow do not depend entirely
on a proprietary service.

Brand logos are free assets (public domain, CC0, CC BY 3.0 or CC BY-SA 4.0) with
attribution in the app and in `BRAND_LOGOS.md`. Their use is nominative station
identification. Brand owners can request removal through the issue tracker.

### Request

Open <https://gitlab.com/fdroid/fdroiddata/-/issues/new> (or an `fdroiddata`
merge request) and use the maintainer-private request text.

If `fdroidserver` is available locally, run:

```sh
fdroid lint io.github.apemay.gasolum
```

## 6. IzzyOnDroid

IzzyOnDroid hosts the APK signed by this project (limit: 30 MB per APK). Open an
app request at
<https://codeberg.org/IzzyOnDroid/repodata/issues/new/choose> after the GitHub
release exists and use the maintainer-private request text. Fastlane metadata is
already included for all seven languages.

## 7. Reproducible builds (optional but recommended)

The project does not enable baseline profiles, `vcsInfo` or native symbol
stripping changes. If reproducible builds are pursued:

- use build-tools 34 (newer `apksigner` can complicate `apksigcopier` checks);
- keep `dependenciesInfo` disabled;
- pin the JDK (21) and Gradle (9.9.4) versions;
- publish the resulting APK hash in the release notes.
