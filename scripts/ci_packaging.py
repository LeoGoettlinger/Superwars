#!/usr/bin/env python3
"""Verify runtime-only dependencies and resources in the distributable mod JAR."""
from __future__ import annotations

import json
import sys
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

        fabric_metadata = json.loads(mod.read("fabric.mod.json"))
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
        f"PASS: {runtime_jar.name} has valid CRCs; all {len(nested_paths)} nested libraries "
        "are declared, valid archives with required driver/pool classes; invalid sound metadata is absent"
    )
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except Exception as exc:
        print(f"FAIL: {type(exc).__name__}: {exc}", file=sys.stderr)
        raise SystemExit(1)
