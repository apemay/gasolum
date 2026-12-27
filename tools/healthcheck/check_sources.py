#!/usr/bin/env python3
# Gasolum — Copyright (C) 2026 apemay
# SPDX-License-Identifier: GPL-3.0-only
"""Daily healthcheck for the six official fuel-price sources.

The script validates that each source still returns a usable, reasonably fresh
station list. A source is only reported as a workflow failure after it has
failed on two consecutive UTC days, so a one-off outage does not generate an
email. The short history is stored in a small JSON file kept by GitHub Actions
cache.
"""

from __future__ import annotations

import argparse
import concurrent.futures
import json
import os
import sys
import time
import urllib.request
import xml.etree.ElementTree as ET
import zipfile
from dataclasses import dataclass
from datetime import datetime, timedelta, timezone
from io import BytesIO
from pathlib import Path
from typing import Callable
from zoneinfo import ZoneInfo

USER_AGENT = "Gasolum-Healthcheck/1.0 (+https://github.com/apemay/gasolum)"
RETRIES = 3
RETRY_DELAY_SECONDS = 20
MAX_AGE = timedelta(hours=36)
SPAIN_PROVINCE = "28"
SPAIN_ZONE = ZoneInfo("Europe/Madrid")
FRANCE_ZONE = ZoneInfo("Europe/Paris")
ITALY_ZONE = ZoneInfo("Europe/Rome")
PORTUGAL_ZONE = ZoneInfo("Europe/Lisbon")

# A rough lower bound catches an HTTP 200 with an empty or truncated payload.
MIN_ES_STATIONS = 100
MIN_FR_STATIONS = 1_000
MIN_IT_PRICES = 1_000
MIN_IT_STATIONS = 1_000
MIN_PT_ROWS = 1_000
MIN_SI_RESULTS = 20
MIN_SI_COUNT = 100
MIN_HR_STATIONS = 100
MIN_HR_PRICES = 100


class CheckError(RuntimeError):
    """The source did not return the data the app needs."""


@dataclass(frozen=True)
class SourceResult:
    name: str
    ok: bool
    detail: str
    consecutive: int = 0


def fetch(url: str, timeout: int = 60) -> bytes:
    request = urllib.request.Request(
        url,
        headers={
            "User-Agent": USER_AGENT,
            "Accept": "*/*",
        },
    )
    with urllib.request.urlopen(request, timeout=timeout) as response:
        if response.status != 200:
            raise CheckError(f"HTTP {response.status} from {url}")
        return response.read()


def parse_time(value: str, pattern: str, label: str, zone: ZoneInfo) -> datetime:
    try:
        return datetime.strptime(value.strip(), pattern).replace(tzinfo=zone)
    except ValueError as error:
        raise CheckError(f"unexpected {label}: {value!r}") from error


def require_fresh(value: datetime, label: str) -> None:
    age = datetime.now(timezone.utc) - value
    if age > MAX_AGE:
        raise CheckError(
            f"{label} is {age.total_seconds() / 3600:.1f} h old "
            f"(limit {MAX_AGE.total_seconds() / 3600:.0f} h)"
        )
    if age < -timedelta(hours=24):
        raise CheckError(f"{label} is in the future: {value.isoformat()}")


