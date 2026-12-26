#!/usr/bin/env python3
"""Build and validate app/src/main/assets/vehicle_catalog_ir.json from source data.

Keeps all 44 baseline catalog keys intact, normalizes Persian display strings,
validates every field against VehicleCatalogLoader's contract, and writes a
deterministic JSON asset for the offline Android app.
"""

from __future__ import annotations

import argparse
import json
import math
import re
import sys
from collections import Counter
from pathlib import Path

KEY_PATTERN = re.compile(r"^[a-z0-9][a-z0-9._-]*$")

# Preserve all 44 original keys from the initial bundled catalog for backward compatibility.
BASELINE_KEYS = frozenset({
    "ikco-peugeot-206-t2",
    "ikco-peugeot-206-t5",
    "ikco-peugeot-206-sd",
    "ikco-peugeot-207i",
    "ikco-peugeot-405-glx",
    "ikco-peugeot-pars",
    "ikco-samand-lx",
    "ikco-soren-plus",
    "ikco-dena",
    "ikco-dena-plus",
    "ikco-tara",
    "ikco-rana-plus",
    "ikco-arisan-2",
    "ikco-haima-s7",
    "saipa-pride-111",
    "saipa-pride-131",
    "saipa-pride-132",
    "saipa-pride-151",
    "saipa-tiba",
    "saipa-tiba-2",
    "saipa-saina-s",
    "saipa-quick",
    "saipa-shahin",
    "saipa-atlas",
    "parskhodro-l90",
    "parskhodro-sandero",
    "parskhodro-brilliance-h330",
    "mvm-110s",
    "mvm-315",
    "mvm-x22-pro",
    "mvm-x33-cross",
    "mvm-x55-pro",
    "chery-arrizo-5",
    "chery-arrizo-6-pro",
    "chery-tiggo-7-pro",
    "chery-tiggo-8-pro",
    "kerman-jac-j4",
    "kerman-jac-s3",
    "kerman-jac-s5",
    "kerman-kmc-t8",
    "kerman-kmc-j7",
    "bahman-fidelity-prime",
    "bahman-dignity-prime",
    "bahman-mazda-3",
})


def normalize_persian_text(text: str) -> str:
    """Normalize Arabic Yeh/Kaf and collapse whitespace while keeping ZWNJ intact."""
    cleaned = (
        text.replace("ي", "ی")
        .replace("ى", "ی")
        .replace("ك", "ک")
        .strip()
    )
    return re.sub(r"[ \t\r\n]+", " ", cleaned)


