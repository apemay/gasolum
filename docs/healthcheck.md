# Fuel-source healthcheck

`.github/workflows/source-healthcheck.yml` runs once a day at **08:00 UTC** and
can also be started manually from the Actions tab. It checks the same official
endpoints the app uses and fails with a clear per-country log if a source has
been unusable for more than a day.

## What is checked

| Country | Check |
|---|---|
| Spain | MITECO province 28 current dump; if it is empty or fails, the immediately previous official historical dump is tried only while it can satisfy the 36-hour freshness limit. |
| France | Roulez-Éco ZIP/XML, station count, and the newest `maj` price timestamp. |
| Italy | MIMIT prices and station CSVs, row counts, and the newest `dtComu` timestamp. |
| Portugal | DGEG full result set, API status, row count, and the newest `DataAtualizacao`. |
| Slovenia | goriva.si count and first page with numeric prices. |
| Croatia | `data.json` station, fuel and price counts. |

Each source is retried up to three times, 20 seconds apart. The check fails when
a payload is empty, malformed, truncated, or has an explicit timestamp older than
**36 hours**. A Spanish primary endpoint that is empty but has a working official
historical fallback is still reported as degraded: the app can serve it, but the
primary API has changed or is not working.

## Why two consecutive days

A small `.healthcheck-state.json` file stores the last failed day per source.
GitHub Actions cache preserves it between runs. A source has to fail on two
consecutive UTC days before the workflow exits non-zero. A manual rerun on the
same day does not count as another failed day.

When the workflow fails, GitHub sends the usual failed-workflow email to the
account's configured address. It is not necessary to configure an SMTP server or
a third-party notification service. Check GitHub's **Settings → Notifications →
Actions** and confirm that email notifications for failed workflows are enabled.
The email contains the run link; the run summary and per-country log identify the
source and the reason.

If the GitHub Actions cache is evicted, the history starts again from zero, so a
persistent failure may take one extra day to produce the email.

## Limitations

Slovenia and Croatia do not expose an official update timestamp. For those two
sources the check validates connectivity, payload structure and counts, but
cannot prove that the prices themselves are new. Spain's current endpoint is
allowed to be empty only because the app has an official history fallback; a
lasting change there is reported as degraded.

The workflow uses the default endpoints in `PriceEndpoints` and the source
classes. If an endpoint is changed deliberately, update the matching URL in
`tools/healthcheck/check_sources.py` too. The workflow does not read the optional
per-user URL overrides from the app.

## Run locally

```bash
python3 tools/healthcheck/check_sources.py --state /tmp/gasolum-health.json
```

The script uses only the Python standard library. It exits `0` on the first day
of a new failure and `1` once a source reaches two consecutive failed days.
