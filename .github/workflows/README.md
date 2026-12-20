# GitHub Actions release setup

The release workflow runs when a tag like `v1.0.0` is pushed. It builds,
tests, lints, signs and attaches the APK to a GitHub Release. Before publishing,
it verifies that the APK contains the dynamic
`Gasolum/<versionName> (+https://github.com/apemay/gasolum)` User-Agent. The
release body is read from
`fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`; when that file
is missing it falls back to GitHub's generated release notes.

Before pushing the first release tag, add these repository secrets
(**Settings → Secrets and variables → Actions**):

| Secret | Value |
|---|---|
| `KEYSTORE_BASE64` | `base64 -w 0 keys/gasolum-release.jks` |
| `KEYSTORE_PASSWORD` | keystore password from `keystore.properties` |
| `KEY_ALIAS` | `gasolum` |
| `KEY_PASSWORD` | key password from `keystore.properties` |

Never commit the keystore or `keystore.properties`.

Manual release alternative: build locally, create the tag/release in GitHub and
upload `gasolum-<version>.apk` plus its `.sha256` file.


## Price archive workflow

`price-archive.yml` updates the public **price-archive** branch once a day and
can be run manually. It mirrors only sources with clear redistribution terms
(Spain, France and Italy), writes a per-country latest snapshot plus rolling
30-day per-fuel history files, and validates that the official feeds contain a
reasonable number of stations before committing. Portugal, Slovenia and Croatia
are intentionally excluded until their terms are confirmed.

The workflow uses the repository's own `GITHUB_TOKEN` with `contents: write`;
no extra secret is needed. The data branch is public and contains no code or
credentials.
