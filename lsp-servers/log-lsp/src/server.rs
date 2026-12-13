//! `impl LanguageServer` – dünn: Dokumente halten, Debounce, Capabilities, Delegation an `features`.

use std::path::PathBuf;
use std::sync::{Arc, RwLock};
use std::time::Duration;

use dashmap::DashMap;
use tokio::sync::Mutex;
use tower_lsp_server::jsonrpc::Result;
use tower_lsp_server::ls_types::*;
use tower_lsp_server::{Client, LanguageServer};

use crate::document::Document;
use crate::features::{self, diagnostics::MAX_DIAGNOSTICS};
use crate::workspace::WorkspaceIndex;

/// Wartezeit nach der letzten Änderung, bevor Diagnosen gesendet werden.
pub const DEBOUNCE: Duration = Duration::from_millis(200);

pub struct Inner {
    client: Client,
    docs: DashMap<String, Document>,
    roots: RwLock<Vec<PathBuf>>,
    ws: Mutex<Option<Arc<WorkspaceIndex>>>,
}

#[derive(Clone)]
pub struct Backend(Arc<Inner>);

impl Backend {
    pub fn new(client: Client) -> Self {
        Self(Arc::new(Inner { client, docs: DashMap::new(), roots: RwLock::new(Vec::new()), ws: Mutex::new(None) }))
    }

    /// Workspace-Index lazy beim ersten Bedarf (blockierender Scan in `spawn_blocking`).
    async fn workspace(&self, hint: &Uri) -> Arc<WorkspaceIndex> {
        let mut guard = self.0.ws.lock().await;
        if let Some(ws) = guard.as_ref() {
            return ws.clone();
        }
        let mut roots = self.0.roots.read().map(|r| r.clone()).unwrap_or_default();
        if roots.is_empty() {
            // ohne Workspace: Ordner des Logs
            if let Some(dir) = hint.to_file_path().and_then(|p| p.parent().map(|d| d.to_path_buf())) {
                roots.push(dir);
            }
        }
        let ws = tokio::task::spawn_blocking(move || WorkspaceIndex::build(&roots)).await.unwrap_or_default();
        tracing::info!(files = ws.file_count(), "Workspace-Index aufgebaut");
        let ws = Arc::new(ws);
        *guard = Some(ws.clone());
        ws
    }

    async fn invalidate_workspace(&self) {
        *self.0.ws.lock().await = None;
    }

    async fn publish_now(&self, uri: Uri) {
        let Some((analysis, version)) =
            self.0.docs.get(uri.as_str()).map(|d| (d.analysis.clone(), d.version))
        else {
            return;
        };
        let diags = features::diagnostics::compute(&analysis, &uri, MAX_DIAGNOSTICS);
        self.0.client.publish_diagnostics(uri, diags, Some(version)).await;
    }

    /// Diagnosen gedrosselt senden; veraltete Läufe (neuere Version) verwerfen.
    fn publish_debounced(&self, uri: Uri, version: i32) {
        let this = self.clone();
        tokio::spawn(async move {
            tokio::time::sleep(DEBOUNCE).await;
            let current = this.0.docs.get(uri.as_str()).map(|d| d.version);
            if current == Some(version) {
                this.publish_now(uri).await;
            }
        });
    }
}

fn roots_from(params: &InitializeParams) -> Vec<PathBuf> {
    let mut roots: Vec<PathBuf> = params
        .workspace_folders
        .iter()
        .flatten()
        .filter_map(|f| f.uri.to_file_path().map(|p| p.into_owned()))
        .collect();
    #[allow(deprecated)]
    if roots.is_empty() {
        if let Some(p) = params.root_uri.as_ref().and_then(|u| u.to_file_path()) {
            roots.push(p.into_owned());
        }
    }
    roots
}

impl LanguageServer for Backend {
    async fn initialize(&self, params: InitializeParams) -> Result<InitializeResult> {
        if let Ok(mut r) = self.0.roots.write() {
            *r = roots_from(&params);
        }
        Ok(InitializeResult {
            server_info: Some(ServerInfo { name: "log-lsp".into(), version: Some(env!("CARGO_PKG_VERSION").into()) }),
            capabilities: ServerCapabilities {
                position_encoding: Some(PositionEncodingKind::UTF16),
                text_document_sync: Some(TextDocumentSyncCapability::Kind(TextDocumentSyncKind::INCREMENTAL)),
                document_symbol_provider: Some(OneOf::Left(true)),
                folding_range_provider: Some(FoldingRangeProviderCapability::Simple(true)),
                document_link_provider: Some(DocumentLinkOptions {
                    resolve_provider: Some(true),
                    work_done_progress_options: WorkDoneProgressOptions::default(),
                }),
                definition_provider: Some(OneOf::Left(true)),
                hover_provider: Some(HoverProviderCapability::Simple(true)),
                document_highlight_provider: Some(OneOf::Left(true)),
                ..ServerCapabilities::default()
            },
            ..InitializeResult::default()
        })
    }

