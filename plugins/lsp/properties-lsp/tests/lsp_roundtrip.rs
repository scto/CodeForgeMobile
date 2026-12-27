//! LSP-Roundtrip über stdio mit dem echten Binary: Diagnosen → Code-Action → inkrementeller Edit → Diagnose weg.

use std::io::{BufRead, BufReader, Read, Write};
use std::process::{Child, ChildStdin, Command, Stdio};
use std::sync::mpsc::{Receiver, channel};
use std::time::Duration;

use serde_json::{Value, json};

struct Client {
    child: Child,
    stdin: ChildStdin,
    rx: Receiver<Value>,
    next_id: i64,
}

impl Client {
    fn start() -> Self {
        let mut child = Command::new(env!("CARGO_BIN_EXE_properties-lsp"))
            .stdin(Stdio::piped())
            .stdout(Stdio::piped())
            .stderr(Stdio::null())
            .spawn()
            .expect("Server startet");
        let stdin = child.stdin.take().unwrap();
        let stdout = child.stdout.take().unwrap();
        let (tx, rx) = channel();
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
                    let (name, value) = line.split_at(line.find(':').expect("Header mit ':'"));
                    assert!(name.eq_ignore_ascii_case("Content-Length") || name.eq_ignore_ascii_case("Content-Type"), "Header {line:?}");
                    if name.eq_ignore_ascii_case("Content-Length") {
                        len = Some(value[1..].trim().parse::<usize>().unwrap());
                    }
                }
                let mut body = vec![0; len.expect("Content-Length")];
                reader.read_exact(&mut body).unwrap();
                if tx.send(serde_json::from_slice(&body).expect("gültiges JSON")).is_err() {
                    return;
                }
            }
        });
        Self { child, stdin, rx, next_id: 1 }
    }

    fn send(&mut self, msg: Value) {
        let body = msg.to_string();
        write!(self.stdin, "Content-Length: {}\r\n\r\n{body}", body.len()).unwrap();
        self.stdin.flush().unwrap();
    }

    fn notify(&mut self, method: &str, params: Value) {
        self.send(json!({"jsonrpc": "2.0", "method": method, "params": params}));
    }

    fn request(&mut self, method: &str, params: Value) -> Value {
        let id = self.next_id;
        self.next_id += 1;
        self.send(json!({"jsonrpc": "2.0", "id": id, "method": method, "params": params}));
        let resp = self.wait(|m| m["id"] == json!(id) && m.get("method").is_none());
        assert!(resp.get("error").is_none(), "{method}: {resp}");
        resp["result"].clone()
    }

    fn wait(&mut self, pred: impl Fn(&Value) -> bool) -> Value {
        loop {
            let msg = self.rx.recv_timeout(Duration::from_secs(20)).expect("Antwort innerhalb von 20 s");
            if pred(&msg) {
                return msg;
            }
        }
    }

    fn diagnostics(&mut self, uri: &str) -> Vec<Value> {
        let msg = self.wait(|m| m["method"] == "textDocument/publishDiagnostics" && m["params"]["uri"] == uri);
        msg["params"]["diagnostics"].as_array().cloned().unwrap_or_default()
    }
}

#[test]
fn diagnostics_code_action_completion_over_stdio() {
    let mut c = Client::start();
    let init = c.request("initialize", json!({"processId": null, "rootUri": null, "capabilities": {}}));
    let caps = &init["capabilities"];
    assert_eq!(caps["textDocumentSync"], json!(2), "inkrementell");
    assert!(caps["completionProvider"].is_object());
    assert!(caps["codeActionProvider"].is_object());
    c.notify("initialized", json!({}));

    // local.properties: Windows-Pfad → Error, bevorzugter Quick-Fix maskiert.
    let local = "file:///tmp/props-lsp-test/local.properties";
    let text = "sdk.dir=C:\\Users\\me\\Sdk\n";
    c.notify("textDocument/didOpen", json!({"textDocument": {"uri": local, "languageId": "properties", "version": 1, "text": text}}));
    let diags = c.diagnostics(local);
    let diag = diags.iter().find(|d| d["code"] == "unescaped-windows-path").expect("Windows-Pfad-Diagnose");
    assert_eq!(diag["severity"], json!(1));
    assert_eq!(diag["range"]["start"], json!({"line": 0, "character": 8}));

    let actions = c.request(
        "textDocument/codeAction",
        json!({"textDocument": {"uri": local}, "range": diag["range"], "context": {"diagnostics": [diag], "only": ["quickfix"]}}),
    );
    let actions = actions.as_array().unwrap();
    let preferred = actions
        .iter()
        .find(|a| a["isPreferred"] == json!(true) && a["diagnostics"][0]["code"] == "unescaped-windows-path")
        .expect("bevorzugte Aktion");
    assert_eq!(preferred["kind"], "quickfix");
    let edits = preferred["edit"]["changes"][local].as_array().unwrap();
    assert_eq!(edits.len(), 1);
    assert_eq!(edits[0]["newText"], "C\\:\\\\Users\\\\me\\\\Sdk");

    // Edit inkrementell zurückspielen → keine Diagnose mehr.
    c.notify(
        "textDocument/didChange",
        json!({"textDocument": {"uri": local, "version": 2}, "contentChanges": [{"range": edits[0]["range"], "text": edits[0]["newText"]}]}),
    );
    assert!(c.diagnostics(local).is_empty());

    // Kein Quick-Fix, wenn nur Refactorings angefragt werden.
    let none = c.request(
        "textDocument/codeAction",
        json!({"textDocument": {"uri": local}, "range": diag["range"], "context": {"diagnostics": [], "only": ["refactor"]}}),
    );
    assert_eq!(none, json!([]));

    // gradle.properties: Completion nach Umlaut (UTF-16-Spalten) und Wert-Completion.
    let gradle = "file:///tmp/props-lsp-test/gradle.properties";
    let text = "app.name=Bäckerei\norg.gradle.\norg.gradle.caching=";
    c.notify("textDocument/didOpen", json!({"textDocument": {"uri": gradle, "languageId": "properties", "version": 1, "text": text}}));
    let _ = c.diagnostics(gradle);
    let items = c.request("textDocument/completion", json!({"textDocument": {"uri": gradle}, "position": {"line": 1, "character": 11}}));
    let items = items.as_array().unwrap();
    let jvm = items.iter().find(|i| i["label"] == "org.gradle.jvmargs").expect("org.gradle.jvmargs");
    assert_eq!(jvm["textEdit"]["range"], json!({"start": {"line": 1, "character": 0}, "end": {"line": 1, "character": 11}}));
    let values = c.request("textDocument/completion", json!({"textDocument": {"uri": gradle}, "position": {"line": 2, "character": 19}}));
    let labels: Vec<_> = values.as_array().unwrap().iter().map(|i| i["label"].as_str().unwrap().to_owned()).collect();
    assert_eq!(labels, vec!["true", "false"]);

    c.request("shutdown", Value::Null);
    c.notify("exit", Value::Null);
    let status = c.child.wait().unwrap();
    assert!(status.success(), "Exit-Code {status:?}");
}
