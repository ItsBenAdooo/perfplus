#!/usr/bin/env python3
"""Generate a Modrinth .mrpack manifest pairing PerfPlus with Fabulously Optimized 1.21.11 mods.

Never bundles third-party JARs: outputs an installation checklist / Modrinth index
referencing official Modrinth project slugs (with optional --resolve to fetch exact
latest 1.21.11 Fabric download URLs + SHA-512 hashes when network access is available).
"""

from __future__ import annotations

import argparse
import json
import sys
import urllib.parse
import urllib.request
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
STACK_PATH = ROOT / "src" / "main" / "resources" / "assets" / "perfplus" / "fo-stack.json"
DEFAULT_OUT = ROOT / "dist" / "perfplus-fo-companion.index.json"


def load_stack(path: Path) -> dict:
    with path.open("r", encoding="utf-8") as f:
        return json.load(f)


def resolve_modrinth_file(slug: str, mc_version: str, loader: str) -> dict | None:
    params = urllib.parse.urlencode({
        "loaders": json.dumps([loader]),
        "game_versions": json.dumps([mc_version]),
    })
    url = f"https://api.modrinth.com/v2/project/{urllib.parse.quote(slug)}/version?{params}"
    req = urllib.request.Request(url, headers={"User-Agent": "PerfPlus-ManifestGenerator/1.0"})
    with urllib.request.urlopen(req, timeout=15) as resp:
        versions = json.loads(resp.read().decode("utf-8"))
    if not versions:
        return None
    ver = versions[0]
    files = ver.get("files") or []
    primary = next((fl for fl in files if fl.get("primary")), files[0] if files else None)
    if not primary:
        return None
    return {
        "path": f"mods/{primary['filename']}",
        "hashes": {
            "sha1": primary["hashes"]["sha1"],
            "sha512": primary["hashes"]["sha512"],
        },
        "env": {
            "client": "required",
            "server": "unsupported",
        },
        "downloads": [primary["url"]],
        "fileSize": primary["size"],
        "_meta": {
            "projectSlug": slug,
            "versionNumber": ver.get("version_number", ""),
        },
    }


def build_index(stack: dict, include_optional: bool, resolve: bool) -> dict:
    mc_version = stack["minecraft"]
    loader = stack["loader"]
    entries = []
    unresolved = []

    for mod in stack["mods"]:
        if not include_optional and not mod.get("recommended", True):
            continue
        if resolve:
            resolved = resolve_modrinth_file(mod["slug"], mc_version, loader)
            if resolved is None:
                unresolved.append(mod["slug"])
            else:
                entries.append(resolved)
        else:
            entries.append({
                "projectSlug": mod["slug"],
                "modId": mod["id"],
                "name": mod["name"],
                "category": mod["category"],
                "role": mod["role"],
                "perfplusOverlap": bool(mod.get("perfplusOverlap", False)),
                "recommended": bool(mod.get("recommended", True)),
                "clientOnly": True,
                "modrinthUrl": f"https://modrinth.com/mod/{mod['slug']}",
            })

    return {
        "formatVersion": 1,
        "game": "minecraft",
        "name": "PerfPlus + Fabulously Optimized Companion Stack",
        "versionId": "1.0.0+1.21.11",
        "summary": (
            "Pairs PerfPlus with official Fabulously Optimized 12.x (1.21.11) performance mods "
            "via Modrinth references without redistributing third-party JARs."
        ),
        "dependencies": {
            "minecraft": mc_version,
            "fabric-loader": "0.18.1",
        },
        "resolved": resolve,
        "files": entries,
        "unresolved": unresolved,
    }


def main(argv: list[str] | None = None) -> int:
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--stack", type=Path, default=STACK_PATH)
    parser.add_argument("--out", type=Path, default=DEFAULT_OUT)
    parser.add_argument("--include-optional", action="store_true")
    parser.add_argument("--resolve", action="store_true", help="Query Modrinth API for exact URLs and hashes.")
    parser.add_argument("--dry-run", action="store_true", help="Validate and print summary without writing output.")
    args = parser.parse_args(argv)

    stack = load_stack(args.stack)
    index = build_index(stack, include_optional=args.include_optional, resolve=args.resolve)

    if args.dry_run:
        print(f"DRY RUN OK: {len(index['files'])} entries for MC {index['dependencies']['minecraft']} ({args.stack.name})")
        return 0

    args.out.parent.mkdir(parents=True, exist_ok=True)
    with args.out.open("w", encoding="utf-8") as f:
        json.dump(index, f, indent=2)
        f.write("\n")
    print(f"Wrote {args.out} ({len(index['files'])} entries, {len(index['unresolved'])} unresolved)")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
