#!/usr/bin/env python3
"""Verify approved archive samples or their FileLab outputs under a synthetic SAF tree."""
import argparse
import hashlib
import json
from pathlib import Path, PurePosixPath
import re
import shlex
import subprocess

ROOT = Path(__file__).resolve().parents[1]
ASSETS = ROOT / "app/src/androidTest/assets/filelab"


def adb_shell(*words):
    return subprocess.check_output(["adb", "shell", shlex.join(words)], text=True).strip()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("fixture", nargs="?", help="One fixture stem (default: all host fixtures)")
    parser.add_argument("--handset-output", help="Exact synthetic output directory to inspect via ADB")
    parser.add_argument("--only", help="Single expected file after selective extraction")
    args = parser.parse_args()
    manifest = json.loads((ASSETS / "expected.json").read_text())
    if args.fixture and args.fixture not in manifest:
        parser.error("unknown fixture")
    if args.handset_output:
        path = PurePosixPath(args.handset_output)
        if (not args.fixture or ".." in path.parts or len(path.parts) < 5 or
                path.parts[:3] != ("/", "sdcard", "Documents") or
                not re.fullmatch(r"DroidLab-Synthetic-[A-Za-z0-9-]+", path.parts[3])):
            parser.error("supply one fixture and an output subfolder of the synthetic test tree")
    for name, fixture in manifest.items():
        if args.fixture and name != args.fixture:
            continue
        archive = ASSETS / fixture["archive"]
        if hashlib.sha256(archive.read_bytes()).hexdigest() != fixture["sha256"]:
            raise SystemExit(f"{name}: source checksum mismatch")
        expected = fixture["files"]
        dirs = set(fixture["directories"])
        if args.only:
            if args.only not in expected:
                parser.error("selection is not a fixture file")
            expected = {args.only: expected[args.only]}
            dirs = {str(p) for p in PurePosixPath(args.only).parents if str(p) != "."}
        if args.handset_output:
            root = str(path) + "/"
            for kind, wanted in [("f", set(expected)), ("d", dirs)]:
                listing = adb_shell("find", str(path), "-mindepth", "1", "-type", kind)
                actual = {item.removeprefix(root) for item in listing.splitlines()}
                if actual != wanted:
                    raise SystemExit(f"{name}: extracted {kind} names differ")
            for member, digest in expected.items():
                actual = adb_shell("sha256sum", root + member).split()[0]
                if actual != digest:
                    raise SystemExit(f"{name}: output checksum mismatch")
        else:
            listing = subprocess.check_output(["bsdtar", "-tf", archive], text=True).splitlines()
            if {entry.rstrip("/") for entry in listing} != set(fixture["files"]) | set(fixture["directories"]):
                raise SystemExit(f"{name}: archive entry names differ")
            for member, digest in expected.items():
                data = subprocess.check_output(["bsdtar", "-xOf", archive, "--", member])
                if hashlib.sha256(data).hexdigest() != digest:
                    raise SystemExit(f"{name}: member checksum mismatch")
        print(f"{name}: verified {len(expected)} file(s) and {len(dirs)} directories")


if __name__ == "__main__":
    main()
