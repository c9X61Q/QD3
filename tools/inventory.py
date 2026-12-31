#!/usr/bin/env python3
"""Export QQ Activity declarations for the coverage audit. Does not run QQ."""

import argparse
import csv
import hashlib
from pathlib import Path
import re
import subprocess


def inventory(tree):
    entries = []
    current = None
    level = 0
    package = ""
    for line in tree.splitlines():
        stripped = line.lstrip()
        depth = len(line) - len(stripped)
        if stripped.startswith('A: package="'):
            package = stripped.split('"')[1]
        if stripped.startswith("E: "):
            if current and depth <= level:
                entries.append(current)
                current = None
            kind = stripped.split()[1]
            if kind in ("activity", "activity-alias"):
                current = {"kind": kind, "process": package, "reachability": "unknown"}
                level = depth
        if current is None or depth != level + 2:
            continue
        found = re.match(r'A: http://schemas.android.com/apk/res/android:(\w+)\(0x[0-9a-f]+\)=(.*)', stripped)
        if not found:
            continue
        key, value = found.groups()
        if key in {"name", "process", "targetActivity", "exported"}:
            current[key] = value.split('"')[1] if value.startswith('"') else value.split()[0]
    if current:
        entries.append(current)
    for item in entries:
        for key in ("name", "targetActivity"):
            if key in item:
                value = item[key]
                if value.startswith("."):
                    item[key] = package + value
                elif "." not in value:
                    item[key] = package + "." + value
        if item["process"].startswith(":"):
            item["process"] = package + item["process"]
    return sorted(entries, key=lambda row: (row.get("name", ""), row["kind"]))


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("apk", type=Path)
    parser.add_argument("--aapt2", required=True)
    parser.add_argument("--output", required=True, type=Path)
    args = parser.parse_args()
    tree = subprocess.check_output([
        args.aapt2, "dump", "xmltree", str(args.apk), "--file", "AndroidManifest.xml"
    ], text=True, encoding="utf-8")
    rows = inventory(tree)
    fields = ["kind", "name", "targetActivity", "process", "exported", "reachability"]
    if not rows or any(not row.get("name") for row in rows):
        raise SystemExit("Could not enumerate the supplied manifest")
    with args.output.open("w", encoding="utf-8", newline="") as out:
        writer = csv.DictWriter(out, fieldnames=fields, lineterminator="\n")
        writer.writeheader()
        writer.writerows(rows)
    with args.apk.open("rb") as source:
        digest = hashlib.file_digest(source, "sha256").hexdigest()
    print(f"{len(rows)} declarations from APK SHA-256 {digest}")


if __name__ == "__main__":
    main()
