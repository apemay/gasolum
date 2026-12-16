#!/usr/bin/env python3
"""Generate docs/assets/countries-map.png from Natural Earth data.

Usage:
    python tools/map/generate_countries_map.py
    python tools/map/generate_countries_map.py --data /path/to/ne_50m_admin_0_countries.geojson

The script downloads the Natural Earth 1:50m country dataset when --data is not
provided. It uses a Lambert conformal conic projection and a complete framing
that includes the Canary Islands. No country labels are drawn so the same image
works for every README language.
"""

from __future__ import annotations

import argparse
import math
import tempfile
import urllib.request
from pathlib import Path

import matplotlib
matplotlib.use("Agg")
import matplotlib.pyplot as plt
import numpy as np
from matplotlib.patches import Polygon

NATURAL_EARTH_URL = (
    "https://raw.githubusercontent.com/nvkelso/natural-earth-vector/"
    "master/geojson/ne_50m_admin_0_countries.geojson"
)
SUPPORTED = {
    "Spain": "Spain",
    "France": "France",
    "Portugal": "Portugal",
    "Italy": "Italy",
    "Slovenia": "Slovenia",
    "Croatia": "Croatia",
}
OCEAN = "#F4F9F6"
OTHER = "#E3ECE6"
SUPPORTED_FILL = "#2E7D32"
BORDER = "#B7C8BC"
SUPPORTED_BORDER = "#1B5E20"


def make_lcc(lat1: float, lat2: float, lat0: float, lon0: float):
    """Return a Lambert conformal conic projection function in degrees."""
    p1, p2, p0 = map(math.radians, (lat1, lat2, lat0))
    n = math.log(math.cos(p1) / math.cos(p2)) / math.log(
        math.tan(math.pi / 4 + p2 / 2) / math.tan(math.pi / 4 + p1 / 2)
    )
    f = math.cos(p1) * math.tan(math.pi / 4 + p1 / 2) ** n / n
    rho0 = f / math.tan(math.pi / 4 + p0 / 2) ** n

    def project(lon, lat):
        lon = np.radians(lon)
        lat = np.radians(lat)
        rho = f / np.tan(np.pi / 4 + lat / 2) ** n
        theta = n * (lon - math.radians(lon0))
        return rho * np.sin(theta), rho0 - rho * np.cos(theta)

    return project


def projected_bounds(project, lon0, lon1, lat0, lat1):
    lons = np.linspace(lon0, lon1, 240)
    lats = np.linspace(lat0, lat1, 240)
    edge_lon = np.concatenate([lons, lons, np.full(240, lon0), np.full(240, lon1)])
    edge_lat = np.concatenate([np.full(240, lat0), np.full(240, lat1), lats, lats])
    xs, ys = project(edge_lon, edge_lat)
    return float(xs.min()), float(xs.max()), float(ys.min()), float(ys.max())


def canary_extent(project, features):
    """Return the projected left/bottom edge of the Canary Islands."""
    xs = []
    ys = []
    for feature in features:
        if feature.get("properties", {}).get("ADMIN") != "Spain":
            continue
        for polygon in geometry_polygons(feature.get("geometry")):
            ring = np.asarray(polygon[0], dtype=float)
            if ring.size == 0:
                continue
            if (
                ring[:, 0].min() > -13.0
                or ring[:, 0].max() < -19.0
                or ring[:, 1].min() > 30.0
                or ring[:, 1].max() < 27.0
            ):
                continue
            px, py = project(ring[:, 0], ring[:, 1])
            xs.extend(px.tolist())
            ys.extend(py.tolist())
    if not xs:
        raise RuntimeError("Canary Islands geometry not found in the dataset")
    return min(xs), min(ys)


def geometry_polygons(geometry):
    if not geometry:
        return []
    if geometry.get("type") == "Polygon":
        return [geometry["coordinates"]]
    if geometry.get("type") == "MultiPolygon":
        return geometry["coordinates"]
    return []


def intersects(xs, ys, bounds, margin=0.0):
    x0, x1, y0, y1 = bounds
    return not (
        xs.max() < x0 - margin
        or xs.min() > x1 + margin
        or ys.max() < y0 - margin
        or ys.min() > y1 + margin
    )


def load_features(path: Path):
    import json

    with path.open(encoding="utf-8") as handle:
        return json.load(handle)["features"]


def draw_countries(ax, features, project, bounds):
    for feature in features:
        name = feature.get("properties", {}).get("ADMIN")
        supported = name in SUPPORTED
        for polygon in geometry_polygons(feature.get("geometry")):
            ring = np.asarray(polygon[0], dtype=float)
            if ring.size == 0:
                continue
            xs, ys = project(ring[:, 0], ring[:, 1])
            if not intersects(xs, ys, bounds):
                continue
            ax.add_patch(
                Polygon(
                    np.column_stack([xs, ys]),
                    closed=True,
                    facecolor=SUPPORTED_FILL if supported else OTHER,
                    edgecolor=SUPPORTED_BORDER if supported else BORDER,
                    linewidth=0.55 if supported else 0.35,
                    zorder=3 if supported else 2,
                )
            )

    x0, x1, y0, y1 = bounds
    ax.set_xlim(x0, x1)
    ax.set_ylim(y0, y1)
    ax.set_aspect("equal", adjustable="box")
    ax.set_facecolor(OCEAN)
    ax.axis("off")



def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--data", type=Path, default=None)
    parser.add_argument(
        "--out",
        type=Path,
        default=Path(__file__).resolve().parents[2] / "docs" / "assets" / "countries-map.png",
    )
    args = parser.parse_args()

    if args.data is None:
        cache = Path(tempfile.gettempdir()) / "gasolum-ne_50m_admin_0_countries.geojson"
        if not cache.exists():
            print(f"Downloading Natural Earth data to {cache}")
            with urllib.request.urlopen(NATURAL_EARTH_URL, timeout=120) as response:
                cache.write_bytes(response.read())
        data_path = cache
    else:
        data_path = args.data

    features = load_features(data_path)
    project = make_lcc(38.0, 50.0, 44.0, 10.0)
    x0, x1, _, y1 = projected_bounds(project, -18.25, 20.2, 27.55, 51.4)
    canary_x, canary_y = canary_extent(project, features)
    bounds = (min(x0, canary_x) - 0.03, x1, canary_y - 0.03, y1)

    fig = plt.figure(figsize=(16, 9.4), dpi=110)
    fig.patch.set_alpha(0.0)
    ax = fig.add_axes([0.0, 0.0, 1.0, 1.0])
    draw_countries(ax, features, project, bounds)
    ax.patch.set_alpha(0.0)
    ax.set_axis_off()
    fig.subplots_adjust(left=0, right=1, top=1, bottom=0)
    args.out.parent.mkdir(parents=True, exist_ok=True)
    fig.savefig(
        args.out,
        bbox_inches="tight",
        pad_inches=0,
        transparent=True,
        facecolor="none",
    )
    plt.close(fig)
    print(args.out)


if __name__ == "__main__":
    main()
