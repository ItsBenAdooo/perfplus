#!/usr/bin/env python3
"""Stdlib-only static validator for PerfPlus (Minecraft 1.21.11 Fabric).

Runs in CI before `gradle build` and locally in environments without a JDK/Gradle
toolchain to catch metadata, Mixin registration, translation, catalog, link, and
basic Java syntax errors early.
"""

from __future__ import annotations

import json
import re
import struct
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
MAIN_JAVA = ROOT / "src" / "main" / "java"
RESOURCES = ROOT / "src" / "main" / "resources"


def read_properties(path: Path) -> dict[str, str]:
    props: dict[str, str] = {}
    for raw in path.read_text(encoding="utf-8").splitlines():
        line = raw.strip()
        if not line or line.startswith("#") or "=" not in line:
            continue
        k, v = line.split("=", 1)
        props[k.strip()] = v.strip()
    return props


def class_to_java_path(fqcn: str) -> Path:
    return MAIN_JAVA / (fqcn.replace(".", "/") + ".java")


def strip_java_comments_and_strings(src: str) -> str:
    out: list[str] = []
    i = 0
    n = len(src)
    while i < n:
        ch = src[i]
        nxt = src[i + 1] if i + 1 < n else ""
        if ch == "/" and nxt == "/":
            i += 2
            while i < n and src[i] != "\n":
                i += 1
        elif ch == "/" and nxt == "*":
            i += 2
            while i + 1 < n and not (src[i] == "*" and src[i + 1] == "/"):
                i += 1
            i += 2
        elif ch == '"':
            i += 1
            while i < n:
                if src[i] == "\\":
                    i += 2
                    continue
                if src[i] == '"':
                    i += 1
                    break
                i += 1
            out.append('""')
        elif ch == "'":
            i += 1
            while i < n:
                if src[i] == "\\":
                    i += 2
                    continue
                if src[i] == "'":
                    i += 1
                    break
                i += 1
            out.append("''")
        else:
            out.append(ch)
            i += 1
    return "".join(out)


def check_required_files(errors: list[str]) -> None:
    required = [
        "build.gradle",
        "gradle.properties",
        "settings.gradle",
        "gradle/wrapper/gradle-wrapper.properties",
        ".github/workflows/build.yml",
        "LICENSE",
        "README.md",
        "docs/FABULOUSLY_OPTIMIZED.md",
        "docs/ANTI_CHEAT_SAFETY.md",
        "scripts/generate-mrpack.py",
        "src/main/resources/fabric.mod.json",
        "src/main/resources/perfplus.mixins.json",
        "src/main/resources/assets/perfplus/fo-stack.json",
        "src/main/resources/assets/perfplus/lang/en_us.json",
        "src/main/resources/assets/perfplus/icon.png",
    ]
    for rel in required:
        if not (ROOT / rel).is_file():
            errors.append(f"Missing required file: {rel}")


def check_icon(errors: list[str]) -> None:
    icon_path = RESOURCES / "assets" / "perfplus" / "icon.png"
    if not icon_path.is_file():
        return
    data = icon_path.read_bytes()
    if len(data) < 24 or data[:8] != b"\x89PNG\r\n\x1a\n" or data[12:16] != b"IHDR":
        errors.append("icon.png is not a valid PNG file")
        return
    width, height = struct.unpack(">II", data[16:24])
    if width <= 0 or width != height:
        errors.append(f"icon.png must be square, got {width}x{height}")


