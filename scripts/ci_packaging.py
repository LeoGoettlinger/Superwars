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
        nested_paths = sorted(
            name for name in entries
            if name.startswith("META-INF/jars/") and name.endswith(".jar")
        )
        pool_jars = [name for name in nested_paths if "commons-pool2" in name.lower()]
        if not pool_jars:
            raise AssertionError("commons-pool2 is not bundled as a Fabric Jar-in-Jar dependency")
        if "assets/superwars/sounds.json" in entries:
            raise AssertionError("The invalid, unused Superwars sounds.json is still packaged")

        found_pool_class = False
        for nested_path in pool_jars:
            with zipfile.ZipFile(mod.open(nested_path)) as dependency:
                if POOL_CLASS in dependency.namelist():
                    found_pool_class = True
                    break
        if not found_pool_class:
            raise AssertionError(
                f"Bundled commons-pool2 JAR does not contain {POOL_CLASS}: {pool_jars}"
            )

        fabric_metadata = json.loads(mod.read("fabric.mod.json"))
        nested_metadata = fabric_metadata.get("jars", [])
        if not any("commons-pool2" in item.get("file", "").lower() for item in nested_metadata):
            raise AssertionError("fabric.mod.json does not declare the nested commons-pool2 JAR")

    print(
        f"PASS: {runtime_jar.name} declares and contains commons-pool2's "
        "GenericObjectPoolConfig; invalid sound metadata is absent"
    )
    return 0


if __name__ == "__main__":
    try:
        raise SystemExit(main())
    except Exception as exc:
        print(f"FAIL: {type(exc).__name__}: {exc}", file=sys.stderr)
        raise SystemExit(1)
