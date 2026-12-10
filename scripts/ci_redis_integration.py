#!/usr/bin/env python3
"""Exercise the Redis-enabled MySQL path against live CI services."""
from __future__ import annotations

import json
import os
import re
import secrets
import socket
import subprocess
import sys
import time
from pathlib import Path

from ci_server_integration import RCON_PORT, RUN_DIR, connect_rcon

ROOT = Path(__file__).resolve().parents[1]
LOG_PATH = ROOT / "redis-integration.log"
STARTUP_TIMEOUT = 180
STOP_TIMEOUT = 45
DB_TYPE = os.environ.get("SUPERWARS_DB_TYPE", "mysql").lower()
DB_PORT = int(os.environ.get("SUPERWARS_DB_PORT", "3306"))
DB_NAME = {"mysql": "MySQL", "mariadb": "MariaDB"}.get(DB_TYPE)
if DB_NAME is None:
    raise ValueError(f"Unsupported CI database type: {DB_TYPE}")


def log_text() -> str:
    try:
        return LOG_PATH.read_text(encoding="utf-8", errors="replace")
    except FileNotFoundError:
        return ""


def wait_for_log(process: subprocess.Popen[bytes], marker: str, timeout: int) -> None:
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        if marker in log_text():
            print(f"PASS: observed {marker}", flush=True)
            return
        if process.poll() is not None:
            raise RuntimeError(f"Minecraft exited with {process.returncode} before: {marker}")
        time.sleep(0.25)
    raise TimeoutError(f"Timed out waiting for server log marker: {marker}")


def publish_redis_message(channel: str, message: str) -> int:
    """Publish one RESP command and return Redis' subscriber count."""
    fields = (b"PUBLISH", channel.encode("utf-8"), message.encode("utf-8"))
    request = bytearray(f"*{len(fields)}\r\n".encode("ascii"))
    for field in fields:
        request.extend(f"${len(field)}\r\n".encode("ascii"))
        request.extend(field)
        request.extend(b"\r\n")
    with socket.create_connection(("127.0.0.1", 6379), timeout=2) as connection:
        connection.settimeout(2)
        connection.sendall(request)
        response = bytearray()
        while not response.endswith(b"\r\n"):
            chunk = connection.recv(1)
            if not chunk:
                raise ConnectionError("Redis closed the publish connection before replying")
            response.extend(chunk)
    if not response.startswith(b":"):
        raise RuntimeError(f"Unexpected Redis PUBLISH response: {bytes(response)!r}")
    return int(response[1:-2])


