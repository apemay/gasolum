# GitHub Actions release setup

The release workflow runs when a tag like `v0.1.0` is pushed. It builds,
tests, lints, signs and attaches the APK to a GitHub Release.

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