def check_json_and_metadata(errors: list[str]) -> None:
    props = read_properties(ROOT / "gradle.properties")
    fabric_mod = json.loads((RESOURCES / "fabric.mod.json").read_text(encoding="utf-8"))
    mixins_cfg = json.loads((RESOURCES / "perfplus.mixins.json").read_text(encoding="utf-8"))
    fo_stack = json.loads((RESOURCES / "assets" / "perfplus" / "fo-stack.json").read_text(encoding="utf-8"))
    lang = json.loads((RESOURCES / "assets" / "perfplus" / "lang" / "en_us.json").read_text(encoding="utf-8"))

    # fabric.mod.json checks
    if fabric_mod.get("environment") != "client":
        errors.append(f"fabric.mod.json environment must be 'client', got {fabric_mod.get('environment')!r}")
    if fabric_mod.get("license") != "MIT":
        errors.append(f"fabric.mod.json license mismatch: {fabric_mod.get('license')!r}")
    if fabric_mod.get("id") != "perfplus":
        errors.append(f"fabric.mod.json id mismatch: {fabric_mod.get('id')!r}")
    for group, classes in fabric_mod.get("entrypoints", {}).items():
        for cls in classes:
            if not class_to_java_path(cls).is_file():
                errors.append(f"Entrypoint {group} -> {cls} missing Java source file")
    for mixin_file in fabric_mod.get("mixins", []):
        if not (RESOURCES / mixin_file).is_file():
            errors.append(f"fabric.mod.json references missing mixin config: {mixin_file}")

    # perfplus.mixins.json checks
    if mixins_cfg.get("compatibilityLevel") != "JAVA_21":
        errors.append(f"perfplus.mixins.json compatibilityLevel must be JAVA_21, got {mixins_cfg.get('compatibilityLevel')!r}")
    pkg = mixins_cfg.get("package", "")
    mixin_dir = MAIN_JAVA / pkg.replace(".", "/")
    registered = set(mixins_cfg.get("client", []))
    for name in sorted(registered):
        if not (mixin_dir / f"{name}.java").is_file():
            errors.append(f"Registered mixin missing source file: {pkg}.{name}")
    if mixin_dir.is_dir():
        on_disk = {p.stem for p in mixin_dir.glob("*.java")}
        for extra in sorted(on_disk - registered):
            errors.append(f"Unregistered mixin source file in {pkg}: {extra}")

    # fo-stack.json checks
    mc_ver = props.get("minecraft_version")
    loader_ver = props.get("loader_version")
    if fo_stack.get("minecraft") != mc_ver:
        errors.append(f"fo-stack.json minecraft={fo_stack.get('minecraft')!r} != gradle.properties {mc_ver!r}")
    if fo_stack.get("loader") != "fabric":
        errors.append(f"fo-stack.json loader must be 'fabric', got {fo_stack.get('loader')!r}")

    mods = fo_stack.get("mods", [])
    if not mods:
        errors.append("fo-stack.json contains no mods")
    seen_ids: set[str] = set()
    seen_slugs: set[str] = set()
    suggests = set(fabric_mod.get("suggests", {}).keys())
    for mod in mods:
        for field in ("id", "name", "slug", "category", "role"):
            if not mod.get(field):
                errors.append(f"fo-stack.json entry missing non-empty {field!r}: {mod}")
        mod_id = mod.get("id", "")
        slug = mod.get("slug", "")
        if mod_id in seen_ids:
            errors.append(f"Duplicate id in fo-stack.json: {mod_id}")
        if slug in seen_slugs:
            errors.append(f"Duplicate slug in fo-stack.json: {slug}")
        seen_ids.add(mod_id)
        seen_slugs.add(slug)
        if mod_id and mod_id not in suggests:
            errors.append(f"fo-stack.json mod {mod_id!r} missing from fabric.mod.json suggests")

    # generate-mrpack.py fabric-loader consistency
    mrpack_src = (ROOT / "scripts" / "generate-mrpack.py").read_text(encoding="utf-8")
    if loader_ver and f'"fabric-loader": "{loader_ver}"' not in mrpack_src:
        errors.append(f"scripts/generate-mrpack.py fabric-loader does not match gradle.properties ({loader_ver})")

    # Config fields vs screen, sanitizedCopy, README, and translations
    cfg_src = (MAIN_JAVA / "com/itsbenadooo/perfplus/config/PerfPlusConfig.java").read_text(encoding="utf-8")
    screen_src = (MAIN_JAVA / "com/itsbenadooo/perfplus/gui/PerfPlusConfigScreen.java").read_text(encoding="utf-8")
    readme_src = (ROOT / "README.md").read_text(encoding="utf-8")

    cfg_fields = re.findall(r"^\s*public\s+(?:boolean|int|float|double)\s+(\w+)\s*=", cfg_src, re.MULTILINE)
    if not cfg_fields:
        errors.append("Could not extract public config fields from PerfPlusConfig.java")
    for field in cfg_fields:
        if f"copy.{field} = this.{field};" not in cfg_src:
            errors.append(f"PerfPlusConfig.sanitizedCopy() missing field: {field}")
        if f"draft.{field}" not in screen_src:
            errors.append(f"PerfPlusConfigScreen missing control for config field: {field}")
        if f"`{field}`" not in readme_src:
            errors.append(f"README.md missing config option documentation: {field}")

    # Translation keys referenced in PerfPlusConfigScreen
    literal_keys = set(re.findall(r'"(perfplus\.[a-zA-Z0-9_.]+)"', screen_src))
    for key in sorted(literal_keys):
        if key not in lang:
            errors.append(f"Missing translation key in en_us.json: {key}")
        if key.startswith("perfplus.option.") and f"{key}.tooltip" not in lang:
            errors.append(f"Missing tooltip translation key in en_us.json: {key}.tooltip")


