#!/usr/bin/env python3
"""Run live dedicated-server integration checks through Minecraft RCON."""
from __future__ import annotations

import json
import os
import re
import secrets
import socket
import sqlite3
import struct
import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RUN_DIR = ROOT / "run"
LOG_PATH = ROOT / "server-integration.log"
RCON_PORT = 25575
STARTUP_TIMEOUT = 180
RCON_TIMEOUT = 45
STOP_TIMEOUT = 45
CONFIG_DIRS = (RUN_DIR / "config" / "superwars", ROOT / "config" / "superwars")


class Rcon:
    def __init__(self, password: str):
        self.socket = socket.create_connection(("127.0.0.1", RCON_PORT), timeout=2)
        self.socket.settimeout(5)
        self.next_id = 1
        response_id, _, _ = self._request(3, password)
        if response_id == -1:
            raise RuntimeError("Minecraft rejected the CI RCON password")

    def _read_exactly(self, count: int) -> bytes:
        chunks = bytearray()
        while len(chunks) < count:
            chunk = self.socket.recv(count - len(chunks))
            if not chunk:
                raise ConnectionError("Minecraft closed the RCON connection")
            chunks.extend(chunk)
        return bytes(chunks)

    def _request(self, packet_type: int, payload: str) -> tuple[int, int, str]:
        request_id = self.next_id
        self.next_id += 1
        body = struct.pack("<ii", request_id, packet_type) + payload.encode("utf-8") + b"\0\0"
        self.socket.sendall(struct.pack("<i", len(body)) + body)
        length = struct.unpack("<i", self._read_exactly(4))[0]
        packet = self._read_exactly(length)
        response_id, response_type = struct.unpack("<ii", packet[:8])
        return response_id, response_type, packet[8:-2].decode("utf-8", errors="replace")

    def command(self, command: str) -> str:
        response_id, _, response = self._request(2, command)
        if response_id != self.next_id - 1:
            raise RuntimeError(f"Unexpected RCON response ID for command: {command}")
        print(f"RCON `{command}` -> {response}", flush=True)
        return response

    def close(self) -> None:
        try:
            self.socket.close()
        except OSError:
            pass


def log_text() -> str:
    try:
        return LOG_PATH.read_text(encoding="utf-8", errors="replace")
    except FileNotFoundError:
        return ""


def wait_for_log(proc: subprocess.Popen[bytes], marker: str, timeout: int) -> None:
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        if marker in log_text():
            print(f"PASS: observed server marker: {marker}", flush=True)
            return
        if proc.poll() is not None:
            log_lines = log_text().splitlines()
            diagnostics = [
                line for line in log_lines
                if any(token in line for token in (
                    "[CI gameplay]", "ERROR", "Exception", "Error", "AssertionError",
                    "Caused by:", "Stopping server", "Saving worlds", "net.samplecraft.superwars",
                ))
            ]
            tail = "\n".join(diagnostics[-80:] or log_lines[-20:])
            raise RuntimeError(
                f"Server exited with {proc.returncode} before marker: {marker}. "
                f"Last server log lines:\n{tail}"
            )
        time.sleep(0.25)
    raise TimeoutError(f"Timed out waiting for server marker: {marker}")


def connect_rcon(proc: subprocess.Popen[bytes], password: str) -> Rcon:
    deadline = time.monotonic() + RCON_TIMEOUT
    last_error: Exception | None = None
    while time.monotonic() < deadline:
        if proc.poll() is not None:
            raise RuntimeError(f"Server exited with {proc.returncode} before RCON became available")
        try:
            return Rcon(password)
        except (OSError, ConnectionError, RuntimeError) as exc:
            last_error = exc
            time.sleep(0.5)
    raise TimeoutError(f"RCON did not become available: {last_error}")


