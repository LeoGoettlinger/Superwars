#!/usr/bin/env python3
"""Run a short live-server integration check against the packaged mod sources."""
from __future__ import annotations

import subprocess
import sys
import time
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
RUN_DIR = ROOT / "run"
LOG_PATH = ROOT / "server-integration.log"
STARTUP_TIMEOUT = 180
COMMAND_TIMEOUT = 30
STOP_TIMEOUT = 45


def log_text() -> str:
    try:
        return LOG_PATH.read_text(encoding="utf-8", errors="replace")
    except FileNotFoundError:
        return ""


def wait_for(proc: subprocess.Popen[str], marker: str, timeout: int) -> None:
    deadline = time.monotonic() + timeout
    while time.monotonic() < deadline:
        text = log_text()
        if marker in text:
            print(f"PASS: observed server marker: {marker}", flush=True)
            return
        if proc.poll() is not None:
            raise RuntimeError(f"Server exited with {proc.returncode} before marker: {marker}")
        time.sleep(0.25)
    raise TimeoutError(f"Timed out waiting for server marker: {marker}")


def send_command(proc: subprocess.Popen[str], command: str) -> None:
    if proc.stdin is None or proc.poll() is not None:
        raise RuntimeError("Server console is no longer available")
    print(f"Running server command: {command}", flush=True)
    proc.stdin.write(command + "\n")
    proc.stdin.flush()


def main() -> int:
    RUN_DIR.mkdir(exist_ok=True)
    (RUN_DIR / "eula.txt").write_text("eula=true\n", encoding="utf-8")
    LOG_PATH.unlink(missing_ok=True)

    process: subprocess.Popen[str] | None = None
    try:
        with LOG_PATH.open("w", encoding="utf-8") as log:
            process = subprocess.Popen(
                ["./gradlew", "--no-daemon", "runServer", "--console=plain"],
                cwd=ROOT,
                stdin=subprocess.PIPE,
                stdout=log,
                stderr=subprocess.STDOUT,
                text=True,
                bufsize=1,
            )
            wait_for(process, "Done (", STARTUP_TIMEOUT)
            wait_for(process, "Registered 52 Quirks.", COMMAND_TIMEOUT)
            wait_for(process, "[DB] SQLite database ready.", COMMAND_TIMEOUT)
            wait_for(process, "SUPERWARS V3 READY", COMMAND_TIMEOUT)

            # Exercise the actual Brigadier command tree and a harmless state query.
            send_command(process, "superwars event status")
            wait_for(process, "No event is currently active.", COMMAND_TIMEOUT)

            # Exercise entity registry, Mob attributes, construction, ticking and removal.
            send_command(process, "summon superwars:training_dummy 0 100 0")
            send_command(
                process,
                "execute if entity @e[type=superwars:training_dummy] "
                "run say SUPERWARS_CI_TRAINING_DUMMY_SPAWN_OK",
            )
            wait_for(process, "SUPERWARS_CI_TRAINING_DUMMY_SPAWN_OK", COMMAND_TIMEOUT)
            send_command(process, "kill @e[type=superwars:training_dummy]")

            # Verify normal shutdown invokes persistence and closes SQLite cleanly.
            send_command(process, "stop")
            process.wait(timeout=STOP_TIMEOUT)
            if process.returncode != 0:
                raise RuntimeError(f"Gradle/server exited with status {process.returncode}")
            wait_for(process, "All data saved and state cleared.", COMMAND_TIMEOUT)
            wait_for(process, "SQLite closed cleanly.", COMMAND_TIMEOUT)

        final_log = log_text()
        forbidden = (
            "InvalidInjectionException",
            "Critical injection failure",
            "Mixin apply for mod superwars failed",
            "Exception in server tick loop",
        )
        found = [marker for marker in forbidden if marker in final_log]
        if found:
            raise RuntimeError("Fatal startup/runtime errors in server log: " + ", ".join(found))
        print("PASS: server startup, DB, Quirk registry, command, training dummy spawn/removal, and clean shutdown")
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
        if process is not None and process.poll() is None:
            try:
                if process.stdin is not None:
                    process.stdin.write("stop\n")
                    process.stdin.flush()
                process.wait(timeout=10)
            except Exception:
                process.kill()
                process.wait()
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
