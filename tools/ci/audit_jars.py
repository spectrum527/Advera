#!/usr/bin/env python3
"""Workspace cleanroom audit and 5-target production JAR contract verifier for Advera (avera)."""

from __future__ import annotations

import argparse
import hashlib
import json
import re
import subprocess
import sys
import zipfile
from pathlib import Path

REPO_ROOT = Path(__file__).resolve().parent.parent.parent

EXPECTED_OWN_CLASS_PREFIX = "com/advera/avera/"

FORBIDDEN_BUNDLED_CLASS_PREFIXES = (
    "com/machinera/",
    "com/industrialage/",
    "com/ecolera/",
    "com/transitera/",
    "com/monetera/",
    "com/computera/",
    "com/wikiera/",
    "com/erawiki/",
    "mezz/jei/",
    "dev/emi/emi/",
    "snownee/jade/",
    "mcp/mobius/waila/",
    "mcjty/theoneprobe/",
    "top/theillusivec4/curios/",
)

OPTIONAL_MOD_BYTECODE_PREFIXES = (
    (b"mezz/jei", b"mezz.jei"),
    (b"dev/emi/emi", b"dev.emi.emi"),
    (b"snownee/jade", b"snownee.jade"),
    (b"mcp/mobius/waila", b"mcp.mobius.waila"),
    (b"mcjty/theoneprobe", b"mcjty.theoneprobe"),
    (b"top/theillusivec4/curios", b"top.theillusivec4.curios"),
    (b"com/wikiera", b"com.wikiera"),
)

OPTIONAL_ADVENTURE_MODS = (
    "twilightforest",
    "aether",
    "aether_ii",
    "cataclysm",
    "iceandfire",
)

LEGAL_FILES = ("LICENSE", "COPYING", "LICENSE-ASSETS", "NOTICE.md")

ALLOWED_JARS = {
    "gradle/wrapper/gradle-wrapper.jar",
}

FORBIDDEN_TRACKED_SEGMENTS = (
    ".mhera-libs",
    ".mhera-deps",
    ".ic2-libs",
    "raw-extract",
    "reference/",
)

LOCAL_USER_PATH_PREFIX = "/" + "Users/"
SYSTEM_OUT_RE = re.compile(r"\bSystem\.out\b")
PRIVATE_LOOKUP_RE = re.compile(r"\bprivateLookupIn\s*\(")
FORBIDDEN_COMMON_IMPORT_RE = re.compile(
    r"(?m)^\s*import\s+(?:static\s+)?(?:net\.minecraft|net\.neoforged|net\.minecraftforge|net\.fabricmc|com\.machinera|com\.wikiera)\."
)
PROD_JAVA_PREFIXES = (
    "src/common/src/",
    "src/neoforge/",
    "src/minecraft/",
    "src/forge/",
)
REQUIRED_MHERA_SPI = "META-INF/services/com.machinera.mhera.api.MachineraExtensionProvider"

SKIP_WALK_DIRS = {".git", ".gradle", "build", "out", "run", ".generated", "__pycache__", ".pytest_cache"}
TEXT_AUDIT_SUFFIXES = {".java", ".md", ".py", ".gradle", ".properties", ".toml", ".json", ".yml", ".yaml"}


def _iter_workspace_files() -> list[Path]:
    files: list[Path] = []
    for path in REPO_ROOT.rglob("*"):
        if any(part in SKIP_WALK_DIRS for part in path.parts):
            continue
        if path.is_file():
            files.append(path)
    return sorted(files)