def check_spain() -> str:
    base = (
        "https://energia.serviciosmin.gob.es/ServiciosRESTCarburantes/"
        "PreciosCarburantes/EstacionesTerrestres"
    )
    current_url = f"{base}/FiltroProvincia/{SPAIN_PROVINCE}"
    current_error: str | None = None
    try:
        data = json.loads(fetch(current_url))
        rows = data.get("ListaEESSPrecio") or []
        if len(rows) >= MIN_ES_STATIONS:
            updated = parse_time(
                data.get("Fecha", ""),
                "%d/%m/%Y %H:%M:%S",
                "MITECO Fecha",
                SPAIN_ZONE,
            )
            require_fresh(updated, "MITECO Fecha")
            return f"{len(rows)} stations, MITECO Fecha {updated.isoformat()}"
        current_error = f"current endpoint returned {len(rows)} stations"
    except Exception as error:  # noqa: BLE001 - retried by the outer loop
        current_error = str(error)

    # Mirror the app's fallback: MITECO sometimes returns an empty current list
    # while the official historical dumps still work. Try the last seven days.
    today = datetime.now(SPAIN_ZONE).date()
    now = datetime.now(timezone.utc)
    fallback_error: str | None = None
    for days_back in range(1, 8):
        date = today - timedelta(days=days_back)
        # MITECO history carries a midnight timestamp. If that midnight is
        # already beyond the freshness limit, every older day is stale too:
        # do not spend another request (or another retry) on it.
        history_midnight = datetime.combine(date, datetime.min.time(), tzinfo=SPAIN_ZONE)
        if now - history_midnight > MAX_AGE:
            fallback_error = (
                f"history {date} is older than the "
                f"{MAX_AGE.total_seconds() / 3600:.0f} h freshness limit"
            )
            break
        url = (
            "https://energia.serviciosmin.gob.es/ServiciosRestCarburantes/"
            f"PreciosCarburantes/EstacionesTerrestresHist/FiltroProvincia/"
            f"{date.strftime('%d-%m-%Y')}/{SPAIN_PROVINCE}"
        )
        try:
            data = json.loads(fetch(url))
            rows = data.get("ListaEESSPrecio") or []
            if len(rows) < MIN_ES_STATIONS:
                fallback_error = f"history {date} returned {len(rows)} stations"
                continue
            updated = parse_time(
                data.get("Fecha", ""),
                "%d/%m/%Y %H:%M:%S",
                "MITECO Fecha",
                SPAIN_ZONE,
            )
            require_fresh(updated, f"MITECO history Fecha {updated.date()}")
        except Exception as error:  # noqa: BLE001 - keep looking for a valid fallback
            fallback_error = str(error)
            continue

        # The app can still serve this fallback, but the primary source is
        # degraded. Treat it as a source failure so a lasting URL/API change is
        # reported; the two-day rule avoids alerting on a one-off empty response.
        detail = (
            f"primary empty/failed ({current_error}); using official history "
            f"{updated.date()} with {len(rows)} stations"
        )
        raise CheckError(detail)

    raise CheckError(
        f"primary empty/failed ({current_error}); no usable fallback "
        f"({fallback_error or 'no history response'})"
    )


def check_france() -> str:
    payload = fetch("https://donnees.roulez-eco.fr/opendata/instantane")
    archive = zipfile.ZipFile(BytesIO(payload))
    xml_name = next((name for name in archive.namelist() if name.lower().endswith(".xml")), None)
    if xml_name is None:
        raise CheckError("ZIP has no XML payload")
    root = ET.parse(archive.open(xml_name)).getroot()
    stations = root.findall("pdv")
    if len(stations) < MIN_FR_STATIONS:
        raise CheckError(f"only {len(stations)} stations in XML")
    dates = [
        price.get("maj")
        for station in stations
        for price in station.findall("prix")
        if price.get("maj")
    ]
    if not dates:
        raise CheckError("no price timestamps (maj) in XML")
    updated = parse_time(max(dates), "%Y-%m-%d %H:%M:%S", "Roulez-Éco maj", FRANCE_ZONE)
    require_fresh(updated, "Roulez-Éco maj")
    return f"{len(stations)} stations, latest price {updated.isoformat()}"


