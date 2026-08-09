#!/usr/bin/env python3
"""Generate the compact Azan city index from official GeoNames dump files."""

from __future__ import annotations

import argparse
from pathlib import Path
import zipfile


def clean(value: str) -> str:
    return value.replace("\t", " ").replace("\n", " ").strip()


def parse_country_names(path: Path) -> dict[str, str]:
    countries: dict[str, str] = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        if not line or line.startswith("#"):
            continue
        fields = line.split("\t")
        countries[fields[0]] = fields[4]
    return countries


def parse_admin_names(path: Path) -> dict[str, str]:
    admins: dict[str, str] = {}
    for line in path.read_text(encoding="utf-8").splitlines():
        fields = line.split("\t")
        if len(fields) >= 2:
            admins[fields[0]] = fields[1]
    return admins


def generate(cities_zip: Path, countries_path: Path, admins_path: Path, output: Path) -> None:
    countries = parse_country_names(countries_path)
    admins = parse_admin_names(admins_path)
    rows: list[str] = []
    with zipfile.ZipFile(cities_zip) as archive:
        member = next(name for name in archive.namelist() if name.endswith(".txt"))
        lines = archive.read(member).decode("utf-8").splitlines()

    for line in lines:
        fields = line.split("\t")
        if len(fields) < 19:
            continue
        country_code = fields[8]
        admin = admins.get(f"{country_code}.{fields[10]}", "")
        values = [
            fields[1],
            fields[2],
            admin,
            countries.get(country_code, country_code),
            fields[4],
            fields[5],
            fields[17],
            fields[14] or "0",
        ]
        rows.append("\t".join(clean(value) for value in values))

    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text("\n".join(rows) + "\n", encoding="utf-8")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--cities-zip", type=Path, required=True)
    parser.add_argument("--countries", type=Path, required=True)
    parser.add_argument("--admins", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    args = parser.parse_args()
    generate(args.cities_zip, args.countries, args.admins, args.output)


if __name__ == "__main__":
    main()