def write_invalid_config_probe(config_dir: Path) -> None:
    config_dir.mkdir(parents=True, exist_ok=True)
    probes = {
        "database.json": {"type": "not_a_backend"},
        "mana.json": {"base_max_mana": 5, "base_regen_per_second": 101},
        "quests.json": {"daily_quest_count": 0, "daily_reset_time_utc": "24:00"},
        "balance.json": {"mp_reward_multiplier": 0},
        "permissions.json": {"default_admin_op_level": 8},
    }
    for filename, values in probes.items():
        (config_dir / filename).write_text(json.dumps(values) + "\n", encoding="utf-8")


def normalized_config(config_dir: Path) -> bool:
    try:
        mana = json.loads((config_dir / "mana.json").read_text(encoding="utf-8"))
        quests = json.loads((config_dir / "quests.json").read_text(encoding="utf-8"))
        balance = json.loads((config_dir / "balance.json").read_text(encoding="utf-8"))
        permissions = json.loads((config_dir / "permissions.json").read_text(encoding="utf-8"))
        database = json.loads((config_dir / "database.json").read_text(encoding="utf-8"))
    except (OSError, json.JSONDecodeError):
        return False
    return (
        mana.get("base_max_mana") == 100
        and mana.get("base_regen_per_second") == 2
        and quests.get("daily_quest_count") == 4
        and quests.get("daily_reset_time_utc") == "06:00"
        and balance.get("mp_reward_multiplier") == 1
        and permissions.get("default_admin_op_level") == 2
        and database.get("type") == "sqlite"
    )


def find_normalized_config_dir() -> Path | None:
    return next((directory for directory in CONFIG_DIRS if normalized_config(directory)), None)


