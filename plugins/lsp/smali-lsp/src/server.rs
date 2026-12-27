//! `impl LanguageServer` – dünne Schicht über document/check/features/index.

use std::collections::HashMap;
use std::path::PathBuf;
use std::sync::{Arc, Mutex};
use std::time::Duration;

use dashmap::DashMap;
use tokio::sync::watch;
use tower_lsp_server::jsonrpc::{Error, Result};
use tower_lsp_server::ls_types::*;
use tower_lsp_server::{Client, LanguageServer};

use crate::check::{self, Severity};
use crate::document::Document;
use crate::features::{definition, extra, hover, rename};
use crate::index::{self, WorkspaceIndex};
use crate::line_index;

pub struct Backend {
    client: Client,
    docs: DashMap<Uri, Document>,
    index: Arc<WorkspaceIndex>,
    roots: Mutex<Vec<PathBuf>>,
    index_ready: watch::Sender<bool>,
}

impl Backend {
    pub fn new(client: Client) -> Self {
        let (tx, _rx) = watch::channel(false);
        Self { client, docs: DashMap::new(), index: Arc::new(WorkspaceIndex::new()), roots: Mutex::new(Vec::new()), index_ready: tx }
    }

    /// Diagnosen berechnen (ohne `.await` unter einem DashMap-Guard) und veröffentlichen.
    async fn publish(&self, uri: Uri) {
        let computed = self.docs.get(&uri).map(|doc| {
            let root = doc.root();
            let diags = check::check(&root, &doc.errors, &doc.model);
            let lsp: Vec<Diagnostic> = diags
                .into_iter()
                .map(|d| Diagnostic {
                    range: line_index::range(&doc.rope, d.range),
                    severity: Some(match d.severity {
                        Severity::Error => DiagnosticSeverity::ERROR,
                        Severity::Warning => DiagnosticSeverity::WARNING,
                        Severity::Hint => DiagnosticSeverity::HINT,
                    }),
                    code: Some(NumberOrString::String(d.code.to_string())),
                    source: Some("smali".to_string()),
                    message: d.message,
                    tags: (d.code == "unused-label").then(|| vec![DiagnosticTag::UNNECESSARY]),
                    ..Default::default()
                })
                .collect();
            (lsp, doc.version)
        });
        if let Some((diags, version)) = computed {
            self.client.publish_diagnostics(uri, diags, Some(version)).await;
        }
    }

    fn reindex_open(&self, uri: &Uri) {
        if let Some(doc) = self.docs.get(uri) {
            self.index.update_from_model(uri, &doc.model, &doc.rope);
        }
    }

    /// Wartet (begrenzt) auf den ersten Workspace-Scan, damit Navigation direkt nach dem Start klappt.
    async fn wait_for_index(&self) {
        let mut rx = self.index_ready.subscribe();
        let _ = tokio::time::timeout(Duration::from_secs(5), rx.wait_for(|r| *r)).await;
    }

    fn offset(&self, uri: &Uri, pos: Position) -> Option<rowan::TextSize> {
        self.docs.get(uri).map(|d| line_index::text_size(&d.rope, pos))
    }
}

fn root_paths(params: &InitializeParams) -> Vec<PathBuf> {
    let mut roots: Vec<PathBuf> = params
        .workspace_folders
        .iter()
        .flatten()
        .filter_map(|f| f.uri.to_file_path().map(|p| p.into_owned()))
        .collect();
    if roots.is_empty() {
        #[allow(deprecated)]
        if let Some(p) = params.root_uri.as_ref().and_then(|u| u.to_file_path()) {
            roots.push(p.into_owned());
        }
    }
    roots
}