def configure_test_server(password: str) -> None:
    RUN_DIR.mkdir(exist_ok=True)
    (RUN_DIR / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    (RUN_DIR / "server.properties").write_text(
        f"motd=Superwars {DB_NAME} + Redis CI integration test\n"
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

    # Fabric's game directory and Gradle's server run directory can differ;
    # write both candidate config roots so the test always exercises this mode.
    config_dirs = (RUN_DIR / "config" / "superwars", ROOT / "config" / "superwars")
    database = {
        "type": DB_TYPE,
        "host": "127.0.0.1",
        "port": DB_PORT,
        "database": "superwars",
        "username": "superwars_user",
        "password": "ci_test_password",
        "pool_max_size": 4,
        "connection_timeout_ms": 10000,
        "redis_enabled": True,
        "redis_host": "127.0.0.1",
        "redis_port": 6379,
        "redis_password": "",
        "redis_database": 0,
        "redis_ssl": False,
        "redis_pool_size": 4,
        "redis_timeout_ms": 3000,
    }
    for config_dir in config_dirs:
        config_dir.mkdir(parents=True, exist_ok=True)
        (config_dir / "database.json").write_text(
            json.dumps(database, indent=2) + "\n", encoding="utf-8"
        )


def main() -> int:
    password = secrets.token_urlsafe(24)
    configure_test_server(password)
    LOG_PATH.unlink(missing_ok=True)

    process: subprocess.Popen[bytes] | None = None
    rcon: Rcon | None = None
    try:
        with LOG_PATH.open("wb") as log:
            process = subprocess.Popen(
                ["./gradlew", "--no-daemon", "runServer", "--console=plain"],
                cwd=ROOT,
                stdin=subprocess.DEVNULL,
                stdout=log,
                stderr=subprocess.STDOUT,
            )
            wait_for_log(process, f"[DB] {DB_NAME} connected:", STARTUP_TIMEOUT)
            wait_for_log(process, "[DB] All six database tables, columns, and SQL smoke checks verified.", 60)
            wait_for_log(process, "[Redis] Connected to 127.0.0.1:6379 (db 0)", 60)
            wait_for_log(
                process,
                f"[DB] {DB_NAME} database ready. Cross-server: YES. Redis sync: YES.",
                60,
            )
            wait_for_log(process, "SUPERWARS V3 READY", 30)

            # Exercise actual Pub/Sub delivery through RedisSyncManager, not only
            # successful PING/connection setup. Retry until its subscription is live.
            probe_message = "ci-pubsub-" + secrets.token_hex(8)
            probe_marker = f"[Redis Announce] {probe_message}"
            publish_deadline = time.monotonic() + 15
            subscriber_count = 0
            while time.monotonic() < publish_deadline and probe_marker not in log_text():
                if process.poll() is not None:
                    raise RuntimeError("Minecraft exited before Redis Pub/Sub probe was delivered")
                subscriber_count = publish_redis_message("superwars:server_announce", probe_message)
                if probe_marker not in log_text():
                    time.sleep(0.25)
            if probe_marker not in log_text():
                raise AssertionError(
                    "Redis subscriber did not deliver the server announcement "
                    f"(last PUBLISH subscriber count: {subscriber_count})"
                )
            print("PASS: Redis Pub/Sub announcement reached the registered mod handler", flush=True)

            rcon = connect_rcon(process, password)
            status = ""
            # The diagnostic reads live DB data; repeated queries with a tiny
            # (four-connection) pool catch JDBC handles that are not returned.
            for _ in range(16):
                status = re.sub(r"§.", "", rcon.command("superwars db"))
                if not re.search(r"Cross-server:\s*Yes", status) or not re.search(r"Redis sync:\s*Active", status):
                    raise AssertionError(f"Database status did not confirm active {DB_NAME} + Redis: {status!r}")
                if not re.search(r"Ready:\s*✓", status):
                    raise AssertionError(f"Database stopped reporting ready during repeated reads: {status!r}")

            # RedisSyncManager.connect() already borrowed a pooled resource and
            # completed PING/SELECT before reporting the active status above.
            final_log = log_text()
            forbidden = (
                "NoClassDefFoundError: org/apache/commons/pool2/impl/GenericObjectPoolConfig",
                "ClassNotFoundException: org.apache.commons.pool2.impl.GenericObjectPoolConfig",
                "[Redis] Connection failed:",
            )
            found = [marker for marker in forbidden if marker in final_log]
            if found:
                raise RuntimeError("Redis integration log contains errors: " + ", ".join(found))

            try:
                rcon.command("stop")
            except (ConnectionError, OSError):
                pass
            rcon.close()
            rcon = None
            process.wait(timeout=STOP_TIMEOUT)
            if process.returncode != 0:
                raise RuntimeError(f"Minecraft exited with status {process.returncode}")

        result = f"PASS: {DB_NAME} and Redis connected, Pub/Sub message delivered, pool checks passed, and clean shutdown"
        print(result)
        summary_path = os.environ.get("GITHUB_STEP_SUMMARY")
        if summary_path:
            with open(summary_path, "a", encoding="utf-8") as summary:
                summary.write(
                    f"## Redis-enabled {DB_NAME} integration\n"
                    f"- {DB_NAME} and Redis service connections established\n"
                    "- Jedis pool initialized; Redis ping succeeded and a Pub/Sub announcement reached the mod handler\n"
                    f"- `/superwars db` reported {DB_NAME} and Redis active\n"
                    "- Clean shutdown completed\n\n"
                )
        return 0
    except Exception as exc:
        detail = f"FAIL: {type(exc).__name__}: {exc}"
        lines = log_text().splitlines()
        markers = ("[DB]", "[Redis]", "Exception", "ERROR", "Caused by:", "MySQL", "GenericObjectPoolConfig", "SUPERWARS V3 READY")
        relevant = [line for line in lines if any(marker in line for marker in markers)]
        excerpt = relevant[-35:] if relevant else lines[-25:]
        report = f"{detail}\n--- relevant Minecraft log ---\n" + "\n".join(excerpt)
        print(report, file=sys.stderr, flush=True)
        escaped = report.replace("%", "%25").replace("\r", "%0D").replace("\n", "%0A")
        print(f"::error title=Redis-enabled integration failure::{escaped}", file=sys.stderr, flush=True)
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
