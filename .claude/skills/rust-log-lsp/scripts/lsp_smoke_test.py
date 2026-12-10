#!/usr/bin/env python3
"""JSON-RPC-stdio smoke test for language servers built with the rust-log-lsp skill.

Starts the server binary, speaks LSP over stdin/stdout and checks what a client
(e.g. CodeForgeMobile) relies on. Only the Python standard library is used.

Checks in --mode log:
  1. initialize answers; capabilities contain textDocumentSync
  2. stdout carries only well-framed JSON-RPC messages (catches println! on stdout)
  3. didOpen of a log with a Java crash, a tombstone and a Gradle failure -> publishDiagnostics >= 1
  4. didOpen of a 60 000-line log with 400 crash blocks -> <= 250 diagnostics within 5 s
  5. documentSymbol -> >= 1 symbol                         (skip with --skip-symbols)
  6. definition on (MainActivity.kt:42) -> MainActivity.kt, 0-based line 41  (skip with --skip-navigation)
  7. shutdown + exit -> process exits with code 0

Exit code 0 = all checks passed, 1 = a check failed, 2 = usage/setup error.
"""
from __future__ import annotations

import argparse
import json
import os
import queue
import shlex
import subprocess
import sys
import tempfile
import threading
import time
from pathlib import Path
from urllib.parse import unquote, urlparse
from urllib.request import pathname2url

MAIN_ACTIVITY = "package com.example.app\n\n" + "".join(f"// line {i}\n" for i in range(3, 60))

CRASH = [
    "12-10 22:33:01.120  4321  4321 E AndroidRuntime: FATAL EXCEPTION: main",
    "12-10 22:33:01.120  4321  4321 E AndroidRuntime: Process: com.example.app, PID: 4321",
    "12-10 22:33:01.120  4321  4321 E AndroidRuntime: java.lang.RuntimeException: Unable to start activity",
    "12-10 22:33:01.120  4321  4321 E AndroidRuntime: \tat android.app.ActivityThread.performLaunchActivity(ActivityThread.java:3782)",
    "12-10 22:33:01.120  4321  4321 E AndroidRuntime: Caused by: java.lang.NullPointerException: boom",
    "12-10 22:33:01.120  4321  4321 E AndroidRuntime: \tat com.example.app.MainActivity.onCreate(MainActivity.kt:42)",
    "12-10 22:33:01.120  4321  4321 E AndroidRuntime: \tat android.app.Activity.performCreate(Activity.java:8595)",
    "12-10 22:33:01.120  4321  4321 E AndroidRuntime: \t... 12 more",
]
FRAME_LINE = 5          # index of the MainActivity frame inside CRASH
NOISE = "12-10 22:33:00.{ms:03d}  1234  1250 I ActivityManager: Displayed com.example.app/.MainActivity: +{ms}ms"

SMALL_LOG = "\n".join(
    ["--------- beginning of main", NOISE.format(ms=1)]
    + CRASH
    + [
        "--------- beginning of crash",
        "12-10 22:33:02.000  5555  5560 F DEBUG   : *** *** *** *** *** *** *** *** *** *** *** *** *** *** *** ***",
        "12-10 22:33:02.000  5555  5560 F DEBUG   : pid: 5555, tid: 5560, name: RenderThread  >>> com.example.app <<<",
        "12-10 22:33:02.000  5555  5560 F DEBUG   : signal 11 (SIGSEGV), code 1 (SEGV_MAPERR), fault addr 0x0000000000000000",
        "12-10 22:33:02.000  5555  5560 F DEBUG   : backtrace:",
        "12-10 22:33:02.000  5555  5560 F DEBUG   :       #00 pc 000000000004e8c0  /data/app/~~x/com.example.app-y/lib/arm64/libnative.so (crash+24)",
        "> Task :app:compileDebugKotlin FAILED",
        "e: file:///work/app/src/main/java/com/example/app/MainActivity.kt:42:13 Unresolved reference 'foo'.",
        "FAILURE: Build failed with an exception.",
        "BUILD FAILED in 12s",
    ]
) + "\n"


