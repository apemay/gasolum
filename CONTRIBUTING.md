# Contributing to Gasolum

Thanks for your interest in Gasolum. The project is a native Android app for
official fuel prices and real on-device detours. It is free software under
**GPL-3.0-only**. The official app is and will remain free, with no ads, payments
or donation requests.

## Before you start

- Read [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md).
- For a security problem, do **not** open a public issue; follow
  [SECURITY.md](SECURITY.md).
- For a large feature or a new data source, open an issue first so the approach
  and the legal/privacy constraints can be checked before you spend a lot of
  time on it.
- Use the issue templates for bugs and feature requests.

## No CLA

There is no Contributor License Agreement. By submitting a contribution you
confirm that you have the right to do so and that it is licensed under
**GPL-3.0-only**, the same licence as the project. The code licence does not
grant rights to the Gasolum name, logo or app identity; see
[TRADEMARK.md](TRADEMARK.md).

## Project constraints

These are not arbitrary style preferences; they define the product:

- **No proprietary dependencies.** No Google Play Services, Firebase, Google
  Maps SDK, Play Services Location, Crashlytics, ads or tracking SDKs.
- **No ad, payment, donation or account features.** The official app stays free.
- **No project servers or backend.** Prices, maps and search requests go from the
  phone to public third-party or official services; routes and detours are
  calculated on the device. Do not add a server or a service that would require
  the project to maintain infrastructure.
- **No telemetry.** Do not add analytics, crash reporting or usage collection.
- **Privacy by default.** Location is used on the device for local queries and
  rendering. Never upload it to a project service. Do not commit real device
  locations, personal databases, screenshots with personal information, API
  keys, `keystore.properties` or signing material.
- **Data sources must be usable directly from a phone.** Official or public
  station-level feeds should work without a personal API key or account, and
  their licence must allow redistribution in a GPLv3 app. See
  [docs/country-expansion.md](docs/country-expansion.md) for the current review.
- **Open-source assets only.** Brand logos and other assets need a documented
  free licence and attribution in [BRAND_LOGOS.md](BRAND_LOGOS.md) or the
  relevant notice file.
- **Translations.** All visible text must come from string resources. Update
  every locale when adding or changing user-facing text; the default
  `values/strings.xml` is English. A missing translation is preferable to a
  hardcoded string, but adding the key to all seven languages is expected.

## Development setup

Requirements:

- JDK **21**
- Android SDK **36**
- The Gradle wrapper included in the repository

The project uses Gradle `9.9.4`, AGP `9.5.3`, Kotlin `2.5.0` and Compose. The
Gradle project root is the repository root; there is no `app/` subdirectory
checkout.

Useful commands:

```bash
./gradlew test
./gradlew lint
./gradlew :app:assembleRelease
```

The release build is unsigned unless a local `keystore.properties` points to a
keystore. The file is ignored and must never be committed. Contributors and
pull-request checks only need a buildable tree; they do not need the release
key.

## Where the code lives

- `app/` — Android UI, data wiring, map, routing screen, settings and services.
- `core/domain/` — pure domain models and use cases (prices, discounts,
  favourites, routing, navigation URIs).
- `core/data-parsers/` — official source parsers, archive format and endpoints.
- `core/osm/` — offline OSM processing.
- `thirdparty/brouter/` — vendored BRouter (MIT).
- `tools/price-archive/` — optional archive builder.
- `tools/healthcheck/` — source availability checker used by GitHub Actions.
- `fastlane/` — store metadata in seven languages.
- `docs/` — architecture, publishing, privacy and source notes.

Keep parsing and pure logic out of Compose screens; add a parser test or a domain
test for the behaviour you change.

## Code style

- Kotlin with Material 3 and Jetpack Compose.
- Every Kotlin file starts with:
  `SPDX-License-Identifier: GPL-3.0-only`.
- Use `4`-space indentation, conventional Kotlin naming and English identifiers.
  Code, comments, KDoc and documentation are in English.
- Do not hardcode visible UI text; use string resources.
- Preserve existing behaviour around offline operation, price discounts and
  source failures. In particular, the Spanish empty-response fallback and the
  price archive fallback are intentional.
- Parse external data defensively. A source that changes its shape should fail
  a parser test before it fails in the app.
- Keep new dependencies FLOSS and compatible with GPLv3. Explain any new
  third-party dependency in the pull request.

## Tests

Run at least:

```bash
./gradlew test lint
```

- Add or update unit tests for parsers, domain rules and UI formatting.
- Parser fixtures live under `core/data-parsers/src/test/resources`. Include
  "no data" and malformed input cases.
- For a UI change, include a screenshot without personal data when practical.
- Check that new string keys exist in all locale files. The default locale is
  English; the app currently ships EN, ES, FR, HR, IT, PT and SL.

## Branches and commits

- `develop` is the integration branch and the default branch.
- `main` contains releases only.
- Short-lived `feat/...` and `fix/...` branches are preferred for larger work.
- Use Conventional Commits in English, for example:
  `feat(routes): add origin/destination swap` or `fix(parsers): handle empty row`.
- Keep a commit focused on one self-contained change. Do not commit generated
  build output, APKs, local configuration or temporary files.

## Pull requests

Use the pull request template. A useful pull request:

- explains the user-visible problem and the chosen solution;
- lists the tests and checks run;
- updates translations, documentation and tests;
- does not add ads, tracking, payments, proprietary dependencies or a backend;
- does not contain secrets, keystores, personal data or private submission
  material.

Small fixes can be submitted directly; for larger changes, opening an issue
first avoids duplicated work.

## Community

Be respectful and follow [CODE_OF_CONDUCT.md](CODE_OF_CONDUCT.md). Insecurity or
harassment concerns can be reported privately as described there. Security
vulnerabilities have a separate process in [SECURITY.md](SECURITY.md).