    async fn initialized(&self, _: InitializedParams) {
        tracing::info!("log-lsp initialisiert");
    }

    async fn shutdown(&self) -> Result<()> {
        Ok(())
    }

    async fn did_open(&self, params: DidOpenTextDocumentParams) {
        let td = params.text_document;
        let doc = Document::new(&td.text, td.version);
        self.0.docs.insert(td.uri.as_str().to_string(), doc);
        self.publish_now(td.uri).await;
    }

    async fn did_change(&self, params: DidChangeTextDocumentParams) {
        let uri = params.text_document.uri;
        let version = params.text_document.version;
        if let Some(mut d) = self.0.docs.get_mut(uri.as_str()) {
            d.apply_changes(params.content_changes, version);
        } else {
            return;
        }
        self.publish_debounced(uri, version);
    }

    async fn did_close(&self, params: DidCloseTextDocumentParams) {
        self.0.docs.remove(params.text_document.uri.as_str());
        self.0.client.publish_diagnostics(params.text_document.uri, Vec::new(), None).await;
    }

    async fn did_change_watched_files(&self, _: DidChangeWatchedFilesParams) {
        self.invalidate_workspace().await;
    }

    async fn did_change_workspace_folders(&self, params: DidChangeWorkspaceFoldersParams) {
        if let Ok(mut r) = self.0.roots.write() {
            for f in &params.event.removed {
                if let Some(p) = f.uri.to_file_path() {
                    r.retain(|x| x != p.as_ref());
                }
            }
            for f in &params.event.added {
                if let Some(p) = f.uri.to_file_path() {
                    r.push(p.into_owned());
                }
            }
        }
        self.invalidate_workspace().await;
    }

    async fn document_symbol(&self, params: DocumentSymbolParams) -> Result<Option<DocumentSymbolResponse>> {
        let Some(a) = self.0.docs.get(params.text_document.uri.as_str()).map(|d| d.analysis.clone()) else {
            return Ok(None);
        };
        Ok(Some(DocumentSymbolResponse::Nested(features::symbols::compute(&a))))
    }

    async fn folding_range(&self, params: FoldingRangeParams) -> Result<Option<Vec<FoldingRange>>> {
        let Some(a) = self.0.docs.get(params.text_document.uri.as_str()).map(|d| d.analysis.clone()) else {
            return Ok(None);
        };
        Ok(Some(features::folding::compute(&a)))
    }

    async fn document_link(&self, params: DocumentLinkParams) -> Result<Option<Vec<DocumentLink>>> {
        let uri = params.text_document.uri;
        let ws = self.workspace(&uri).await;
        let Some(doc) = self.0.docs.get(uri.as_str()) else { return Ok(None) };
        Ok(Some(features::links::compute(&doc, &uri, &ws)))
    }

    async fn document_link_resolve(&self, mut link: DocumentLink) -> Result<DocumentLink> {
        if link.target.is_some() {
            return Ok(link);
        }
        let Some((uri, line)) = link.data.as_ref().and_then(features::links::resolve_data) else {
            return Ok(link);
        };
        let ws = self.workspace(&uri).await;
        if let Some(doc) = self.0.docs.get(uri.as_str()) {
            link.target = features::links::resolve_link(&doc, line, &ws);
        }
        Ok(link)
    }

    async fn goto_definition(&self, params: GotoDefinitionParams) -> Result<Option<GotoDefinitionResponse>> {
        let p = params.text_document_position_params;
        let ws = self.workspace(&p.text_document.uri).await;
        let Some(doc) = self.0.docs.get(p.text_document.uri.as_str()) else { return Ok(None) };
        Ok(features::definition::compute(&doc, p.position, &ws))
    }

    async fn hover(&self, params: HoverParams) -> Result<Option<Hover>> {
        let p = params.text_document_position_params;
        let Some(doc) = self.0.docs.get(p.text_document.uri.as_str()) else { return Ok(None) };
        Ok(features::hover::compute(&doc, p.position))
    }

    async fn document_highlight(&self, params: DocumentHighlightParams) -> Result<Option<Vec<DocumentHighlight>>> {
        let p = params.text_document_position_params;
        let Some(doc) = self.0.docs.get(p.text_document.uri.as_str()) else { return Ok(None) };
        Ok(Some(features::highlight::highlights(&doc, p.position)))
    }
}