def audit_cleanroom() -> list[str]:
    errors: list[str] = []

    tracked: list[str] = []
    if (REPO_ROOT / ".git").exists():
        res = subprocess.run(
            ["git", "-C", str(REPO_ROOT), "ls-files"],
            capture_output=True,
            text=True,
            check=False,
        )
        if res.returncode == 0:
            tracked = [line for line in res.stdout.splitlines() if line]

    for rel in tracked:
        if not (REPO_ROOT / rel).exists():
            continue
        for seg in FORBIDDEN_TRACKED_SEGMENTS:
            if seg in rel:
                errors.append(f"Forbidden tracked path: {rel}")
        if rel.endswith(".jar") and rel not in ALLOWED_JARS:
            errors.append(f"Forbidden tracked JAR: {rel}")

    workspace_files = _iter_workspace_files()
    java_count = 0
    for path in workspace_files:
        rel = path.relative_to(REPO_ROOT).as_posix()

        if rel.endswith(".jar") and rel not in ALLOWED_JARS:
            errors.append(f"Unexpected JAR inside repository workspace: {rel}")
            continue

        if rel.endswith(".mixins.json") or rel.endswith("refmap.json") or "/com/advera/avera/mixin/" in rel:
            errors.append(f"Forbidden Mixin/refmap artifact in zero-Mixin workspace: {rel}")

        if path.suffix == ".java":
            java_count += 1
            text = path.read_text(encoding="utf-8", errors="ignore")
            if SYSTEM_OUT_RE.search(text):
                errors.append(f"Forbidden System.out usage in {rel}")
            if rel.startswith("src/common/src/") and FORBIDDEN_COMMON_IMPORT_RE.search(text):
                errors.append(f"Forbidden platform/mod import in common source: {rel}")
            if rel.startswith(PROD_JAVA_PREFIXES) and PRIVATE_LOOKUP_RE.search(text):
                errors.append(f"Forbidden MethodHandles.privateLookupIn reflection in production source: {rel}")

        if path.suffix in TEXT_AUDIT_SUFFIXES and rel != "tools/ci/audit_jars.py":
            text = path.read_text(encoding="utf-8", errors="ignore")
            if LOCAL_USER_PATH_PREFIX in text:
                errors.append(f"Hardcoded local user path ({LOCAL_USER_PATH_PREFIX}) in {rel}")

    print(
        f"[cleanroom] Checked {len(workspace_files)} workspace files "
        f"({len(tracked)} tracked, {java_count} Java sources): {len(errors)} errors"
    )
    return errors


def _audit_mods_toml(jar_name: str, meta_path: str, meta_text: str, is_forge: bool) -> list[str]:
    errors: list[str] = []
    if "${" in meta_text:
        errors.append(f"Unexpanded template placeholder in {meta_path} of {jar_name}")
    if not re.search(r'modId\s*=\s*"avera"', meta_text):
        errors.append(f"Missing modId='avera' in {meta_path} of {jar_name}")
    if "[[mixins]]" in meta_text or "avera.mixins.json" in meta_text:
        errors.append(f"Forbidden Mixin declaration in {meta_path} of {jar_name}")

    dep_blocks = re.split(r"(?m)^\s*\[\[dependencies(?:\.avera)?\]\]", meta_text)[1:]
    mhera_required = False
    for block in dep_blocks:
        m_id = re.search(r'modId\s*=\s*"([^"]+)"', block)
        if not m_id:
            continue
        dep_mod = m_id.group(1)
        is_req = bool(
            re.search(r"mandatory\s*=\s*true", block)
            if is_forge
            else re.search(r'type\s*=\s*"required"', block)
        )
        if dep_mod == "mhera" and is_req:
            mhera_required = True
            if not re.search(r'versionRange\s*=\s*"\[4\.0\.0,5\.0\.0\)"', block):
                errors.append(
                    f"Required dependency 'mhera' must target [4.0.0,5.0.0) in {meta_path} of {jar_name}"
                )
        if dep_mod in OPTIONAL_ADVENTURE_MODS and is_req:
            errors.append(
                f"Optional adventure mod '{dep_mod}' MUST NOT be marked required/mandatory in {meta_path} of {jar_name}"
            )

    if not mhera_required:
        errors.append(f"Required dependency 'mhera' missing or not required in {meta_path} of {jar_name}")
    return errors


