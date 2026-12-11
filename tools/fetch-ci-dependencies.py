#!/usr/bin/env python3
"""Verify and provision the pinned JARs for the trusted full GitHub build."""

import argparse
import hashlib
import json
import re
import subprocess
import sys
import tempfile
from pathlib import Path
from urllib.parse import unquote, urlsplit


MANIFEST = Path(__file__).resolve().parents[1] / "libs/dependencies.json"


def read_downloads():
    manifest = json.loads(MANIFEST.read_text(encoding="utf-8"))
    downloads = {}
    for dependency in manifest["dependencies"]:
        if not (dependency["required"] or dependency.get("ciRequired")):
            continue

        identity = dependency["modId"]
        url = dependency.get("downloadUrl", "")
        checksum = dependency.get("ciSha256") or dependency.get("sha256") or ""
        parsed = urlsplit(url)
        name = unquote(parsed.path.rsplit("/", 1)[-1])
        if (
            parsed.scheme != "https"
            or not parsed.hostname
            or parsed.username is not None
            or re.fullmatch(r"[a-zA-Z0-9._+\-]+\.jar", name) is None
            or re.fullmatch(dependency["filenamePattern"], name) is None
            or re.fullmatch(r"[0-9a-f]{64}", checksum) is None
        ):
            raise ValueError(f"{identity} must pin an HTTPS JAR URL and its SHA-256")
        if name in downloads:
            raise ValueError(f"Duplicate CI dependency filename: {name}")
        downloads[name] = (url, checksum)

    if not downloads:
        raise ValueError("No required CI dependencies are pinned")
    return downloads


def download_jars(downloads, output_dir):
    output_dir.parent.mkdir(parents=True, exist_ok=True)
    if output_dir.exists():
        raise ValueError(f"The CI output directory must be new: {output_dir}")
    with tempfile.TemporaryDirectory(dir=output_dir.parent) as temp_dir:
        staging = Path(temp_dir) / "mods"
        staging.mkdir()
        for name, (url, expected) in downloads.items():
            path = staging / name
            subprocess.run(
                ["curl", "--fail", "--silent", "--show-error", "--location",
                 "--retry", "3", "--connect-timeout", "20", "--max-time", "180",
                 "--proto", "=https", "--proto-redir", "=https",
                 "--output", str(path), "--", url],
                check=True,
            )
            with path.open("rb") as artifact:
                actual = hashlib.file_digest(artifact, "sha256").hexdigest()
            if actual != expected:
                raise ValueError(f"{name}: SHA-256 mismatch (expected {expected}, got {actual})")
            print(f"Verified {name}", flush=True)
        staging.rename(output_dir)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    mode = parser.add_mutually_exclusive_group(required=True)
    mode.add_argument("--check", action="store_true", help="check the pins without downloading")
    mode.add_argument("--output-dir", type=Path, help="new directory for verified JARs")
    args = parser.parse_args()

    try:
        downloads = read_downloads()
        if args.check:
            print(f"Validated {len(downloads)} CI dependency pins")
        else:
            download_jars(downloads, args.output_dir.resolve())
    except (OSError, ValueError, subprocess.CalledProcessError) as error:
        print(f"CI dependency setup failed: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
