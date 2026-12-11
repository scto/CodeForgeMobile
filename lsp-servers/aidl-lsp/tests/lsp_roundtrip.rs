//! End-to-end test over stdio: didOpen → publishDiagnostics (ERROR, codes) →
//! textDocument/codeAction returns QUICKFIX actions with workspace edits.
//! Uses only std (no extra dev-dependencies) and the real binary.

use std::io::{BufRead, BufReader, Read, Write};
use std::process::{Command, Stdio};
use std::sync::mpsc;
use std::time::Duration;

const SRC: &str = concat!(
    "package com.example;\n",
    "parcelable Bar { int a; }\n",
    "oneway interface IFoo {\n",
    "    int send(Bar bar);\n",
    "    void name(out String s);\n",
    "}\n",
);

fn frame(msg: &str) -> Vec<u8> {
    format!("Content-Length: {}\r\n\r\n{msg}", msg.len()).into_bytes()
}

/// Minimal JSON helpers – enough for assertions without serde in dev-deps.
fn contains_all(hay: &str, needles: &[&str]) -> bool {
    needles.iter().all(|n| hay.contains(n))
}

#[test]
fn diagnostics_and_quick_fixes_over_stdio() {
    let mut child = Command::new(env!("CARGO_BIN_EXE_aidl-lsp"))
        .stdin(Stdio::piped())
        .stdout(Stdio::piped())
        .stderr(Stdio::null())
        .spawn()
        .expect("spawn aidl-lsp");
    let mut stdin = child.stdin.take().expect("stdin");
    let stdout = child.stdout.take().expect("stdout");

    let (tx, rx) = mpsc::channel::<String>();
    std::thread::spawn(move || {
        let mut reader = BufReader::new(stdout);
        loop {
            let mut len = None;
            loop {
                let mut line = String::new();
                if reader.read_line(&mut line).unwrap_or(0) == 0 {
                    return;
                }
                let line = line.trim_end();
                if line.is_empty() {
                    break;
                }
                if let Some(v) = line.strip_prefix("Content-Length: ") {
                    len = v.parse::<usize>().ok();
                } else {
                    panic!("non-header line on stdout: {line}");
                }
            }
            let mut body = vec![0; len.expect("Content-Length")];
            if reader.read_exact(&mut body).is_err() {
                return;
            }
            if tx.send(String::from_utf8_lossy(&body).into_owned()).is_err() {
                return;
            }
        }
    });
    let wait = |pred: &dyn Fn(&str) -> bool| -> String {
        loop {
            let m = rx.recv_timeout(Duration::from_secs(20)).expect("timeout waiting for server message");
            if pred(&m) {
                return m;
            }
        }
    };

    let uri = "file:///tmp/aidl-lsp-roundtrip/com/example/IFoo.aidl";
    let text = SRC.replace('\n', "\\n");
    let mut send = |s: String| stdin.write_all(&frame(&s)).and_then(|_| stdin.flush()).expect("write");

    send(r#"{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"processId":null,"rootUri":null,"capabilities":{}}}"#.into());
    let init = wait(&|m| m.contains(r#""id":1"#));
    assert!(contains_all(&init, &["codeActionProvider", "quickfix", "textDocumentSync", "definitionProvider"]), "{init}");
    send(r#"{"jsonrpc":"2.0","method":"initialized","params":{}}"#.into());

    send(format!(
        r#"{{"jsonrpc":"2.0","method":"textDocument/didOpen","params":{{"textDocument":{{"uri":"{uri}","languageId":"aidl","version":1,"text":"{text}"}}}}}}"#
    ));
    let diags = wait(&|m| m.contains("publishDiagnostics") && m.contains("aidl::"));
    assert!(
        contains_all(
            &diags,
            &[r#""aidl::oneway-return""#, r#""aidl::missing-direction""#, r#""aidl::invalid-direction""#, r#""severity":1"#]
        ),
        "{diags}"
    );

    // code action on line 3 (`int send(Bar bar);`) – whole line range, no context diagnostics
    send(format!(
        r#"{{"jsonrpc":"2.0","id":2,"method":"textDocument/codeAction","params":{{"textDocument":{{"uri":"{uri}"}},"range":{{"start":{{"line":3,"character":0}},"end":{{"line":3,"character":22}}}},"context":{{"diagnostics":[]}}}}}}"#
    ));
    let actions = wait(&|m| m.contains(r#""id":2"#));
    assert!(
        contains_all(
            &actions,
            &[
                r#""kind":"quickfix""#,
                "Rückgabetyp durch `void` ersetzen",
                "Richtung `in` einfügen",
                r#""newText":"void""#,
                r#""newText":"in ""#,
                r#""isPreferred":true"#,
            ]
        ),
        "{actions}"
    );

    // filtered by the client's diagnostic: only the invalid-direction fix on line 4
    send(format!(
        r#"{{"jsonrpc":"2.0","id":3,"method":"textDocument/codeAction","params":{{"textDocument":{{"uri":"{uri}"}},"range":{{"start":{{"line":4,"character":14}},"end":{{"line":4,"character":17}}}},"context":{{"diagnostics":[{{"range":{{"start":{{"line":4,"character":14}},"end":{{"line":4,"character":17}}}},"message":"x","code":"aidl::invalid-direction"}}]}}}}}}"#
    ));
    let filtered = wait(&|m| m.contains(r#""id":3"#));
    assert!(filtered.contains("Richtungs-Tag `out` entfernen"), "{filtered}");
    assert!(!filtered.contains("Rückgabetyp"), "{filtered}");

    send(r#"{"jsonrpc":"2.0","id":4,"method":"shutdown"}"#.into());
    wait(&|m| m.contains(r#""id":4"#));
    send(r#"{"jsonrpc":"2.0","method":"exit"}"#.into());
    let status = child.wait().expect("wait");
    assert!(status.success(), "exit status {status}");
}