def write_test_server_files(password: str) -> None:
    RUN_DIR.mkdir(exist_ok=True)
    for config_dir in CONFIG_DIRS:
        write_invalid_config_probe(config_dir)
    (RUN_DIR / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    (RUN_DIR / "server.properties").write_text(
        "motd=Superwars CI integration test\n"
        "online-mode=false\n"
        "server-port=25565\n"
        "server-ip=\n"
        "enable-rcon=true\n"
        f"rcon.password={password}\n"
        f"rcon.port={RCON_PORT}\n"
        "sync-chunk-writes=true\n"
        "spawn-protection=0\n",
        encoding="utf-8",
    )


def main() -> int:
    password = secrets.token_urlsafe(24)
    write_test_server_files(password)
    LOG_PATH.unlink(missing_ok=True)

    process: subprocess.Popen[bytes] | None = None
    rcon: Rcon | None = None
    server_env = os.environ.copy()
    server_env["SUPERWARS_RUN_ABILITY_PROBE"] = "1"
    try:
        with LOG_PATH.open("wb") as log:
            process = subprocess.Popen(
                ["./gradlew", "--no-daemon", "runServer", "--console=plain"],
                cwd=ROOT,
                stdin=subprocess.DEVNULL,
                stdout=log,
                stderr=subprocess.STDOUT,
                env=server_env,
            )
            wait_for_log(process, "Done (", STARTUP_TIMEOUT)
            wait_for_log(process, "Registered 52 Quirks.", 30)
            wait_for_log(process, "[DB] All six database tables, columns, and SQL smoke checks verified.", 30)
            wait_for_log(process, "[DB] SQLite database ready.", 30)
            wait_for_log(process, "SUPERWARS V3 READY", 30)
            wait_for_log(process, "[CI gameplay] All 52 Quirk primaries were exercised", 120)
            wait_for_log(process, "[CI gameplay] Big Fist Double Chop damaged a nearby live target", 120)
            wait_for_log(process, "[CI gameplay] Acid Supernova damaged and poisoned a nearby live target", 120)
            wait_for_log(process, "[CI gameplay] Charged Rasengan damaged and rooted a live target", 120)
            wait_for_log(process, "[CI gameplay] Network-dispatched Shadow Clone spawned", 120)
            wait_for_log(process, "[CI gameplay] Charged level-4 Chidori damaged and debuffed a live target", 120)
            wait_for_log(process, "[CI gameplay] Infinite Void's domain pulse damaged and rooted a live target", 120)
            wait_for_log(process, "[CI gameplay] Malevolent Shrine's first domain slash damaged a live target", 120)
            wait_for_log(process, "[CI gameplay] All five Universal Abilities safely rejected out-of-range levels", 120)
            wait_for_log(process, "[CI gameplay] Universal Ability unlock and upgrade MP transactions passed", 120)
            active_config_dir = find_normalized_config_dir()
            if active_config_dir is None:
                raise AssertionError(
                    "Server started without persisting normalized mana, quest, and balance config values"
                )
            print(f"PASS: startup sanitized invalid config values in {active_config_dir}", flush=True)
            rcon = connect_rcon(process, password)

            # Exercise initialized mod command handlers and the SQLite status path.
            event_status = rcon.command("superwars event status")
            if "No event is currently active" not in event_status:
                raise AssertionError(f"Unexpected event status output: {event_status!r}")
            db_status = rcon.command("superwars db")
            if "Database Status" not in db_status or "Ready:" not in db_status or "SQLite" not in db_status:
                raise AssertionError(f"Database command did not report a ready SQLite backend: {db_status!r}")
            quirks = rcon.command("quirk list")
            if "All Quirks (" not in quirks or "52" not in quirks:
                raise AssertionError(f"Quirk registry command returned an unexpected result: {quirks!r}")
            dummy_help = rcon.command("training list")
            if "Training Dummy Types" not in dummy_help or "Usage:" not in dummy_help:
                raise AssertionError(f"Training command registration failed: {dummy_help!r}")
            write_invalid_config_probe(active_config_dir)
            reload_status = rcon.command("superwars reload")
            if "configs reloaded" not in reload_status:
                raise AssertionError(f"Config reload command failed: {reload_status!r}")
            if not normalized_config(active_config_dir):
                raise AssertionError("Runtime config reload did not sanitize and persist invalid config values")
            print("PASS: runtime reload revalidated and persisted normalized config values", flush=True)

            # Exercise entity registration, Mob attributes, construction, and world insertion.
            for entity_id in ("training_dummy", "shadow_clone", "cannon"):
                spawn_probe = rcon.command(f"summon superwars:{entity_id} 0 100 0")
                if "Summoned" not in spawn_probe:
                    raise AssertionError(f"Summoning superwars:{entity_id} failed: {spawn_probe!r}")
                rcon.command(f"kill @e[type=superwars:{entity_id}]")

            # Stop cleanly so persistence callbacks and database shutdown are covered.
            try:
                rcon.command("stop")
            except (ConnectionError, OSError):
                # The server can close RCON immediately after accepting stop.
                pass
            rcon.close()
            rcon = None
            process.wait(timeout=STOP_TIMEOUT)
            if process.returncode != 0:
                raise RuntimeError(f"Gradle/server exited with status {process.returncode}")
            wait_for_log(process, "All data saved and state cleared.", 30)

        # Inspect the on-disk database after shutdown, then reopen the same world
        # and verify schema creation is idempotent and persisted rows remain visible.
        db_path = RUN_DIR / "world" / "data" / "superwars.db"
        if not db_path.is_file():
            raise AssertionError(f"SQLite database file was not created: {db_path}")
        probe_uuid = "ci-reopen-persistence-probe"
        with sqlite3.connect(db_path) as connection:
            integrity = connection.execute("PRAGMA integrity_check").fetchone()
            if integrity != ("ok",):
                raise AssertionError(f"SQLite integrity check failed: {integrity!r}")
            tables = {row[0] for row in connection.execute(
                "SELECT name FROM sqlite_master WHERE type='table'")}
            connection.execute(
                "INSERT INTO player_stats (uuid, username, first_seen, last_seen) VALUES (?, ?, ?, ?)",
                (probe_uuid, "ci_reopen_probe", 1, 1),
            )
            connection.commit()
        expected_tables = {
            "player_stats", "mp_transactions", "duel_history", "quest_log",
            "ability_usage", "server_event_log",
        }
        missing_tables = expected_tables - tables
        if missing_tables:
            raise AssertionError(f"SQLite schema is missing tables: {sorted(missing_tables)}")

        first_run_log = log_text()
        # The exhaustive gameplay probe already ran on the initial server. Reopen and
        # fallback launches focus on their persistence/provider lifecycle scenarios.
        server_env["SUPERWARS_RUN_ABILITY_PROBE"] = "0"
        LOG_PATH.unlink(missing_ok=True)
        with LOG_PATH.open("wb") as log:
            process = subprocess.Popen(
                ["./gradlew", "--no-daemon", "runServer", "--console=plain"],
                cwd=ROOT,
                stdin=subprocess.DEVNULL,
                stdout=log,
                stderr=subprocess.STDOUT,
                env=server_env,
            )
            wait_for_log(process, "Done (", STARTUP_TIMEOUT)
            wait_for_log(process, "[DB] All six database tables, columns, and SQL smoke checks verified.", 30)
            wait_for_log(process, "[DB] SQLite database ready.", 30)
            wait_for_log(process, "SUPERWARS V3 READY", 30)
            rcon = connect_rcon(process, password)
            for _ in range(8):
                reopened_status = re.sub(r"§.", "", rcon.command("superwars db"))
                if not re.search(r"Players:\s*1", reopened_status):
                    raise AssertionError(
                        "Persisted player row was not visible after reopening the world: "
                        f"{reopened_status!r}"
                    )
            try:
                rcon.command("stop")
            except (ConnectionError, OSError):
                pass
            rcon.close()
            rcon = None
            process.wait(timeout=STOP_TIMEOUT)
            if process.returncode != 0:
                raise RuntimeError(f"Reopened Minecraft server exited with status {process.returncode}")
            wait_for_log(process, "All data saved and state cleared.", 30)

        with sqlite3.connect(db_path) as connection:
            integrity = connection.execute("PRAGMA integrity_check").fetchone()
            if integrity != ("ok",):
                raise AssertionError(f"SQLite integrity check failed after reopen: {integrity!r}")
            persisted = connection.execute(
                "SELECT username FROM player_stats WHERE uuid=?", (probe_uuid,)
            ).fetchone()
            if persisted != ("ci_reopen_probe",):
                raise AssertionError(f"Persistence probe row changed or disappeared: {persisted!r}")

        reopened_log = log_text()

        # Verify a failed remote SQL connection is cleaned up and falls back to
        # the world's SQLite database instead of preventing server startup.
        config_paths = [RUN_DIR / "config" / "superwars" / "database.json"]
        root_config_path = ROOT / "config" / "superwars" / "database.json"
        if root_config_path.is_file():
            config_paths.append(root_config_path)
        for config_path in config_paths:
            database_config = json.loads(config_path.read_text(encoding="utf-8"))
            database_config.update({
                "type": "mysql",
                "host": "127.0.0.1",
                "port": 1,  # closed local port: deterministic connection refusal
                "connection_timeout_ms": 3000,
                "redis_enabled": False,
            })
            config_path.write_text(json.dumps(database_config, indent=2) + "\n", encoding="utf-8")

        LOG_PATH.unlink(missing_ok=True)
        with LOG_PATH.open("wb") as log:
            process = subprocess.Popen(
                ["./gradlew", "--no-daemon", "runServer", "--console=plain"],
                cwd=ROOT,
                stdin=subprocess.DEVNULL,
                stdout=log,
                stderr=subprocess.STDOUT,
                env=server_env,
            )
            wait_for_log(process, "[DB] Failed to connect to MySQL database:", STARTUP_TIMEOUT)
            wait_for_log(process, "[DB] Falling back to SQLite...", 30)
            wait_for_log(process, "[DB] Using SQLite fallback.", 30)
            wait_for_log(process, "[DB] SQLite database ready. Cross-server: NO. Redis sync: NO.", 30)
            wait_for_log(process, "SUPERWARS V3 READY", 30)
            rcon = connect_rcon(process, password)
            fallback_status = re.sub(r"§.", "", rcon.command("superwars db"))
            if ("SQLite" not in fallback_status
                    or not re.search(r"Ready:\s*✓", fallback_status)
                    or not re.search(r"Cross-server:\s*No", fallback_status)
                    or not re.search(r"Players:\s*1", fallback_status)):
                raise AssertionError(f"Unavailable MySQL did not leave a ready SQLite fallback: {fallback_status!r}")
            try:
                rcon.command("stop")
            except (ConnectionError, OSError):
                pass
            rcon.close()
            rcon = None
            process.wait(timeout=STOP_TIMEOUT)
            if process.returncode != 0:
                raise RuntimeError(f"SQLite fallback server exited with status {process.returncode}")
            wait_for_log(process, "All data saved and state cleared.", 30)

        fallback_log = log_text()
        final_log = first_run_log + "\n" + reopened_log + "\n" + fallback_log
        forbidden = (
            "InvalidInjectionException",
            "Critical injection failure",
            "Mixin apply for mod superwars failed",
            "Exception in server tick loop",
            "NoClassDefFoundError: org/apache/commons/pool2/impl/GenericObjectPoolConfig",
            "ClassNotFoundException: org.apache.commons.pool2.impl.GenericObjectPoolConfig",
        )
        found = [marker for marker in forbidden if marker in final_log]
        if found:
            raise RuntimeError("Fatal startup/runtime errors in server log: " + ", ".join(found))
        if "Redis sync: NO." not in final_log:
            raise RuntimeError("Integration server did not confirm Redis-disabled startup")
        result = (
            "PASS: Redis-disabled SQLite startup, cross-dialect schema/DML smoke checks, "
            "52-Quirk registry, mod commands, training-dummy/shadow-clone/cannon spawning, database integrity, "
            "clean persistence shutdown, same-world close/reopen persistence, and remote-SQL-unavailable SQLite fallback"
        )
        print(result)
        summary_path = os.environ.get("GITHUB_STEP_SUMMARY")
        if summary_path:
            with open(summary_path, "a", encoding="utf-8") as summary:
                summary.write(
                    "## Dedicated server integration\n"
                    "- Startup and all 52 Quirks registered\n"
                    "- SQLite schema metadata and rolled-back SQL smoke checks; `PRAGMA integrity_check` passed\n"
                    "- Event, Quirk list, training list, and config reload commands\n"
                    "- Training dummy, shadow clone, and cannon summon commands\n"
                    "- Clean shutdown and persistence callback\n"
                    "- Same-world server close/reopen, idempotent schema setup, and persisted-row visibility\n"
                    "- Remote MySQL connection-refused fallback to a ready SQLite provider\n\n"
                )
        return 0
    except Exception as exc:
        detail = f"FAIL: {type(exc).__name__}: {exc}"
        print(detail, file=sys.stderr, flush=True)
        escaped = detail.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
        print(f"::error title=Server integration test::{escaped}", file=sys.stderr, flush=True)
        tail = "\n".join(log_text().splitlines()[-80:])
        escaped_tail = tail.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
        print(f"::error title=Server integration log tail::{escaped_tail}", file=sys.stderr, flush=True)
        print("--- server-integration.log (tail) ---", file=sys.stderr)
        print("\n".join(log_text().splitlines()[-160:]), file=sys.stderr)
        return 1
    finally:
        if rcon is not None:
            rcon.close()
        if process is not None and process.poll() is None:
            process.terminate()
            try:
                process.wait(timeout=10)
            except subprocess.TimeoutExpired:
                process.kill()
                process.wait()


if __name__ == "__main__":
    raise SystemExit(main())