def check_italy() -> str:
    prices_url = "https://www.mimit.gov.it/images/exportCSV/prezzo_alle_8.csv"
    stations_url = "https://www.mimit.gov.it/images/exportCSV/anagrafica_impianti_attivi.csv"
    prices = fetch(prices_url).decode("utf-8", errors="replace").splitlines()
    stations = fetch(stations_url).decode("utf-8", errors="replace").splitlines()
    price_rows = prices[2:] if len(prices) > 2 else []
    station_rows = stations[2:] if len(stations) > 2 else []
    if len(price_rows) < MIN_IT_PRICES:
        raise CheckError(f"only {len(price_rows)} price rows")
    if len(station_rows) < MIN_IT_STATIONS:
        raise CheckError(f"only {len(station_rows)} station rows")
    dates: list[datetime] = []
    for line in price_rows:
        columns = line.split("|")
        if len(columns) <= 4:
            continue
        try:
            dates.append(
                datetime.strptime(columns[4], "%d/%m/%Y %H:%M:%S").replace(tzinfo=ITALY_ZONE),
            )
        except ValueError:
            continue
    if not dates:
        raise CheckError("no price timestamps (dtComu) in CSV")
    updated = max(dates)
    require_fresh(updated, "MIMIT dtComu")
    extraction = prices[0] if prices else ""
    return (
        f"{len(price_rows)} price rows / {len(station_rows)} stations, "
        f"latest dtComu {updated.isoformat()}, {extraction}"
    )


def check_portugal() -> str:
    url = (
        "https://precoscombustiveis.dgeg.gov.pt/api/PrecoComb/PesquisarPostos"
        "?qtdPorPagina=50000&pagina=1"
    )
    data = json.loads(fetch(url))
    if data.get("status") is not True:
        raise CheckError(f"API status is {data.get('status')!r}")
    rows = data.get("resultado") or []
    if len(rows) < MIN_PT_ROWS:
        raise CheckError(f"only {len(rows)} rows")
    dates = [
        parse_time(
            row["DataAtualizacao"],
            "%Y-%m-%d %H:%M",
            "DGEG DataAtualizacao",
            PORTUGAL_ZONE,
        )
        for row in rows
        if row.get("DataAtualizacao")
    ]
    if not dates:
        raise CheckError("no DataAtualizacao in rows")
    updated = max(dates)
    require_fresh(updated, "DGEG DataAtualizacao")
    return f"{len(rows)} rows, latest DataAtualizacao {updated.isoformat()}"


def check_slovenia() -> str:
    url = "https://goriva.si/api/v1/search/?position=46.15,14.99&radius=200000&franchise=&name=&o="
    data = json.loads(fetch(url))
    results = data.get("results") or []
    count = data.get("count") or 0
    if count < MIN_SI_COUNT:
        raise CheckError(f"API count is {count}")
    if len(results) < MIN_SI_RESULTS:
        raise CheckError(f"only {len(results)} results on the first page")
    has_price = any(
        isinstance(result.get("prices"), dict)
        and any(value is not None for value in result["prices"].values())
        for result in results
    )
    if not has_price:
        raise CheckError("no numeric prices in the first page")
    return f"count {count}, {len(results)} results on the first page"


def check_croatia() -> str:
    data = json.loads(fetch("https://mzoe-gor.hr/data.json"))
    stations = data.get("postajas") or []
    fuels = data.get("gorivos") or []
    price_count = sum(len(station.get("cjenici") or []) for station in stations)
    if len(stations) < MIN_HR_STATIONS:
        raise CheckError(f"only {len(stations)} stations")
    if len(fuels) < MIN_HR_PRICES:
        raise CheckError(f"only {len(fuels)} fuel definitions")
    if price_count < MIN_HR_PRICES:
        raise CheckError(f"only {price_count} station prices")
    return f"{len(stations)} stations / {len(fuels)} fuels / {price_count} station prices"


CHECKS: dict[str, Callable[[], str]] = {
    "Spain": check_spain,
    "France": check_france,
    "Italy": check_italy,
    "Portugal": check_portugal,
    "Slovenia": check_slovenia,
    "Croatia": check_croatia,
}


