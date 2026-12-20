# Security policy

Gasolum is a local-first Android app. It has no accounts, no analytics, no
backend servers maintained by the project, and no remote crash reporting.

## Supported versions

| Version | Supported |
| --- | --- |
| 1.1.x | Yes |
| 1.0.x and older | No |

Fixes are prepared on `develop` and released through `main`. Older releases do
not receive security backports automatically.

## Reporting a vulnerability

**Do not open a public issue, pull request or discussion with the details of a
security problem.**

Use GitHub's private vulnerability reporting form:

<https://github.com/apemay/gasolum/security/advisories/new>

If the repository's private reporting form is not available, open a minimal
issue asking for a private contact channel. Do not include exploit steps,
affected users, credentials or other sensitive details in that issue.

Please include, when possible:

- the affected version and version code;
- Android version and device/ABI if relevant;
- the component affected (app, parser, archive fallback, navigation handoff,
  build or release configuration);
- steps to reproduce and the observed impact;
- whether the issue is reachable without location, network or special
  permissions;
- any suggested fix or mitigation.

Do not attach a keystore, `keystore.properties`, API token, signing material,
a personal database, device location, or a real user's logs. Redact personal
information before sharing logs or screenshots.

## Scope

In scope:

- vulnerabilities in the Android app and its bundled components;
- parser, archive or import handling that can cause code execution, data loss,
  or disclosure;
- location, permission, backup or privacy weaknesses;
- navigation intents or deep links that could expose data or launch unintended
  components;
- release/build/repository configuration that could compromise published
  artefacts or signing material;
- supply-chain or licence issues affecting what is distributed.

Out of scope for this policy:

- vulnerabilities in third-party services, map providers, navigation apps or
  source portals;
- denial-of-service against third-party servers;
- reports requiring physical access to an unlocked device or a compromised
  operating system;
- social engineering and spam;
- findings in an unsupported version that are already fixed in a supported one.

If a third-party service is affected, please also report it to that operator.
Please do not test third-party systems in ways that violate their terms.

## Response

Security reports are handled on a best-effort basis by the maintainer. There is
no bug bounty. A report will be acknowledged when possible, investigated, and
discussed privately with the reporter. Please allow reasonable time for a fix
and a coordinated disclosure before publishing details.

Reports and reporters will be treated with discretion. If you want credit in a
release or advisory, say so in the report; the project will not publish your
identity without permission.
