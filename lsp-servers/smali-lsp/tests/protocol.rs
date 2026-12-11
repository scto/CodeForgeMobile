//! End-to-End über stdio: Workspace-Scan, Definition in eine nicht geöffnete Datei, Hover,
//! prepareRename/rename (methodenlokal), sauberes Beenden.

use std::io::{BufRead, BufReader, Read, Write};
use std::path::{Path, PathBuf};
use std::process::{Child, ChildStdin, Command, Stdio};
use std::sync::mpsc::{Receiver, channel};
use std::time::Duration;

use serde_json::{Value, json};

const FOO: &str = ".class public Lcom/example/Foo;\n.super Ljava/lang/Object;\n\n.method public run(I)V\n    .locals 1\n    new-instance v0, Lcom/example/Bar;\n    if-eqz p1, :done\n    goto :done\n    :done\n    return-void\n.end method\n\n.method public two()V\n    .locals 0\n    goto :done\n    :done\n    return-void\n.end method\n";
const BAR: &str = ".class public Lcom/example/Bar;\n.super Ljava/lang/Object;\n";

struct Conn {
    child: Child,
    stdin: ChildStdin,
    rx: Receiver<Value>,
    next_id: i64,
}

impl Conn {
    fn start(cwd: &Path) -> Self {
        let mut child = Command::new(env!("CARGO_BIN_EXE_smali-lsp"))
            .current_dir(cwd)
            .stdin(Stdio::piped())
            .stdout(Stdio::piped())
            .stderr(Stdio::null())
            .spawn()
            .expect("Server startet");
        let stdin = child.stdin.take().unwrap();
        let stdout = child.stdout.take().unwrap();
        let (tx, rx) = channel();
        std::thread::spawn(move || {
            let mut r = BufReader::new(stdout);
            loop {
                let mut len = 0usize;
                loop {
                    let mut line = String::new();
                    if r.read_line(&mut line).unwrap_or(0) == 0 {
                        return;
                    }
                    let line = line.trim_end();
                    if line.is_empty() {
                        break;
                    }
                    if let Some(v) = line.strip_prefix("Content-Length:") {
                        len = v.trim().parse().unwrap();
                    } else {
                        panic!("Nicht-LSP-Ausgabe auf stdout: {line}");
                    }
                }
                let mut body = vec![0; len];
                r.read_exact(&mut body).unwrap();
                if tx.send(serde_json::from_slice(&body).unwrap()).is_err() {
                    return;
                }
            }
        });
        Self { child, stdin, rx, next_id: 1 }
    }

    fn send(&mut self, v: Value) {
        let body = serde_json::to_vec(&v).unwrap();
        write!(self.stdin, "Content-Length: {}\r\n\r\n", body.len()).unwrap();
        self.stdin.write_all(&body).unwrap();
        self.stdin.flush().unwrap();
    }

    fn notify(&mut self, method: &str, params: Value) {
        self.send(json!({"jsonrpc": "2.0", "method": method, "params": params}));
    }

    fn request(&mut self, method: &str, params: Value) -> Value {
        let id = self.next_id;
        self.next_id += 1;
        self.send(json!({"jsonrpc": "2.0", "id": id, "method": method, "params": params}));
        loop {
            let msg = self.rx.recv_timeout(Duration::from_secs(20)).expect("Antwort");
            if msg.get("method").is_some() && msg.get("id").is_some() {
                // Server→Client-Anfrage (client/registerCapability) beantworten
                let rid = msg["id"].clone();
                self.send(json!({"jsonrpc": "2.0", "id": rid, "result": null}));
                continue;
            }
            if msg.get("id") == Some(&json!(id)) {
                return msg;
            }
        }
    }
}

fn file_uri(p: &Path) -> String {
    format!("file://{}", p.display())
}

