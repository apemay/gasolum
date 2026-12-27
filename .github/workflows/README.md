# GitHub Actions release setup

The release workflow runs when a tag like `v1.1.0` is pushed. It builds,
tests, lints, signs and attaches the APK to a GitHub Release. Before publishing,
it verifies that the APK contains the dynamic
`Gasolum/<versionName> (+https://github.com/apemay/gasolum)` User-Agent. The
release body is read from
`fastlane/metadata/android/en-US/changelogs/<versionCode>.txt`; when that file
is missing it falls back to GitHub's generated release notes.

Before pushing a release tag, add these repository secrets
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

For 1.1.0 the release notes are in
`fastlane/metadata/android/en-US/changelogs/5.txt`. The F-Droid and
IzzyOnDroid inclusion texts and metadata are maintainer-private material kept
outside this public repository.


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


## Source healthcheck workflow

`source-healthcheck.yml` runs once a day at 08:00 UTC and can also be run
manually. It checks the six official fuel-price sources with retries, validates
that their payloads are non-empty and recent, and fails only after a source has
failed on two consecutive UTC days. A failed run triggers GitHub's normal
failed-workflow email if email notifications are enabled; no SMTP secret is
needed. Details and limitations are in `docs/healthcheck.md`.

## Why the archive and healthcheck are separate

`price-archive` writes the optional fallback for Spain, France and Italy using
the app's Kotlin parsers. It has to fail fast rather than publish an incomplete
snapshot. `source-healthcheck` is read-only, checks all six official sources
with an independent Python implementation, validates the official dates and
only raises a workflow failure after two consecutive UTC days.

They intentionally remain separate. There is some duplicate HTTP traffic for
Spain, France and Italy, but that independent check is useful: a parser or API
change that the archive tool accepts should still be noticed. Merging the
workflows would not remove the duplicate downloads unless the healthcheck logic
were moved into the archive tool, and it would mix two different failure
policies.
