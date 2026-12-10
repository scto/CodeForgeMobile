#!/usr/bin/env python3
"""JSON-RPC-stdio smoke test for language servers built with the rust-smali-lsp skill.

Starts the server binary, speaks LSP over stdin/stdout and checks what a client
(e.g. CodeForgeMobile) relies on. Only the Python standard library is used.

Checks in --mode smali:
  1. initialize answers; capabilities contain textDocumentSync
  2. stdout carries only well-framed JSON-RPC messages (catches println! on stdout)
  3. didOpen of a broken Foo.smali (4-bit overflow, p index >= 16 in invoke-virtual,
     missing label) -> publishDiagnostics with >= 1 diagnostic
  4. definition on Lcom/example/Bar; -> Bar.smali          (skip with --skip-definition)
  5. hover on a member reference -> non-empty               (skip with --skip-hover)
  6. shutdown + exit -> process exits with code 0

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

FOO = """.class public Lcom/example/Foo;
.super Ljava/lang/Object;
.source "Foo.java"

.field private bar:Lcom/example/Bar;

.method public run(I)V
    .locals 16
    const/4 v0, 0x0
    move-object v0, v18
    invoke-virtual {p0, p1}, Lcom/example/Bar;->compute(IJ)[Ljava/lang/String;
    if-eqz p1, :missing_label
    return-void
.end method
"""
BAR_LINE = 4            # zero-based line with Lcom/example/Bar; in the field
INVOKE_LINE = 10        # zero-based line of invoke-virtual

BAR = """.class public Lcom/example/Bar;
.super Ljava/lang/Object;

.method public compute(IJ)[Ljava/lang/String;
    .registers 5
    const/4 v0, 0x0
    return-object v0
.end method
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


def run_smali(cmd: list[str], timeout: float, check_def: bool, check_hover: bool, verbose: bool) -> list[str]:
    passed: list[str] = []
    with tempfile.TemporaryDirectory(prefix="smali-smoke-") as tmp:
        root = Path(tmp).resolve()
        pkg = root / "smali" / "com" / "example"
        pkg.mkdir(parents=True)
        (root / "apktool.yml").write_text("version: 2.9.3\napkFileName: app.apk\n")
        foo, bar = pkg / "Foo.smali", pkg / "Bar.smali"
        foo.write_text(FOO)
        bar.write_text(BAR)
        lines = FOO.split("\n")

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
                            "hover": {"contentFormat": ["markdown", "plaintext"]},
                            "definition": {"linkSupport": False},
                            "rename": {"prepareSupport": True},
                            "documentSymbol": {"hierarchicalDocumentSymbolSupport": True},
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
            if check_def and not caps.get("definitionProvider"):
                raise Failure("initialize: capabilities.definitionProvider missing")
            if check_hover and not caps.get("hoverProvider"):
                raise Failure("initialize: capabilities.hoverProvider missing")
            passed.append("initialize + capabilities")
            conn.notify("initialized", {})

            conn.notify("textDocument/didOpen",
                        {"textDocument": {"uri": file_uri(foo), "languageId": "smali", "version": 1, "text": FOO}})

            def has_diags(m: dict) -> bool:
                if m.get("method") != "textDocument/publishDiagnostics":
                    return False
                p = m.get("params", {})
                return uri_to_path(p.get("uri", "")) == foo and len(p.get("diagnostics", [])) > 0

            msg = conn.wait_for(has_diags, timeout, "publishDiagnostics with >= 1 diagnostic for Foo.smali")
            diags = msg["params"]["diagnostics"]
            for d in diags:
                r = d.get("range", {})
                line = r.get("start", {}).get("line")
                if not isinstance(line, int) or line < 0 or line >= len(lines):
                    raise Failure(f"diagnostic with invalid range: {d}")
            passed.append(f"publishDiagnostics Foo.smali ({len(diags)} diagnostics)")

            if check_def:
                col = lines[BAR_LINE].index("Lcom/example/Bar;") + 5
                resp = conn.request("textDocument/definition",
                                    {"textDocument": {"uri": file_uri(foo)},
                                     "position": {"line": BAR_LINE, "character": col}}, timeout)
                if "error" in resp:
                    raise Failure(f"definition returned error: {resp['error']}")
                result = resp.get("result")
                if isinstance(result, dict):
                    result = [result]
                if not result:
                    raise Failure("definition on Lcom/example/Bar; returned no location")
                target = result[0].get("uri") or result[0].get("targetUri")
                if not target or uri_to_path(target).resolve() != bar.resolve():
                    raise Failure(f"definition points to {target}, expected {file_uri(bar)}")
                passed.append("definition Lcom/example/Bar; -> Bar.smali")

            if check_hover:
                col = lines[INVOKE_LINE].index("->compute") + 4
                resp = conn.request("textDocument/hover",
                                    {"textDocument": {"uri": file_uri(foo)},
                                     "position": {"line": INVOKE_LINE, "character": col}}, timeout)
                if "error" in resp:
                    raise Failure(f"hover returned error: {resp['error']}")
                contents = (resp.get("result") or {}).get("contents")
                text = json.dumps(contents) if contents is not None else ""
                if not contents or len(text) < 6:
                    raise Failure(f"hover on member reference is empty: {contents!r}")
                passed.append("hover member reference")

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
    ap.add_argument("--mode", required=True, choices=["smali"], help="language profile to test")
    ap.add_argument("--server", default="target/debug/smali-lsp",
                    help="server command (path or quoted command line), default: target/debug/smali-lsp")
    ap.add_argument("--timeout", type=float, default=15.0, help="seconds per step (default 15)")
    ap.add_argument("--skip-definition", action="store_true", help="skip the go-to-definition check")
    ap.add_argument("--skip-hover", action="store_true", help="skip the hover check")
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
        passed = run_smali(cmd, args.timeout, not args.skip_definition, not args.skip_hover, args.verbose)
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