fn temp_ws() -> PathBuf {
    let dir = std::env::temp_dir().join(format!("smali-lsp-proto-{}", std::process::id()));
    let pkg = dir.join("smali/com/example");
    std::fs::create_dir_all(&pkg).unwrap();
    std::fs::write(pkg.join("Foo.smali"), FOO).unwrap();
    std::fs::write(pkg.join("Bar.smali"), BAR).unwrap();
    dir
}

fn pos_of(needle: &str, delta: u32) -> Value {
    for (i, line) in FOO.lines().enumerate() {
        if let Some(c) = line.find(needle) {
            return json!({"line": i, "character": c as u32 + delta});
        }
    }
    panic!("{needle} nicht gefunden");
}

#[test]
fn stdio_end_to_end() {
    let ws = temp_ws();
    let foo = ws.join("smali/com/example/Foo.smali");
    let bar = ws.join("smali/com/example/Bar.smali");
    let mut c = Conn::start(&ws);

    let init = c.request(
        "initialize",
        json!({"processId": null, "rootUri": file_uri(&ws), "capabilities": {},
               "workspaceFolders": [{"uri": file_uri(&ws), "name": "ws"}]}),
    );
    let caps = &init["result"]["capabilities"];
    assert_eq!(caps["textDocumentSync"]["change"], json!(2));
    assert_eq!(caps["renameProvider"]["prepareProvider"], json!(true));
    assert_eq!(caps["hoverProvider"], json!(true));
    c.notify("initialized", json!({}));
    let foo_uri = file_uri(&foo);
    c.notify(
        "textDocument/didOpen",
        json!({"textDocument": {"uri": foo_uri, "languageId": "smali", "version": 1, "text": FOO}}),
    );

    // Definition: Lcom/example/Bar; → Bar.smali (nur über den Workspace-Scan bekannt)
    let r = c.request(
        "textDocument/definition",
        json!({"textDocument": {"uri": foo_uri}, "position": pos_of("Lcom/example/Bar;", 3)}),
    );
    assert_eq!(r["result"]["uri"], json!(file_uri(&bar)), "{r}");
    assert_eq!(r["result"]["range"]["start"], json!({"line": 0, "character": 14}));

    // Hover auf Opcode
    let r = c.request(
        "textDocument/hover",
        json!({"textDocument": {"uri": foo_uri}, "position": pos_of("new-instance", 2)}),
    );
    let md = r["result"]["contents"]["value"].as_str().unwrap_or_default().to_string();
    assert!(md.contains("Format `21c`"), "{md}");

    // prepareRename auf Label, dann rename → nur Methode run()
    let p = pos_of("if-eqz p1, :done", 12);
    let r = c.request("textDocument/prepareRename", json!({"textDocument": {"uri": foo_uri}, "position": p}));
    assert_eq!(r["result"]["placeholder"], json!("done"), "{r}");
    let r = c.request(
        "textDocument/rename",
        json!({"textDocument": {"uri": foo_uri}, "position": p, "newName": "finish"}),
    );
    let edits = r["result"]["changes"][&foo_uri].as_array().cloned().unwrap_or_default();
    assert_eq!(edits.len(), 3, "{r}");
    assert!(edits.iter().all(|e| e["range"]["start"]["line"].as_u64().unwrap() < 11));
    assert!(edits.iter().all(|e| e["newText"] == json!("finish")));

    // ungültiger Name → Fehler statt Edit
    let r = c.request(
        "textDocument/rename",
        json!({"textDocument": {"uri": foo_uri}, "position": p, "newName": "a b"}),
    );
    assert!(r.get("error").is_some(), "{r}");

    // prepareRename außerhalb eines Labels → null
    let r = c.request(
        "textDocument/prepareRename",
        json!({"textDocument": {"uri": foo_uri}, "position": pos_of("return-void", 1)}),
    );
    assert!(r["result"].is_null(), "{r}");

    let r = c.request("shutdown", Value::Null);
    assert!(r.get("error").is_none());
    c.notify("exit", Value::Null);
    let status = c.child.wait().unwrap();
    assert!(status.success());
    let _ = std::fs::remove_dir_all(&ws);
}
