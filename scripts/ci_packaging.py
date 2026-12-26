#!/usr/bin/env python3
"""Verify runtime-only dependencies and resources in the distributable mod JAR."""
from __future__ import annotations

import json
import re
import struct
import sys
import zlib
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
LIBS = ROOT / "build" / "libs"
POOL_CLASS = "org/apache/commons/pool2/impl/GenericObjectPoolConfig.class"
EXPECTED_RUNTIME_DEPENDENCIES = {
    "sqlite-jdbc": "org/sqlite/JDBC.class",
    "hikaricp": "com/zaxxer/hikari/HikariDataSource.class",
    "mysql-connector-j": "com/mysql/cj/jdbc/Driver.class",
    "mariadb-java-client": "org/mariadb/jdbc/Driver.class",
    "jedis": "redis/clients/jedis/Jedis.class",
    "commons-pool2": POOL_CLASS,
}


def read_json_archive(archive: zipfile.ZipFile, path: str) -> object:
    try:
        return json.loads(archive.read(path))
    except (KeyError, json.JSONDecodeError, UnicodeDecodeError) as exc:
        raise AssertionError(f"Packaged JSON resource is missing or invalid: {path}: {exc}") from exc


def verify_png_archive(archive: zipfile.ZipFile, path: str) -> None:
    data = archive.read(path)
    signature = b"\x89PNG\r\n\x1a\n"
    if not data.startswith(signature):
        raise AssertionError(f"Packaged PNG has an invalid signature: {path}")

    position = len(signature)
    image_data = bytearray()
    width = height = bit_depth = color_type = interlace = None
    seen_iend = False
    chunk_index = 0
    while position + 12 <= len(data):
        length = struct.unpack_from(">I", data, position)[0]
        end = position + 12 + length
        if end > len(data):
            raise AssertionError(f"Packaged PNG has a truncated chunk: {path}")
        chunk_type = data[position + 4:position + 8]
        chunk_data = data[position + 8:position + 8 + length]
        expected_crc = struct.unpack_from(">I", data, position + 8 + length)[0]
        actual_crc = zlib.crc32(chunk_type + chunk_data) & 0xFFFFFFFF
        if actual_crc != expected_crc:
            raise AssertionError(f"Packaged PNG has a CRC error in {chunk_type!r}: {path}")

        if chunk_index == 0:
            if chunk_type != b"IHDR" or length != 13:
                raise AssertionError(f"Packaged PNG does not start with a valid IHDR: {path}")
            width, height, bit_depth, color_type, compression, filtering, interlace = struct.unpack(
                ">IIBBBBB", chunk_data
            )
            if width == 0 or height == 0 or compression != 0 or filtering != 0 or interlace not in (0, 1):
                raise AssertionError(f"Packaged PNG has invalid IHDR values: {path}")
        elif chunk_type == b"IHDR":
            raise AssertionError(f"Packaged PNG contains multiple IHDR chunks: {path}")

        if chunk_type == b"IDAT":
            image_data.extend(chunk_data)
        elif chunk_type == b"IEND":
            if length != 0:
                raise AssertionError(f"Packaged PNG has a nonempty IEND chunk: {path}")
            seen_iend = True
            position = end
            break

        position = end
        chunk_index += 1

    if not seen_iend or position != len(data) or not image_data:
        raise AssertionError(f"Packaged PNG is missing image data/IEND or has trailing bytes: {path}")
    try:
        decoded = zlib.decompress(image_data)
    except zlib.error as exc:
        raise AssertionError(f"Packaged PNG image data cannot be decompressed: {path}: {exc}") from exc

    channels_by_color_type = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}
    valid_depths = {0: (1, 2, 4, 8, 16), 2: (8, 16), 3: (1, 2, 4, 8),
                    4: (8, 16), 6: (8, 16)}
    channels = channels_by_color_type.get(color_type)
    if channels is None or bit_depth not in valid_depths[color_type]:
        raise AssertionError(f"Packaged PNG has invalid color type/bit depth: {path}")

    def pass_size(pass_width: int, pass_height: int) -> int:
        row_bytes = (pass_width * channels * bit_depth + 7) // 8
        return pass_height * (1 + row_bytes)

    if interlace == 0:
        expected_size = pass_size(width, height)
    else:
        expected_size = 0
        for start_x, start_y, step_x, step_y in (
            (0, 0, 8, 8), (4, 0, 8, 8), (0, 4, 4, 8),
            (2, 0, 4, 4), (0, 2, 2, 4), (1, 0, 2, 2), (0, 1, 1, 2),
        ):
            pass_width = max(0, (width - start_x + step_x - 1) // step_x)
            pass_height = max(0, (height - start_y + step_y - 1) // step_y)
            if pass_width and pass_height:
                expected_size += pass_size(pass_width, pass_height)
    if len(decoded) != expected_size:
        raise AssertionError(
            f"Packaged PNG has an invalid decompressed size ({len(decoded)} != {expected_size}): {path}"
        )


def verify_resource_references(mod: zipfile.ZipFile, entries: set[str]) -> int:
    checked = 0

    def local_asset_path(identifier: str, folder: str, suffix: str) -> str | None:
        namespace, separator, path = identifier.partition(":")
        if not separator:
            namespace, path = "minecraft", identifier
        if namespace != "superwars":
            return None  # Vanilla and dependency assets are not embedded in this mod JAR.
        if not path or path.startswith("/") or ".." in path.split("/"):
            raise AssertionError(f"Invalid local resource identifier: {identifier}")
        return f"assets/{namespace}/{folder}/{path}{suffix}"

    for path in sorted(entries):
        if not path.startswith("assets/superwars/") or not path.endswith(".json"):
            continue
        data = read_json_archive(mod, path)
        if not isinstance(data, dict):
            continue

        if "/models/" in path:
            parent = data.get("parent")
            if isinstance(parent, str):
                parent_path = local_asset_path(parent, "models", ".json")
                if parent_path:
                    if parent_path not in entries:
                        raise AssertionError(f"Model {path} references missing parent model {parent_path}")
                    checked += 1
            textures = data.get("textures", {})
            if not isinstance(textures, dict):
                raise AssertionError(f"Model textures must be an object: {path}")
            for texture in textures.values():
                if not isinstance(texture, str) or texture.startswith("#"):
                    continue
                texture_path = local_asset_path(texture, "textures", ".png")
                if texture_path and texture_path not in entries:
                    raise AssertionError(f"Model {path} references missing texture {texture_path}")
                if texture_path:
                    checked += 1

        if "/particles/" in path:
            textures = data.get("textures", [])
            if not isinstance(textures, list):
                raise AssertionError(f"Particle textures must be a list: {path}")
            for texture in textures:
                if not isinstance(texture, str):
                    raise AssertionError(f"Invalid particle texture reference in {path}: {texture!r}")
                texture_path = local_asset_path(texture, "textures/particle", ".png")
                if texture_path and texture_path not in entries:
                    raise AssertionError(f"Particle {path} references missing texture {texture_path}")
                if texture_path:
                    checked += 1

    for source_path in (ROOT / "src").rglob("*.java"):
        source = source_path.read_text(encoding="utf-8")
        for texture in re.findall(r'\btextures/([^"\s]+\.png)\b', source):
            resource_path = f"assets/superwars/textures/{texture}"
            if resource_path not in entries:
                raise AssertionError(
                    f"Java source {source_path.relative_to(ROOT)} references missing texture {resource_path}"
                )
            checked += 1

    return checked


def verify_fabric_metadata(mod: zipfile.ZipFile, entries: set[str]) -> int:
    metadata = read_json_archive(mod, "fabric.mod.json")
    if not isinstance(metadata, dict) or metadata.get("id") != "superwars":
        raise AssertionError("fabric.mod.json must be a JSON object with mod id 'superwars'")

    for resource_key in ("icon", "accessWidener"):
        resource = metadata.get(resource_key)
        if isinstance(resource, str) and resource not in entries:
            raise AssertionError(f"fabric.mod.json references missing {resource_key}: {resource}")

    checked_mixins = 0
    for item in metadata.get("mixins", []):
        config_path = item if isinstance(item, str) else item.get("config") if isinstance(item, dict) else None
        if not isinstance(config_path, str) or config_path not in entries:
            raise AssertionError(f"fabric.mod.json references missing/invalid mixin config: {item!r}")
        config = read_json_archive(mod, config_path)
        if not isinstance(config, dict):
            raise AssertionError(f"Mixin config must be a JSON object: {config_path}")
        package = config.get("package", "")
        if not isinstance(package, str):
            raise AssertionError(f"Mixin config package must be a string: {config_path}")
        for group in ("mixins", "client", "server"):
            class_names = config.get(group, [])
            if not isinstance(class_names, list):
                raise AssertionError(f"Mixin config '{group}' must be a list: {config_path}")
            for class_name in class_names:
                if not isinstance(class_name, str) or not class_name:
                    raise AssertionError(f"Invalid mixin class in {config_path}: {class_name!r}")
                qualified_name = class_name if "." in class_name else f"{package}.{class_name}"
                class_path = qualified_name.replace(".", "/") + ".class"
                if class_path not in entries:
                    raise AssertionError(
                        f"Mixin config {config_path} references missing class {qualified_name}"
                    )
                checked_mixins += 1

    checked_entrypoints = 0
    for entrypoint_type, definitions in metadata.get("entrypoints", {}).items():
        if not isinstance(definitions, list):
            raise AssertionError(f"Fabric entrypoint '{entrypoint_type}' must be a list")
        for definition in definitions:
            class_name = definition.get("value") if isinstance(definition, dict) else definition
            if not isinstance(class_name, str) or not class_name:
                raise AssertionError(f"Invalid Fabric entrypoint for '{entrypoint_type}': {definition!r}")
            class_path = class_name.replace(".", "/") + ".class"
            if class_path not in entries:
                raise AssertionError(f"Fabric entrypoint class is missing from JAR: {class_name}")
            checked_entrypoints += 1

    return checked_mixins + checked_entrypoints


def main() -> int:
    jars = sorted(
        path for path in LIBS.glob("*.jar")
        if not path.name.endswith(("-sources.jar", "-dev.jar"))
    )
    if len(jars) != 1:
        raise AssertionError(f"Expected one distributable runtime JAR, found {[p.name for p in jars]}")

    runtime_jar = jars[0]
    with zipfile.ZipFile(runtime_jar) as mod:
        entries = set(mod.namelist())
        corrupt_member = mod.testzip()
        if corrupt_member is not None:
            raise AssertionError(f"Runtime JAR has a CRC-corrupt member: {corrupt_member}")

        nested_paths = sorted(
            name for name in entries
            if name.startswith("META-INF/jars/") and name.endswith(".jar")
        )
        if "assets/superwars/sounds.json" in entries:
            raise AssertionError("The invalid, unused Superwars sounds.json is still packaged")

        packaged_json = sorted(name for name in entries if name.endswith(".json"))
        for json_path in packaged_json:
            read_json_archive(mod, json_path)

        packaged_pngs = sorted(name for name in entries if name.lower().endswith(".png"))
        for png_path in packaged_pngs:
            verify_png_archive(mod, png_path)

        fabric_metadata = read_json_archive(mod, "fabric.mod.json")
        checked_startup_classes = verify_fabric_metadata(mod, entries)
        checked_resource_references = verify_resource_references(mod, entries)
        declared_paths = {
            item.get("file") for item in fabric_metadata.get("jars", [])
            if isinstance(item, dict) and isinstance(item.get("file"), str)
        }
        if declared_paths != set(nested_paths):
            raise AssertionError(
                "Fabric Jar-in-Jar metadata and embedded archive paths differ: "
                f"undeclared={sorted(set(nested_paths) - declared_paths)}, "
                f"missing={sorted(declared_paths - set(nested_paths))}"
            )

        dependency_classes: dict[str, set[str]] = {}
        for nested_path in nested_paths:
            try:
                with zipfile.ZipFile(mod.open(nested_path)) as dependency:
                    corrupt_dependency_member = dependency.testzip()
                    if corrupt_dependency_member is not None:
                        raise AssertionError(
                            f"Nested dependency {nested_path} has a corrupt member: "
                            f"{corrupt_dependency_member}"
                        )
                    dependency_classes[nested_path.lower()] = set(dependency.namelist())
            except zipfile.BadZipFile as exc:
                raise AssertionError(f"Embedded runtime dependency is not a valid JAR: {nested_path}") from exc

        missing_dependencies = [
            name for name in EXPECTED_RUNTIME_DEPENDENCIES
            if not any(name in path for path in dependency_classes)
        ]
        if missing_dependencies:
            raise AssertionError(
                "Required runtime libraries are missing from the distributable Jar-in-Jar package: "
                + ", ".join(missing_dependencies)
            )

        missing_classes = []
        for dependency_name, required_class in EXPECTED_RUNTIME_DEPENDENCIES.items():
            matches = [
                classes for path, classes in dependency_classes.items()
                if dependency_name in path
            ]
            if not any(required_class in classes for classes in matches):
                missing_classes.append(f"{dependency_name}:{required_class}")
        if missing_classes:
            raise AssertionError(
                "Runtime dependency archives are missing their entrypoint classes: "
                + ", ".join(missing_classes)
            )

        required_resources = {"fabric.mod.json"}
        missing_resources = required_resources - entries
        if missing_resources:
            raise AssertionError(f"Runtime JAR is missing required resources: {sorted(missing_resources)}")

    print(
        f"PASS: {runtime_jar.name} has valid CRCs; parsed {len(packaged_json)} JSON resources; "
        f"validated {len(packaged_pngs)} PNG images; resolved {checked_resource_references} "
        f"local model/particle/Java texture references; checked {checked_startup_classes} "
        f"Fabric entrypoint/mixin classes; all {len(nested_paths)} nested libraries are declared "
        "valid archives with required driver/pool classes; invalid sound metadata is absent"
    )
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except Exception as exc:
        print(f"FAIL: {type(exc).__name__}: {exc}", file=sys.stderr)
        raise SystemExit(1)