def big_log(lines: int = 60_000, crashes: int = 400) -> str:
    # Every crash gets its own top app frame (MainActivity.kt:<n>), so aggregation by
    # "exception type + top app frame" cannot hide the throttle: the server must cap at 250.
    out: list[str] = []
    every = lines // crashes
    i = n = 0
    while len(out) < lines:
        if i % every == 0 and len(out) + len(CRASH) < lines:
            n += 1
            out.extend(l.replace("MainActivity.kt:42)", f"MainActivity.kt:{100 + n})") for l in CRASH)
        else:
            out.append(NOISE.format(ms=i % 1000))
        i += 1
    return "\n".join(out[:lines]) + "\n"

def file_uri(path: Path) -> str:
    return "file://" + pathname2url(str(path.resolve()))


def uri_to_path(uri: str) -> Path:
    return Path(unquote(urlparse(uri).path))


class Failure(Exception):
    pass


class LspConnection:
    def __init__(self, cmd: list[str], cwd: Path, verbose: bool) -> None:
        self.verbose = verbose
        self.proc = subprocess.Popen(
            cmd,
            cwd=str(cwd),
            stdin=subprocess.PIPE,
            stdout=subprocess.PIPE,
            stderr=subprocess.PIPE,
        )
        self.messages: "queue.Queue[dict]" = queue.Queue()
        self.framing_errors: list[str] = []
        self.stderr_lines: list[str] = []
        self.next_id = 1
        threading.Thread(target=self._read_stdout, daemon=True).start()
        threading.Thread(target=self._read_stderr, daemon=True).start()

    # -- reading ---------------------------------------------------------------
    def _read_stdout(self) -> None:
        out = self.proc.stdout
        assert out is not None
        while True:
            headers: dict[str, str] = {}
            while True:
                line = out.readline()
                if not line:
                    return
                if line in (b"\r\n", b"\n"):
                    break
                text = line.decode("utf-8", "replace").rstrip("\r\n")
                if ":" not in text:
                    self.framing_errors.append(f"non-LSP output on stdout: {text[:120]!r}")
                    continue
                key, value = text.split(":", 1)
                headers[key.strip().lower()] = value.strip()
            if "content-length" not in headers:
                self.framing_errors.append(f"message without Content-Length: {headers}")
                continue
            body = out.read(int(headers["content-length"]))
            try:
                msg = json.loads(body)
            except json.JSONDecodeError as exc:
                self.framing_errors.append(f"invalid JSON body: {exc}: {body[:120]!r}")
                continue
            if msg.get("jsonrpc") != "2.0":
                self.framing_errors.append(f"missing jsonrpc 2.0: {str(msg)[:120]}")
            if self.verbose:
                print(f"<- {json.dumps(msg)[:400]}", file=sys.stderr)
            self.messages.put(msg)

    def _read_stderr(self) -> None:
        err = self.proc.stderr
        assert err is not None
        for line in err:
            text = line.decode("utf-8", "replace").rstrip()
            self.stderr_lines.append(text)
            if self.verbose:
                print(f"[server] {text}", file=sys.stderr)

    # -- writing ---------------------------------------------------------------
    def send(self, payload: dict) -> None:
        payload = {"jsonrpc": "2.0", **payload}
        body = json.dumps(payload).encode("utf-8")
        if self.verbose:
            print(f"-> {body[:400].decode()}", file=sys.stderr)
        assert self.proc.stdin is not None
        try:
            self.proc.stdin.write(b"Content-Length: %d\r\n\r\n" % len(body) + body)
            self.proc.stdin.flush()
        except BrokenPipeError as exc:
            raise Failure("server closed stdin (crashed?)") from exc

    def notify(self, method: str, params: dict | None) -> None:
        self.send({"method": method, "params": params} if params is not None else {"method": method})

    def request(self, method: str, params: dict | None, timeout: float) -> dict:
        req_id = self.next_id
        self.next_id += 1
        msg = {"id": req_id, "method": method}
        if params is not None:
            msg["params"] = params
        self.send(msg)
        return self.wait_for(lambda m: m.get("id") == req_id and "method" not in m, timeout, f"response to {method}")

    def wait_for(self, predicate, timeout: float, what: str) -> dict:
        deadline = time.monotonic() + timeout
        while True:
            remaining = deadline - time.monotonic()
            if remaining <= 0:
                raise Failure(f"timeout waiting for {what}")
            try:
                msg = self.messages.get(timeout=min(remaining, 0.2))
            except queue.Empty:
                if self.proc.poll() is not None:
                    raise Failure(f"server exited (code {self.proc.returncode}) while waiting for {what}")
                continue
            # answer server->client requests so the server never blocks on us
            if "method" in msg and "id" in msg:
                result = [None] * len(msg.get("params", {}).get("items", [])) if msg["method"] == "workspace/configuration" else None
                self.send({"id": msg["id"], "result": result})
                if predicate(msg):
                    return msg
                continue
            if predicate(msg):
                return msg