def audit_jar(jar_path: Path, target: str) -> list[str]:
    errors: list[str] = []
    if not jar_path.is_file():
        return [f"[{target}] JAR not found: {jar_path}"]

    sha256 = hashlib.sha256(jar_path.read_bytes()).hexdigest()
    is_forge = target.startswith("forge-")
    is_1192 = target == "forge-1.19.2"
    is_1201 = target == "forge-1.20.1"
    is_26x = target in ("neoforge-26.1.2", "neoforge-26.2")

    with zipfile.ZipFile(jar_path) as zf:
        names = set(zf.namelist())
        class_count = 0
        png_count = 0
        json_count = 0
        mhera_ref_count = 0

        for name in sorted(names):
            for prefix in FORBIDDEN_BUNDLED_CLASS_PREFIXES:
                if name.startswith(prefix):
                    errors.append(f"[{target}] Bundled third-party/host class in {jar_path.name}: {name}")

            if name.endswith(".class"):
                class_count += 1
                if not name.startswith(EXPECTED_OWN_CLASS_PREFIX):
                    errors.append(f"[{target}] Unexpected class package in {jar_path.name}: {name}")
                raw = zf.read(name)
                if b"com/machinera/mhera/" in raw:
                    mhera_ref_count += 1
                if "/compat/" not in name:
                    for slash_pat, dot_pat in OPTIONAL_MOD_BYTECODE_PREFIXES:
                        if slash_pat in raw or dot_pat in raw:
                            errors.append(
                                f"[{target}] Non-compat class {name} references optional mod API {slash_pat.decode()}"
                            )
            elif name.startswith("assets/avera/") and name.endswith(".png"):
                png_count += 1
            elif name.endswith(".json") or name.endswith(".mcmeta"):
                json_count += 1
                try:
                    doc = json.loads(zf.read(name).decode("utf-8"))
                except Exception as exc:
                    errors.append(f"[{target}] Invalid JSON {name} in {jar_path.name}: {exc}")
                else:
                    if isinstance(doc, dict) and doc.get("type") == "minecraft:crafting_shaped":
                        pattern = doc.get("pattern", [])
                        key_map = doc.get("key", {})
                        if not isinstance(pattern, list) or not (1 <= len(pattern) <= 3):
                            errors.append(f"[{target}] Invalid shaped recipe row count in {name}: {pattern!r}")
                        else:
                            row_lens = {len(r) for r in pattern if isinstance(r, str)}
                            if len(row_lens) != 1 or any(
                                not isinstance(r, str) or not (1 <= len(r) <= 3) for r in pattern
                            ):
                                errors.append(f"[{target}] Invalid shaped recipe dimensions in {name}: {pattern!r}")
                            for row in pattern:
                                if isinstance(row, str):
                                    for ch in row:
                                        if ch != " " and ch not in key_map:
                                            errors.append(f"[{target}] Undefined recipe symbol {ch!r} in {name}")

        if class_count == 0:
            errors.append(f"[{target}] No compiled classes found in {jar_path.name}")
        if mhera_ref_count == 0:
            errors.append(f"[{target}] Expected com/machinera/mhera bytecode references in {jar_path.name}, found 0")

        for legal in LEGAL_FILES:
            if legal not in names:
                errors.append(f"[{target}] Missing legal file {legal} in {jar_path.name}")
        if "logo.png" not in names:
            errors.append(f"[{target}] Missing logo.png in {jar_path.name}")

        # Strict Zero-Mixin / Zero-Refmap hard gate (Machinera >= 3.0.0 public API & SPI migration).
        for name in sorted(names):
            if name.endswith(".mixins.json") or name.endswith("refmap.json"):
                errors.append(f"[{target}] Forbidden Mixin/refmap artifact in {jar_path.name}: {name}")
            if name.startswith("com/advera/avera/mixin/"):
                errors.append(f"[{target}] Forbidden Mixin class in {jar_path.name}: {name}")

        manifest = zf.read("META-INF/MANIFEST.MF").decode("utf-8") if "META-INF/MANIFEST.MF" in names else ""
        if "MixinConfigs" in manifest:
            errors.append(f"[{target}] Forbidden MixinConfigs header in META-INF/MANIFEST.MF of {jar_path.name}")

        if REQUIRED_MHERA_SPI not in names:
            errors.append(f"[{target}] Missing required Machinera SPI service {REQUIRED_MHERA_SPI} in {jar_path.name}")
        else:
            providers = [
                line.strip()
                for line in zf.read(REQUIRED_MHERA_SPI).decode("utf-8").splitlines()
                if line.strip() and not line.strip().startswith("#")
            ]
            if not providers:
                errors.append(f"[{target}] Empty {REQUIRED_MHERA_SPI} in {jar_path.name}")
            for prov in providers:
                cls_path = f"{prov.replace('.', '/')}.class"
                if cls_path not in names:
                    errors.append(f"[{target}] Declared Machinera SPI provider missing in {jar_path.name}: {cls_path}")

        meta_path = "META-INF/mods.toml" if is_forge else "META-INF/neoforge.mods.toml"
        if meta_path not in names:
            errors.append(f"[{target}] Missing {meta_path} in {jar_path.name}")
        else:
            errors.extend(_audit_mods_toml(jar_path.name, meta_path, zf.read(meta_path).decode("utf-8"), is_forge))

        # Bilingual lang symmetry & Wikiera presence checks.
        en_lang = "assets/avera/lang/en_us.json"
        zh_lang = "assets/avera/lang/zh_cn.json"
        if en_lang not in names:
            errors.append(f"[{target}] Missing {en_lang}")
        if zh_lang not in names:
            errors.append(f"[{target}] Missing {zh_lang}")
        if en_lang in names and zh_lang in names:
            en_keys = set(json.loads(zf.read(en_lang).decode("utf-8")).keys())
            zh_keys = set(json.loads(zf.read(zh_lang).decode("utf-8")).keys())
            if en_keys != zh_keys:
                errors.append(f"[{target}] Lang key mismatch: en_us={len(en_keys)} vs zh_cn={len(zh_keys)}")

        if "assets/avera/era_wiki/book.json" not in names:
            errors.append(f"[{target}] Missing assets/avera/era_wiki/book.json")

        if is_forge:
            # Required Forge (1.19.2 & 1.20.1) plural directories.
            if not any(n.startswith("data/avera/recipes/") and n.endswith(".json") for n in names):
                errors.append(f"[{target}] Missing data/avera/recipes/*.json in {jar_path.name}")
            if not any(n.startswith("data/avera/loot_tables/") and n.endswith(".json") for n in names):
                errors.append(f"[{target}] Missing data/avera/loot_tables/*.json in {jar_path.name}")
            for plural_tag in ("items", "blocks", "fluids", "entity_types", "enchantments"):
                if not any(n.startswith("data/") and f"/tags/{plural_tag}/" in n and n.endswith(".json") for n in names):
                    errors.append(f"[{target}] Missing Forge plural tag dir tags/{plural_tag}/ in {jar_path.name}")

            # Verify SRG-reobfuscated bytecode on Forge targets.
            for cls_name in (
                "com/advera/avera/machine/AveraMachineBlock.class",
                "com/advera/avera/fluid/AveraNamedCellItem.class",
            ):
                if cls_name not in names:
                    errors.append(f"[{target}] Missing expected class {cls_name} in {jar_path.name}")
                elif not re.search(rb"m_\d+_", zf.read(cls_name)):
                    errors.append(f"[{target}] Class {cls_name} does not appear SRG-reobfuscated in {jar_path.name}")

            # Forge 1.20.1 hybrid data-driven damage_type vs Forge 1.19.2 non-data-driven damage_type.
            if is_1201:
                for dt in (
                    "data/avera/damage_type/arcane_strike.json",
                    "data/avera/damage_type/unstable_mana_burn.json",
                    "data/avera/damage_type/unstable_mana_explosion.json",
                    "data/minecraft/tags/damage_type/bypasses_armor.json",
                    "data/minecraft/tags/damage_type/no_knockback.json",
                ):
                    if dt not in names:
                        errors.append(f"[{target}] Missing required Forge 1.20.1 data-driven damage file {dt} in {jar_path.name}")
                if "pack.mcmeta" in names:
                    pm = json.loads(zf.read("pack.mcmeta").decode("utf-8"))
                    if pm.get("pack", {}).get("pack_format") != 15:
                        errors.append(f"[{target}] Expected pack_format=15 in pack.mcmeta, got {pm}")
            elif is_1192:
                for name in sorted(names):
                    if name.startswith(("data/avera/damage_type/", "data/minecraft/tags/damage_type/")):
                        errors.append(f"[{target}] Post-1.19.2 damage_type data leaked into Forge 1.19.2 JAR: {name}")

            # Forbidden 1.21+ directories in ALL Forge (1.19.2 & 1.20.1) JARs.
            for name in sorted(names):
                if name.startswith(
                    (
                        "data/c/",
                        "data/neoforge/",
                        "data/avera/recipe/",
                        "data/avera/loot_table/",
                        "data/avera/enchantment/",
                    )
                ):
                    errors.append(f"[{target}] 1.21+ data path leaked into {target} JAR: {name}")
                if re.match(r"^data/[^/]+/tags/(item|block|fluid|entity_type|enchantment)/", name):
                    errors.append(f"[{target}] Singular tag directory leaked into {target} JAR: {name}")
        else:
            # Required NeoForge 1.21.1 / 26.x singular directories & data-driven enchantments.
            if not any(n.startswith("data/avera/recipe/") and n.endswith(".json") for n in names):
                errors.append(f"[{target}] Missing data/avera/recipe/*.json in {jar_path.name}")
            if not any(n.startswith("data/avera/loot_table/") and n.endswith(".json") for n in names):
                errors.append(f"[{target}] Missing data/avera/loot_table/*.json in {jar_path.name}")
            for singular_tag in ("item", "block", "fluid", "entity_type"):
                if not any(
                    n.startswith("data/") and f"/tags/{singular_tag}/" in n and n.endswith(".json") for n in names
                ):
                    errors.append(f"[{target}] Missing NeoForge singular tag dir tags/{singular_tag}/ in {jar_path.name}")
            for ench in (
                "data/avera/enchantment/arcane_strike.json",
                "data/avera/enchantment/decay.json",
            ):
                if ench not in names:
                    errors.append(f"[{target}] Missing required data-driven enchantment {ench} in {jar_path.name}")
            if is_26x:
                if not any(n.startswith("assets/avera/items/") and n.endswith(".json") for n in names):
                    errors.append(f"[{target}] Missing 26.x item definitions under assets/avera/items/*.json")

            # Forbidden Forge directories in NeoForge.
            for name in sorted(names):
                if name.startswith(("data/forge/", "data/avera/recipes/", "data/avera/loot_tables/")):
                    errors.append(f"[{target}] Forge data path leaked into NeoForge JAR: {name}")
                if re.match(r"^data/[^/]+/tags/(items|blocks|fluids|entity_types|enchantments)/", name):
                    errors.append(f"[{target}] Plural tag directory leaked into NeoForge JAR: {name}")

    print(
        f"[jar:{target}] {jar_path.name} ({jar_path.stat().st_size:,} B, sha256={sha256[:16]}...) "
        f"classes={class_count} mhera_refs={mhera_ref_count} pngs={png_count} jsons={json_count} errors={len(errors)}"
    )
    return errors