impl LanguageServer for Backend {
    async fn initialize(&self, params: InitializeParams) -> Result<InitializeResult> {
        *self.roots.lock().unwrap_or_else(|e| e.into_inner()) = root_paths(&params);
        Ok(InitializeResult {
            server_info: Some(ServerInfo { name: "smali-lsp".into(), version: Some(env!("CARGO_PKG_VERSION").into()) }),
            capabilities: ServerCapabilities {
                position_encoding: Some(PositionEncodingKind::UTF16),
                text_document_sync: Some(TextDocumentSyncCapability::Options(TextDocumentSyncOptions {
                    open_close: Some(true),
                    change: Some(TextDocumentSyncKind::INCREMENTAL),
                    ..Default::default()
                })),
                hover_provider: Some(HoverProviderCapability::Simple(true)),
                document_symbol_provider: Some(OneOf::Left(true)),
                folding_range_provider: Some(FoldingRangeProviderCapability::Simple(true)),
                document_highlight_provider: Some(OneOf::Left(true)),
                completion_provider: Some(CompletionOptions {
                    trigger_characters: Some(vec![":".into(), " ".into(), ",".into(), "L".into(), ".".into()]),
                    ..Default::default()
                }),
                definition_provider: Some(OneOf::Left(true)),
                rename_provider: Some(OneOf::Right(RenameOptions {
                    prepare_provider: Some(true),
                    work_done_progress_options: Default::default(),
                })),
                ..Default::default()
            },
            offset_encoding: None,
        })
    }

    async fn initialized(&self, _: InitializedParams) {
        // Dateibeobachtung registrieren (Antwort nicht abwarten müssen wir nicht, Fehler nur loggen)
        let opts = DidChangeWatchedFilesRegistrationOptions {
            watchers: vec![FileSystemWatcher { glob_pattern: GlobPattern::String("**/*.smali".into()), kind: None }],
        };
        let reg = Registration {
            id: "smali-watch".into(),
            method: "workspace/didChangeWatchedFiles".into(),
            register_options: serde_json::to_value(opts).ok(),
        };
        let client = self.client.clone();
        tokio::spawn(async move {
            if let Err(e) = client.register_capability(vec![reg]).await {
                tracing::debug!("didChangeWatchedFiles nicht registriert: {e}");
            }
        });

        let roots = self.roots.lock().unwrap_or_else(|e| e.into_inner()).clone();
        let index = Arc::clone(&self.index);
        let ready = self.index_ready.clone();
        tokio::spawn(async move {
            let started = std::time::Instant::now();
            let n = tokio::task::spawn_blocking(move || index::scan(&index, &roots)).await.unwrap_or(0);
            tracing::info!("Workspace-Index: {n} .smali-Dateien in {:?}", started.elapsed());
            // send_replace speichert den Wert auch ohne aktiven Empfänger (send() würde ihn verwerfen)
            ready.send_replace(true);
        });
    }

    async fn shutdown(&self) -> Result<()> {
        Ok(())
    }

    async fn did_open(&self, params: DidOpenTextDocumentParams) {
        let td = params.text_document;
        self.docs.insert(td.uri.clone(), Document::new(&td.text, td.version));
        self.index.set_open(&td.uri, true);
        self.reindex_open(&td.uri);
        self.publish(td.uri).await;
    }

    async fn did_change(&self, params: DidChangeTextDocumentParams) {
        let uri = params.text_document.uri;
        if let Some(mut doc) = self.docs.get_mut(&uri) {
            doc.apply_changes(params.content_changes, params.text_document.version);
        }
        self.reindex_open(&uri);
        self.publish(uri).await;
    }

    async fn did_close(&self, params: DidCloseTextDocumentParams) {
        let uri = params.text_document.uri;
        self.docs.remove(&uri);
        self.index.set_open(&uri, false);
        // Stand auf dem Datenträger wieder maßgeblich
        let path = uri.to_file_path().map(|p| p.into_owned());
        match path.and_then(|p| std::fs::read_to_string(p).ok()) {
            Some(text) => self.index.update_from_disk(&uri, &text),
            None => self.index.remove_file(&uri),
        }
        self.client.publish_diagnostics(uri, Vec::new(), None).await;
    }

    async fn did_change_watched_files(&self, params: DidChangeWatchedFilesParams) {
        for ev in params.changes {
            if ev.typ == FileChangeType::DELETED {
                if !self.index.is_open(&ev.uri) {
                    self.index.remove_file(&ev.uri);
                }
                continue;
            }
            let Some(path) = ev.uri.to_file_path().map(|p| p.into_owned()) else { continue };
            if !index::has_smali_ext(&path) {
                continue;
            }
            if let Ok(text) = tokio::fs::read_to_string(&path).await {
                self.index.update_from_disk(&ev.uri, &text);
            }
        }
    }