def wait_diags(conn: "LspConnection", path: Path, timeout: float, label: str) -> list:
    def has(m: dict) -> bool:
        if m.get("method") != "textDocument/publishDiagnostics":
            return False
        p = m.get("params", {})
        return uri_to_path(p.get("uri", "")) == path and len(p.get("diagnostics", [])) > 0
    msg = conn.wait_for(has, timeout, f"publishDiagnostics with >= 1 diagnostic for {label}")
    return msg["params"]["diagnostics"]


def run_log(cmd: list[str], timeout: float, check_symbols: bool, check_nav: bool, verbose: bool) -> list[str]:
    passed: list[str] = []
    with tempfile.TemporaryDirectory(prefix="log-smoke-") as tmp:
        root = Path(tmp).resolve()
        src = root / "app" / "src" / "main" / "java" / "com" / "example" / "app"
        src.mkdir(parents=True)
        main_activity = src / "MainActivity.kt"
        main_activity.write_text(MAIN_ACTIVITY)
        (root / "settings.gradle.kts").write_text('include(":app")\n')
        small, big = root / "crash.log", root / "big.log"
        small.write_text(SMALL_LOG)
        big_text = big_log()
        big.write_text(big_text)

        conn = LspConnection(cmd, root, verbose)
        try:
            init = conn.request(
                "initialize",
                {
                    "processId": os.getpid(),
                    "clientInfo": {"name": "lsp_smoke_test", "version": "1"},
                    "rootUri": file_uri(root),
                    "workspaceFolders": [{"uri": file_uri(root), "name": "smoke"}],
                    "capabilities": {
                        "textDocument": {
                            "publishDiagnostics": {"relatedInformation": True},
                            "documentSymbol": {"hierarchicalDocumentSymbolSupport": True},
                            "foldingRange": {"lineFoldingOnly": True},
                            "documentLink": {"tooltipSupport": True},
                            "definition": {"linkSupport": False},
                            "semanticTokens": {"requests": {"range": True, "full": False},
                                               "tokenTypes": [], "tokenModifiers": [], "formats": ["relative"]},
                        },
                        "workspace": {"workspaceFolders": True, "configuration": True},
                        "general": {"positionEncodings": ["utf-16"]},
                    },
                },
                timeout,
            )
            if "error" in init:
                raise Failure(f"initialize returned error: {init['error']}")
            caps = (init.get("result") or {}).get("capabilities") or {}
            if not caps.get("textDocumentSync"):
                raise Failure("initialize: capabilities.textDocumentSync missing")
            if check_symbols and not caps.get("documentSymbolProvider"):
                raise Failure("initialize: capabilities.documentSymbolProvider missing")
            if check_nav and not caps.get("definitionProvider"):
                raise Failure("initialize: capabilities.definitionProvider missing")
            passed.append("initialize + capabilities")
            conn.notify("initialized", {})

            conn.notify("textDocument/didOpen",
                        {"textDocument": {"uri": file_uri(small), "languageId": "log", "version": 1, "text": SMALL_LOG}})
            diags = wait_diags(conn, small, timeout, "crash.log")
            passed.append(f"publishDiagnostics crash.log ({len(diags)} diagnostics)")

            t0 = time.monotonic()
            conn.notify("textDocument/didOpen",
                        {"textDocument": {"uri": file_uri(big), "languageId": "log", "version": 1, "text": big_text}})
            diags = wait_diags(conn, big, max(timeout, 5.0), "big.log (60k lines)")
            elapsed = time.monotonic() - t0
            if len(diags) > 250:
                raise Failure(f"big.log: {len(diags)} diagnostics (limit 250)")
            if elapsed > 5.0:
                raise Failure(f"big.log: diagnostics took {elapsed:.2f}s (limit 5s)")
            passed.append(f"big.log 60k lines: {len(diags)} diagnostics in {elapsed*1000:.0f} ms")

            if check_symbols:
                resp = conn.request("textDocument/documentSymbol", {"textDocument": {"uri": file_uri(small)}}, timeout)
                if "error" in resp:
                    raise Failure(f"documentSymbol returned error: {resp['error']}")
                syms = resp.get("result") or []
                if not syms:
                    raise Failure("documentSymbol returned no symbols for crash.log")
                passed.append(f"documentSymbol ({len(syms)} top-level)")

            if check_nav:
                line_no = 2 + FRAME_LINE       # two lines before the crash block in SMALL_LOG
                text_line = SMALL_LOG.split("\n")[line_no]
                col = text_line.index("MainActivity.kt:42") + 3
                resp = conn.request("textDocument/definition",
                                    {"textDocument": {"uri": file_uri(small)},
                                     "position": {"line": line_no, "character": col}}, timeout)
                if "error" in resp:
                    raise Failure(f"definition returned error: {resp['error']}")
                result = resp.get("result")
                if isinstance(result, dict):
                    result = [result]
                if not result:
                    raise Failure("definition on (MainActivity.kt:42) returned no location")
                loc = result[0]
                target = loc.get("uri") or loc.get("targetUri")
                rng = loc.get("range") or loc.get("targetSelectionRange") or loc.get("targetRange") or {}
                if not target or uri_to_path(target).resolve() != main_activity.resolve():
                    raise Failure(f"definition points to {target}, expected {file_uri(main_activity)}")
                got = rng.get("start", {}).get("line")
                if got != 41:
                    raise Failure(f"definition line {got}, expected 41 (0-based for :42)")
                passed.append("definition (MainActivity.kt:42) -> MainActivity.kt line 41")

            resp = conn.request("shutdown", None, timeout)
            if "error" in resp:
                raise Failure(f"shutdown returned error: {resp['error']}")
            conn.notify("exit", None)
            try:
                code = conn.proc.wait(timeout=timeout)
            except subprocess.TimeoutExpired as exc:
                raise Failure("server did not exit after exit notification") from exc
            time.sleep(0.1)
            if code != 0:
                raise Failure(f"server exit code {code} (expected 0)")
            passed.append("shutdown + exit (code 0)")

            if conn.framing_errors:
                raise Failure("stdout is not clean JSON-RPC:\n  " + "\n  ".join(conn.framing_errors[:5]))
            passed.append("stdout carries only JSON-RPC frames")
        except Failure:
            if conn.stderr_lines and not verbose:
                print("--- server stderr (last 20 lines) ---", file=sys.stderr)
                print("\n".join(conn.stderr_lines[-20:]), file=sys.stderr)
            raise
        finally:
            if conn.proc.poll() is None:
                conn.proc.kill()
                conn.proc.wait()
    return passed