def read_mod_version(props_path: Path) -> str:
    if props_path.is_file():
        for line in props_path.read_text(encoding="utf-8").splitlines():
            if line.startswith("mod_version="):
                return line.split("=", 1)[1].strip()
    return "4.0.0"


def default_release_jars() -> list[tuple[str, Path]]:
    ver = read_mod_version(REPO_ROOT / "gradle.properties")
    return [
        ("forge-1.19.2", REPO_ROOT / f"src/forge/1.19.2/build/libs/avera-forge-1.19.2-{ver}.jar"),
        ("forge-1.20.1", REPO_ROOT / f"src/forge/1.20.1/build/libs/avera-forge-1.20.1-{ver}.jar"),
        ("neoforge-1.21.1", REPO_ROOT / f"src/neoforge/1.21.1/build/libs/avera-neoforge-1.21.1-{ver}.jar"),
        ("neoforge-26.1.2", REPO_ROOT / f"src/neoforge/26.1.2/build/libs/avera-neoforge-26.1.2-{ver}.jar"),
        ("neoforge-26.2", REPO_ROOT / f"src/neoforge/26.2/build/libs/avera-neoforge-26.2-{ver}.jar"),
    ]


def main() -> int:
    parser = argparse.ArgumentParser(description="Audit Advera workspace cleanliness and 5-target production JARs.")
    parser.add_argument("--cleanroom-only", action="store_true", help="Only run workspace cleanroom checks.")
    parser.add_argument("--jar", type=Path, help="Audit a single JAR file.")
    parser.add_argument("--target", type=str, default="", help="Target label for --jar (e.g. forge-1.19.2).")
    args = parser.parse_args()

    errors: list[str] = []
    if args.cleanroom_only or args.jar is None:
        errors.extend(audit_cleanroom())
    if args.jar is not None:
        errors.extend(audit_jar(args.jar, args.target or args.jar.stem))
    elif not args.cleanroom_only:
        for target, jar_path in default_release_jars():
            errors.extend(audit_jar(jar_path, target))

    if errors:
        for err in errors:
            print(f"ERROR: {err}", file=sys.stderr)
        return 1
    print("ALL AUDIT CHECKS PASSED")
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