def check_with_retries(name: str, check: Callable[[], str]) -> SourceResult:
    errors: list[str] = []
    for attempt in range(1, RETRIES + 1):
        try:
            detail = check()
            return SourceResult(name=name, ok=True, detail=detail)
        except Exception as error:  # noqa: BLE001 - report every failure in the log
            errors.append(str(error))
            if attempt < RETRIES:
                time.sleep(RETRY_DELAY_SECONDS)
    unique_errors = list(dict.fromkeys(errors))
    detail = unique_errors[-1] if len(unique_errors) == 1 else " | ".join(unique_errors)
    return SourceResult(name=name, ok=False, detail=f"{detail} (after {RETRIES} attempts)")


def load_state(path: Path) -> dict:
    if not path.exists():
        return {}
    try:
        value = json.loads(path.read_text(encoding="utf-8"))
        return value if isinstance(value, dict) else {}
    except (OSError, ValueError):
        return {}


def apply_state(result: SourceResult, state: dict, today: str) -> SourceResult:
    failures = state.get("failures")
    if not isinstance(failures, dict):
        failures = {}
        state["failures"] = failures

    previous = failures.get(result.name, 0)
    previous = previous if isinstance(previous, int) and previous >= 0 else 0

    if result.ok:
        failures.pop(result.name, None)
        return SourceResult(result.name, True, result.detail, 0)

    # A manual rerun on the same day must not count as another failed day.
    if state.get("last_checked") != today:
        previous += 1
    failures[result.name] = previous
    return SourceResult(result.name, False, result.detail, previous)


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--state", default=".healthcheck-state.json", help="persistent failure-state file")
    args = parser.parse_args()

    state_path = Path(args.state)
    state = load_state(state_path)
    today = datetime.now(timezone.utc).date().isoformat()
    results: list[SourceResult] = []

    print(f"Checking {len(CHECKS)} official fuel-price sources...", flush=True)
    with concurrent.futures.ThreadPoolExecutor(max_workers=len(CHECKS)) as pool:
        futures = {
            pool.submit(check_with_retries, name, check): name
            for name, check in CHECKS.items()
        }
        for future in concurrent.futures.as_completed(futures):
            results.append(future.result())

    results.sort(key=lambda result: list(CHECKS).index(result.name))
    final_failures: list[SourceResult] = []
    for index, result in enumerate(results):
        result = apply_state(result, state, today)
        results[index] = result
        if result.ok:
            print(f"[OK] {result.name}: {result.detail}", flush=True)
        elif result.consecutive >= 2:
            final_failures.append(result)
            print(f"[FAIL] {result.name}: {result.detail} (failed {result.consecutive} consecutive days)", flush=True)
            print(f"::error title={result.name} source failed::{result.detail}", flush=True)
        else:
            print(f"[WARN] {result.name}: {result.detail} (first failed day; will fail next day if still broken)", flush=True)
            print(f"::warning title={result.name} source warning::{result.detail}", flush=True)

    state["last_checked"] = today
    state_path.write_text(json.dumps(state, indent=2, sort_keys=True) + "\n", encoding="utf-8")

    summary = "\n".join(
        f"- {'OK' if result.ok else ('FAIL' if result.consecutive >= 2 else 'WARN')} **{result.name}**: {result.detail}"
        for result in results
    )
    # GITHUB_STEP_SUMMARY is present in Actions; keep local runs silent.
    if os.environ.get("GITHUB_STEP_SUMMARY"):
        summary_path = Path(os.environ["GITHUB_STEP_SUMMARY"])
        summary_path.write_text(
            f"# Fuel source healthcheck\n\n{summary}\n\n"
            f"Failures are reported after two consecutive UTC days. Data freshness limit: {MAX_AGE.total_seconds() / 3600:.0f} h.\n",
            encoding="utf-8",
        )

    if final_failures:
        print(
            "Healthcheck failed for: "
            + ", ".join(result.name for result in final_failures),
            file=sys.stderr,
        )
        return 1
    print("No source has failed for two consecutive days.", flush=True)
    return 0


if __name__ == "__main__":
    sys.exit(main())