def validate_and_transform(source_doc: dict) -> tuple[dict, dict]:
    if source_doc.get("schemaVersion") != 1:
        raise ValueError("Source schemaVersion must be 1.")
    raw_entries = source_doc.get("entries")
    if not isinstance(raw_entries, list) or not raw_entries:
        raise ValueError("Source entries must be a non-empty list.")

    seen_keys: set[str] = set()
    output_entries: list[dict] = []
    brands: Counter[str] = Counter()
    with_tank = 0
    without_tank = 0

    for idx, item in enumerate(raw_entries):
        path = f"entries[{idx}]"
        if not isinstance(item, dict):
            raise ValueError(f"{path} must be an object.")

        key = item.get("key")
        if not isinstance(key, str) or not KEY_PATTERN.match(key):
            raise ValueError(f"{path}.key is invalid: {key!r}")
        if key in seen_keys:
            raise ValueError(f"Duplicate key at {path}: {key}")
        seen_keys.add(key)

        manufacturer = item.get("manufacturer")
        model = item.get("model")
        if not isinstance(manufacturer, str) or not manufacturer.strip():
            raise ValueError(f"{path}.manufacturer must be a nonblank string.")
        if not isinstance(model, str) or not model.strip():
            raise ValueError(f"{path}.model must be a nonblank string.")

        manufacturer = normalize_persian_text(manufacturer)
        model = normalize_persian_text(model)

        variant = item.get("variant")
        if variant is not None:
            if not isinstance(variant, str) or not variant.strip():
                raise ValueError(f"{path}.variant must be null or a nonblank string.")
            variant = normalize_persian_text(variant)

        tank = item.get("tankCapacityLiters")
        if tank is not None:
            if isinstance(tank, bool) or not isinstance(tank, (int, float)):
                raise ValueError(f"{path}.tankCapacityLiters must be a number or null.")
            if not math.isfinite(tank) or tank <= 0.0 or tank > 500.0:
                raise ValueError(f"{path}.tankCapacityLiters out of range (0, 500]: {tank}")
            if isinstance(tank, float) and tank.is_integer():
                tank = int(tank)
            with_tank += 1
        else:
            without_tank += 1

        raw_aliases = item.get("aliases", [])
        if not isinstance(raw_aliases, list):
            raise ValueError(f"{path}.aliases must be a list.")
        aliases: list[str] = []
        seen_aliases: set[str] = set()
        for a_idx, alias in enumerate(raw_aliases):
            if not isinstance(alias, str) or not alias.strip():
                raise ValueError(f"{path}.aliases[{a_idx}] must be a nonblank string.")
            norm_alias = normalize_persian_text(alias)
            lowered = norm_alias.lower()
            if lowered not in seen_aliases:
                seen_aliases.add(lowered)
                aliases.append(norm_alias)

        record: dict = {
            "key": key,
            "manufacturer": manufacturer,
            "model": model,
        }
        if variant is not None:
            record["variant"] = variant
        if tank is not None:
            record["tankCapacityLiters"] = tank
        if aliases:
            record["aliases"] = aliases

        output_entries.append(record)
        brands[manufacturer] += 1

    missing_baseline = sorted(BASELINE_KEYS - seen_keys)
    if missing_baseline:
        raise ValueError(f"Missing baseline keys: {', '.join(missing_baseline)}")

    stats = {
        "total": len(output_entries),
        "brands": len(brands),
        "withTankCapacity": with_tank,
        "withoutTankCapacity": without_tank,
        "topBrands": brands.most_common(10),
    }
    return {"schemaVersion": 1, "entries": output_entries}, stats


def format_catalog_json(doc: dict) -> str:
    """Format entries one-per-line for clean git diffs and compact file size."""
    lines = ["{", f'  "schemaVersion": {doc["schemaVersion"]},', '  "entries": [']
    entries = doc["entries"]
    for idx, entry in enumerate(entries):
        comma = "," if idx < len(entries) - 1 else ""
        serialized = json.dumps(entry, ensure_ascii=False, separators=(", ", ": "))
        lines.append(f"    {serialized}{comma}")
    lines.append("  ]")
    lines.append("}")
    return "\n".join(lines) + "\n"


def main() -> int:
    repo_root = Path(__file__).resolve().parent.parent
    parser = argparse.ArgumentParser(description="Build and validate vehicle_catalog_ir.json")
    parser.add_argument(
        "--source",
        type=Path,
        default=repo_root / "scripts" / "catalog" / "vehicles_ir_source.json",
        help="Path to the curated source JSON file.",
    )
    parser.add_argument(
        "--output",
        type=Path,
        default=repo_root / "app" / "src" / "main" / "assets" / "vehicle_catalog_ir.json",
        help="Path to write the bundled Android asset JSON.",
    )
    parser.add_argument(
        "--check",
        action="store_true",
        help="Validate source and check that output matches without writing.",
    )
    args = parser.parse_args()

    source_doc = json.loads(args.source.read_text(encoding="utf-8"))
    output_doc, stats = validate_and_transform(source_doc)
    rendered = format_catalog_json(output_doc)

    if args.check:
        current = args.output.read_text(encoding="utf-8")
        if current != rendered:
            print("ERROR: vehicle_catalog_ir.json is out of sync with source.", file=sys.stderr)
            return 1
        print(f"OK: {stats['total']} entries across {stats['brands']} brands are up to date.")
        return 0

    args.output.parent.mkdir(parents=True, exist_ok=True)
    args.output.write_text(rendered, encoding="utf-8")
    print(
        f"Wrote {args.output} — {stats['total']} vehicles, {stats['brands']} brands, "
        f"{stats['withTankCapacity']} with tank capacity, {stats['withoutTankCapacity']} without."
    )
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