    async fn hover(&self, params: HoverParams) -> Result<Option<Hover>> {
        let pos = params.text_document_position_params;
        let uri = pos.text_document.uri;
        let Some(doc) = self.docs.get(&uri) else { return Ok(None) };
        let offset = line_index::text_size(&doc.rope, pos.position);
        Ok(hover::hover(&doc, offset, Some(&self.index)).map(|h| Hover {
            contents: HoverContents::Markup(MarkupContent { kind: MarkupKind::Markdown, value: h.markdown }),
            range: Some(line_index::range(&doc.rope, h.range)),
        }))
    }

    async fn document_symbol(&self, params: DocumentSymbolParams) -> Result<Option<DocumentSymbolResponse>> {
        let Some(doc) = self.docs.get(&params.text_document.uri) else { return Ok(None) };
        Ok(Some(DocumentSymbolResponse::Nested(extra::document_symbols(&doc.model, &doc.root(), &doc.rope))))
    }

    async fn folding_range(&self, params: FoldingRangeParams) -> Result<Option<Vec<FoldingRange>>> {
        let Some(doc) = self.docs.get(&params.text_document.uri) else { return Ok(None) };
        Ok(Some(extra::folding_ranges(&doc.root(), &doc.rope)))
    }

    async fn document_highlight(&self, params: DocumentHighlightParams) -> Result<Option<Vec<DocumentHighlight>>> {
        let pos = params.text_document_position_params;
        let Some(doc) = self.docs.get(&pos.text_document.uri) else { return Ok(None) };
        let offset = line_index::text_size(&doc.rope, pos.position);
        Ok(Some(extra::highlights(&doc.model, &doc.root(), &doc.rope, offset)))
    }

    async fn completion(&self, params: CompletionParams) -> Result<Option<CompletionResponse>> {
        let pos = params.text_document_position;
        let classes = self.index.class_names();
        let Some(doc) = self.docs.get(&pos.text_document.uri) else { return Ok(None) };
        let offset = line_index::text_size(&doc.rope, pos.position);
        Ok(Some(CompletionResponse::Array(extra::completion(&doc.model, &doc.text, offset, &classes))))
    }

    async fn goto_definition(&self, params: GotoDefinitionParams) -> Result<Option<GotoDefinitionResponse>> {
        let pos = params.text_document_position_params;
        let uri = pos.text_document.uri;
        let Some(offset) = self.offset(&uri, pos.position) else { return Ok(None) };
        let target = match self.docs.get(&uri) {
            Some(doc) => definition::target_at(&doc, offset),
            None => return Ok(None),
        };
        let Some(target) = target else { return Ok(None) };
        if !matches!(target, definition::Target::Local(_)) {
            self.wait_for_index().await;
        }
        let loc = self.docs.get(&uri).and_then(|doc| definition::resolve(&doc, &uri, &target, &self.index));
        Ok(loc.map(GotoDefinitionResponse::Scalar))
    }

    async fn prepare_rename(&self, params: TextDocumentPositionParams) -> Result<Option<PrepareRenameResponse>> {
        let uri = params.text_document.uri;
        let Some(doc) = self.docs.get(&uri) else { return Ok(None) };
        let offset = line_index::text_size(&doc.rope, params.position);
        Ok(rename::prepare(&doc, offset).map(|t| PrepareRenameResponse::RangeWithPlaceholder {
            range: line_index::range(&doc.rope, t.range),
            placeholder: t.name,
        }))
    }

    async fn rename(&self, params: RenameParams) -> Result<Option<WorkspaceEdit>> {
        let pos = params.text_document_position;
        let uri = pos.text_document.uri;
        let Some(doc) = self.docs.get(&uri) else { return Ok(None) };
        let offset = line_index::text_size(&doc.rope, pos.position);
        let new_name = params.new_name.strip_prefix(':').unwrap_or(&params.new_name).to_string();
        let ranges = rename::rename(&doc, offset, &new_name).map_err(Error::invalid_params)?;
        let edits = ranges
            .into_iter()
            .map(|r| TextEdit::new(line_index::range(&doc.rope, r), new_name.clone()))
            .collect();
        drop(doc);
        Ok(Some(WorkspaceEdit { changes: Some(HashMap::from([(uri, edits)])), ..Default::default() }))
    }
}
