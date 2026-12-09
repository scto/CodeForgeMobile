#!/usr/bin/env python3
"""JSON-RPC-stdio smoke test for language servers built with the rust-aidl-lsp skill.

Starts the server binary, speaks LSP over stdin/stdout and checks the basics a client
(e.g. CodeForgeMobile) relies on. Only the Python standard library is used.

Checks in --mode aidl:
  1. initialize answers; capabilities contain textDocumentSync (+ definitionProvider)
  2. stdout carries only well-framed JSON-RPC messages (catches println! on stdout)
  3. didOpen of a broken file -> publishDiagnostics with >= 1 diagnostic
  4. textDocument/definition on an import -> Location inside Bar.aidl
  5. shutdown + exit -> process exits with code 0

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

IFOO = """package com.example;

import com.example.Bar;

// Broken on purpose: oneway with a return value, parcelable without direction tag.
oneway interface IFoo {
    int send(Bar bar);
    void ok(in Bar bar);
"""
# NOTE: the closing brace is missing on purpose, too (syntax error must not crash the server).

BAR = """package com.example;

parcelable Bar {
    String id;
    int count;
}
"""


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


def run_aidl(cmd: list[str], timeout: float, check_definition: bool, verbose: bool) -> list[str]:
    passed: list[str] = []
    with tempfile.TemporaryDirectory(prefix="aidl-smoke-") as tmp:
        root = Path(tmp).resolve()
        pkg = root / "app" / "src" / "main" / "aidl" / "com" / "example"
        pkg.mkdir(parents=True)
        (root / "settings.gradle.kts").write_text('include(":app")\n')
        (root / "app" / "build.gradle.kts").write_text("android { buildFeatures { aidl = true } }\n")
        ifoo, bar = pkg / "IFoo.aidl", pkg / "Bar.aidl"
        ifoo.write_text(IFOO)
        bar.write_text(BAR)

        conn = LspConnection(cmd, root, verbose)
        try:
            # 1. initialize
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
                            "definition": {"linkSupport": False},
                            "codeAction": {"codeActionLiteralSupport": {"codeActionKind": {"valueSet": ["quickfix"]}}},
                            "synchronization": {"didSave": True},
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
            if check_definition and not caps.get("definitionProvider"):
                raise Failure("initialize: capabilities.definitionProvider missing")
            passed.append("initialize + capabilities")
            conn.notify("initialized", {})

            # 3. diagnostics for the broken file
            ifoo_uri = file_uri(ifoo)
            conn.notify(
                "textDocument/didOpen",
                {"textDocument": {"uri": ifoo_uri, "languageId": "aidl", "version": 1, "text": IFOO}},
            )

            def has_diags(m: dict) -> bool:
                if m.get("method") != "textDocument/publishDiagnostics":
                    return False
                p = m.get("params", {})
                return uri_to_path(p.get("uri", "")) == ifoo and len(p.get("diagnostics", [])) > 0

            diag_msg = conn.wait_for(has_diags, timeout, "publishDiagnostics with >= 1 diagnostic for IFoo.aidl")
            diags = diag_msg["params"]["diagnostics"]
            for d in diags:
                r = d.get("range", {})
                if not all(k in r.get("start", {}) for k in ("line", "character")):
                    raise Failure(f"diagnostic without valid range: {d}")
            passed.append(f"publishDiagnostics ({len(diags)} diagnostics)")

            # 4. go-to-definition on `Bar` in `import com.example.Bar;`
            if check_definition:
                line_no = IFOO.splitlines().index("import com.example.Bar;")
                col = "import com.example.Bar;".index("Bar;") + 1
                resp = conn.request(
                    "textDocument/definition",
                    {"textDocument": {"uri": ifoo_uri}, "position": {"line": line_no, "character": col}},
                    timeout,
                )
                if "error" in resp:
                    raise Failure(f"definition returned error: {resp['error']}")
                result = resp.get("result")
                if isinstance(result, dict):
                    result = [result]
                if not result:
                    raise Failure("definition on import com.example.Bar returned no location")
                first = result[0]
                target = first.get("uri") or first.get("targetUri")
                if not target or uri_to_path(target).resolve() != bar.resolve():
                    raise Failure(f"definition points to {target}, expected {file_uri(bar)}")
                passed.append("definition import -> Bar.aidl")

            # 5. shutdown / exit
            resp = conn.request("shutdown", None, timeout)
            if "error" in resp:
                raise Failure(f"shutdown returned error: {resp['error']}")
            conn.notify("exit", None)
            try:
                code = conn.proc.wait(timeout=timeout)
            except subprocess.TimeoutExpired as exc:
                raise Failure("server did not exit after exit notification") from exc
            time.sleep(0.1)  # let the reader thread drain stdout
            if code != 0:
                raise Failure(f"server exit code {code} (expected 0)")
            passed.append("shutdown + exit (code 0)")

            # 2. stdout hygiene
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
    ap.add_argument("--mode", required=True, choices=["aidl"], help="language profile to test")
    ap.add_argument(
        "--server",
        default="target/debug/aidl-lsp",
        help="server command (path or quoted command line), default: target/debug/aidl-lsp",
    )
    ap.add_argument("--timeout", type=float, default=15.0, help="seconds per step (default 15)")
    ap.add_argument("--skip-definition", action="store_true", help="skip the go-to-definition check")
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
        passed = run_aidl(cmd, args.timeout, not args.skip_definition, args.verbose)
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