def main() -> int:
    ap = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    ap.add_argument("--mode", required=True, choices=["log"], help="language profile to test")
    ap.add_argument("--server", default="target/debug/log-lsp",
                    help="server command (path or quoted command line), default: target/debug/log-lsp")
    ap.add_argument("--timeout", type=float, default=15.0, help="seconds per step (default 15)")
    ap.add_argument("--skip-symbols", action="store_true", help="skip the documentSymbol check")
    ap.add_argument("--skip-navigation", action="store_true", help="skip the go-to-definition check")
    ap.add_argument("--verbose", action="store_true", help="print traffic and server stderr")
    args = ap.parse_args()

    cmd = shlex.split(args.server)
    exe = Path(cmd[0])
    if os.sep in cmd[0] or exe.exists():
        exe = exe.resolve()
        if not exe.exists():
            print(f"setup error: server binary not found: {exe} (run cargo build first)", file=sys.stderr)
            return 2
        cmd[0] = str(exe)

    try:
        passed = run_log(cmd, args.timeout, not args.skip_symbols, not args.skip_navigation, args.verbose)
    except Failure as exc:
        print(f"FAIL: {exc}", file=sys.stderr)
        return 1
    except OSError as exc:
        print(f"setup error: {exc}", file=sys.stderr)
        return 2
    for item in passed:
        print(f"ok   {item}")
    print(f"PASS: {len(passed)} checks ({args.mode})")
    return 0


if __name__ == "__main__":
    sys.exit(main())