def check_java_sources(errors: list[str]) -> None:
    java_files = sorted((ROOT / "src").rglob("*.java"))
    if not java_files:
        errors.append("No Java files found under src/")
        return

    for path in java_files:
        rel = path.relative_to(ROOT)
        src = path.read_text(encoding="utf-8")

        if any(marker in src for marker in ("<<<<<<<", "=======", ">>>>>>>")):
            errors.append(f"Merge conflict marker in {rel}")

        pkg_match = re.search(r"^\s*package\s+([a-zA-Z0-9_.]+)\s*;", src, re.MULTILINE)
        if not pkg_match:
            errors.append(f"Missing package declaration in {rel}")
        else:
            pkg_rel = Path(*pkg_match.group(1).split(".")) / path.name
            expected_suffix = str(pkg_rel)
            if not str(rel).endswith(expected_suffix):
                errors.append(f"Package {pkg_match.group(1)} does not match path {rel}")

        cleaned = strip_java_comments_and_strings(src)
        for open_ch, close_ch in (("{", "}"), ("(", ")"), ("[", "]")):
            if cleaned.count(open_ch) != cleaned.count(close_ch):
                errors.append(f"Unbalanced {open_ch}{close_ch} in {rel}")


def check_no_bundled_jars(errors: list[str]) -> None:
    for jar in sorted(ROOT.rglob("*.jar")):
        rel = jar.relative_to(ROOT)
        if rel == Path("gradle/wrapper/gradle-wrapper.jar") or rel.parts[0] == "build":
            continue
        errors.append(f"Unexpected bundled JAR in repo: {rel}")


def check_markdown_links(errors: list[str]) -> None:
    md_files = [ROOT / "README.md", *sorted((ROOT / "docs").glob("*.md"))]
    link_re = re.compile(r"\[[^\]]+\]\(([^)]+)\)")
    for md in md_files:
        if not md.is_file():
            continue
        text = md.read_text(encoding="utf-8")
        for target in link_re.findall(text):
            if target.startswith(("http://", "https://", "mailto:", "#")):
                continue
            path_part = target.split("#", 1)[0]
            if not path_part:
                continue
            resolved = (md.parent / path_part).resolve()
            if not resolved.exists():
                errors.append(f"Broken link in {md.relative_to(ROOT)}: {target}")


def check_mrpack_script(errors: list[str]) -> None:
    script = ROOT / "scripts" / "generate-mrpack.py"
    for extra in (["--dry-run"], ["--dry-run", "--include-optional"]):
        proc = subprocess.run(
            [sys.executable, str(script), *extra],
            capture_output=True,
            text=True,
            check=False,
        )
        if proc.returncode != 0:
            errors.append(f"generate-mrpack.py {' '.join(extra)} failed: {proc.stderr.strip() or proc.stdout.strip()}")


def main() -> int:
    errors: list[str] = []
    check_required_files(errors)
    check_icon(errors)
    if not errors:
        check_json_and_metadata(errors)
    check_java_sources(errors)
    check_no_bundled_jars(errors)
    check_markdown_links(errors)
    check_mrpack_script(errors)

    if errors:
        print(f"VALIDATION FAILED ({len(errors)} issue(s)):", file=sys.stderr)
        for err in errors:
            print(f"  - {err}", file=sys.stderr)
        return 1

    print("VALIDATION OK: files, PNG icon, metadata, mixins, FO stack, translations, Java syntax, links, and mrpack script passed.")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
