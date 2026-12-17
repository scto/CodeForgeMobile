//! LSP glue. Thin by design: everything else is pure functions in the other modules.

use std::path::PathBuf;
use std::sync::Arc;
use std::time::Duration;

use dashmap::DashMap;
use tokio::sync::watch;
use tower_lsp_server::jsonrpc::Result;
use tower_lsp_server::ls_types::*;
use tower_lsp_server::{Client, LanguageServer};

use crate::ast::{ImportDecl, SourceFile, TypeRef};
use crate::check::Scope;
use crate::document::Document;
use crate::features;
use crate::index::WorkspaceIndex;
use crate::line_index::position_to_offset;
use crate::syntax::{SyntaxKind, TextSize};

pub struct Backend {
    client: Client,
    docs: Arc<DashMap<Uri, Document>>,
    index: Arc<WorkspaceIndex>,
    /// `true` once the initial workspace scan has finished.
    scanned: watch::Sender<bool>,
}

impl Backend {
    pub fn new(client: Client) -> Self {
        let (scanned, _) = watch::channel(false);
        Self { client, docs: Arc::new(DashMap::new()), index: Arc::new(WorkspaceIndex::new()), scanned }
    }

    async fn publish(&self, uri: Uri) {
        publish(&self.client, &self.docs, &self.index, uri).await;
    }

    async fn wait_for_scan(&self) {
        let mut rx = self.scanned.subscribe();
        let _ = tokio::time::timeout(Duration::from_secs(5), rx.wait_for(|done| *done)).await;
    }
}

async fn publish(client: &Client, docs: &DashMap<Uri, Document>, index: &WorkspaceIndex, uri: Uri) {
    // compute without holding the DashMap guard across `.await`
    let (diags, version) = match docs.get(&uri) {
        Some(doc) => (doc.diagnostics(index), Some(doc.version)),
        None => return,
    };
    client.publish_diagnostics(uri, diags, version).await;
}

fn roots(params: &InitializeParams) -> Vec<PathBuf> {
    let mut out: Vec<PathBuf> = params
        .workspace_folders
        .iter()
        .flatten()
        .filter_map(|f| f.uri.to_file_path().map(|p| p.into_owned()))
        .collect();
    #[allow(deprecated)]
    if out.is_empty()
        && let Some(root) = params.root_uri.as_ref().and_then(|u| u.to_file_path())
    {
        out.push(root.into_owned());
    }
    out
}

impl LanguageServer for Backend {
    async fn initialize(&self, params: InitializeParams) -> Result<InitializeResult> {
        let roots = roots(&params);
        let index = Arc::clone(&self.index);
        let docs = Arc::clone(&self.docs);
        let client = self.client.clone();
        let scanned = self.scanned.clone();
        tokio::spawn(async move {
            let idx = Arc::clone(&index);
            let res = tokio::task::spawn_blocking(move || roots.iter().map(|r| idx.scan_root(r)).sum::<usize>()).await;
            match res {
                Ok(n) => tracing::info!("workspace scan: {n} .aidl files, {} types", index.len()),
                Err(err) => tracing::error!("workspace scan failed: {err}"),
            }
            scanned.send_replace(true);
            // types may resolve now -> refresh diagnostics of open documents
            let uris: Vec<Uri> = docs.iter().map(|e| e.key().clone()).collect();
            for uri in uris {
                publish(&client, &docs, &index, uri).await;
            }
        });

        Ok(InitializeResult {
            capabilities: ServerCapabilities {
                text_document_sync: Some(TextDocumentSyncCapability::Options(TextDocumentSyncOptions {
                    open_close: Some(true),
                    change: Some(TextDocumentSyncKind::INCREMENTAL),
                    save: Some(TextDocumentSyncSaveOptions::Supported(true)),
                    ..Default::default()
                })),
                definition_provider: Some(OneOf::Left(true)),
                hover_provider: Some(HoverProviderCapability::Simple(true)),
                document_symbol_provider: Some(OneOf::Left(true)),
                folding_range_provider: Some(FoldingRangeProviderCapability::Simple(true)),
                document_formatting_provider: Some(OneOf::Left(true)),
                document_highlight_provider: Some(OneOf::Left(true)),
                references_provider: Some(OneOf::Left(true)),
                rename_provider: Some(OneOf::Right(RenameOptions {
                    prepare_provider: Some(true),
                    work_done_progress_options: WorkDoneProgressOptions::default(),
                })),
                completion_provider: Some(CompletionOptions {
                    trigger_characters: Some(vec![".".into(), "@".into(), "(".into(), " ".into()]),
                    ..Default::default()
                }),
                code_action_provider: Some(CodeActionProviderCapability::Options(CodeActionOptions {
                    code_action_kinds: Some(vec![CodeActionKind::QUICKFIX]),
                    resolve_provider: Some(false),
                    ..Default::default()
                })),
                ..Default::default()
            },
            server_info: Some(ServerInfo { name: "aidl-lsp".into(), version: Some(env!("CARGO_PKG_VERSION").into()) }),
            ..Default::default()
        })
    }

    async fn initialized(&self, _: InitializedParams) {
        tracing::info!("aidl-lsp initialized");
    }

    async fn shutdown(&self) -> Result<()> {
        Ok(())
    }

    async fn did_open(&self, p: DidOpenTextDocumentParams) {
        let uri = p.text_document.uri;
        self.index.mark_open(&uri, &p.text_document.text);
        self.docs.insert(uri.clone(), Document::new(&p.text_document.text, p.text_document.version));
        self.publish(uri).await;
    }

    async fn did_change(&self, p: DidChangeTextDocumentParams) {
        let uri = p.text_document.uri;
        let text = match self.docs.get_mut(&uri) {
            Some(mut doc) => {
                for change in p.content_changes {
                    doc.apply(change);
                }
                doc.version = p.text_document.version;
                doc.reparse();
                doc.text().to_string()
            }
            None => return,
        }; // guard dropped here
        self.index.mark_open(&uri, &text);
        self.publish(uri).await;
    }

    async fn did_save(&self, p: DidSaveTextDocumentParams) {
        self.publish(p.text_document.uri).await;
    }

    async fn did_close(&self, p: DidCloseTextDocumentParams) {
        let uri = p.text_document.uri;
        self.docs.remove(&uri);
        self.index.mark_closed(&uri);
        self.client.publish_diagnostics(uri, vec![], None).await;
    }

    async fn code_action(&self, params: CodeActionParams) -> Result<Option<CodeActionResponse>> {
        if let Some(only) = &params.context.only
            && !only.iter().any(|k| k.as_str() == "quickfix" || CodeActionKind::QUICKFIX.as_str().starts_with(k.as_str()))
        {
            return Ok(None);
        }
        let uri = params.text_document.uri;
        let actions = match self.docs.get(&uri) {
            Some(doc) => doc.code_actions(&uri, self.index.as_ref(), params.range, &params.context.diagnostics),
            None => return Ok(None),
        };
        Ok(Some(actions.into_iter().map(CodeActionOrCommand::CodeAction).collect()))
    }

    async fn hover(&self, params: HoverParams) -> Result<Option<Hover>> {
        let pos = params.text_document_position_params;
        let index = self.index.as_ref();
        Ok(self
            .with_doc(&pos.text_document.uri, |doc| {
                let offset = position_to_offset(&doc.rope, pos.position);
                features::hover(&doc.parse().syntax(), &doc.rope, offset, index)
            })
            .flatten())
    }

    async fn document_symbol(&self, params: DocumentSymbolParams) -> Result<Option<DocumentSymbolResponse>> {
        Ok(self.with_doc(&params.text_document.uri, |doc| {
            DocumentSymbolResponse::Nested(features::document_symbols(&doc.parse().syntax(), &doc.rope))
        }))
    }

    async fn folding_range(&self, params: FoldingRangeParams) -> Result<Option<Vec<FoldingRange>>> {
        Ok(self.with_doc(&params.text_document.uri, |doc| features::folding_ranges(&doc.parse().syntax(), &doc.rope)))
    }

    async fn completion(&self, params: CompletionParams) -> Result<Option<CompletionResponse>> {
        let pos = params.text_document_position;
        let types = self.index.types();
        Ok(self.with_doc(&pos.text_document.uri, |doc| {
            let offset = position_to_offset(&doc.rope, pos.position);
            CompletionResponse::Array(features::completion(&doc.parse().syntax(), &doc.rope, offset, &types))
        }))
    }

    async fn formatting(&self, params: DocumentFormattingParams) -> Result<Option<Vec<TextEdit>>> {
        let indent = if params.options.insert_spaces {
            " ".repeat(params.options.tab_size.clamp(1, 8) as usize)
        } else {
            "\t".to_string()
        };
        Ok(self
            .with_doc(&params.text_document.uri, |doc| {
                if !doc.parse().errors.is_empty() {
                    return None; // never reformat a broken file
                }
                let formatted = features::format(&doc.parse().syntax(), doc.text(), &indent);
                if formatted == doc.text() {
                    return Some(vec![]);
                }
                let end = crate::line_index::offset_to_position(&doc.rope, TextSize::from(doc.text().len() as u32));
                Some(vec![TextEdit { range: Range::new(Position::new(0, 0), end), new_text: formatted }])
            })
            .flatten())
    }

    async fn document_highlight(&self, params: DocumentHighlightParams) -> Result<Option<Vec<DocumentHighlight>>> {
        let pos = params.text_document_position_params;
        Ok(self.with_doc(&pos.text_document.uri, |doc| {
            features::highlights(&doc.parse().syntax(), &doc.rope, position_to_offset(&doc.rope, pos.position))
        }))
    }

    async fn references(&self, params: ReferenceParams) -> Result<Option<Vec<Location>>> {
        let pos = params.text_document_position;
        let name = self.with_doc(&pos.text_document.uri, |doc| {
            features::same_ident_ranges(&doc.parse().syntax(), position_to_offset(&doc.rope, pos.position))
                .map(|(n, _)| n)
        });
        let Some(Some(name)) = name else { return Ok(None) };
        let mut out = Vec::new();
        for entry in self.docs.iter() {
            let doc = entry.value();
            let root = doc.parse().syntax();
            for tok in root.descendants_with_tokens().filter_map(|e| e.into_token()) {
                if tok.kind() == SyntaxKind::IDENT && tok.text() == name {
                    out.push(Location {
                        uri: entry.key().clone(),
                        range: crate::line_index::range_to_lsp(&doc.rope, tok.text_range()),
                    });
                }
            }
        }
        Ok(Some(out))
    }

    async fn prepare_rename(&self, params: TextDocumentPositionParams) -> Result<Option<PrepareRenameResponse>> {
        Ok(self
            .with_doc(&params.text_document.uri, |doc| {
                let offset = position_to_offset(&doc.rope, params.position);
                features::rename_target(&doc.parse().syntax(), offset)
                    .map(|(_, r)| PrepareRenameResponse::Range(crate::line_index::range_to_lsp(&doc.rope, r)))
            })
            .flatten())
    }

    /// Renames a user-defined name in all open documents and all indexed `.aidl` files (read from disk when closed).
    async fn rename(&self, params: RenameParams) -> Result<Option<WorkspaceEdit>> {
        let pos = params.text_document_position;
        if !features::is_valid_identifier(&params.new_name) {
            return Err(tower_lsp_server::jsonrpc::Error::invalid_params(format!(
                "'{}' ist kein gültiger AIDL-Name",
                params.new_name
            )));
        }
        let name = self
            .with_doc(&pos.text_document.uri, |doc| {
                features::rename_target(&doc.parse().syntax(), position_to_offset(&doc.rope, pos.position)).map(|(n, _)| n)
            })
            .flatten();
        let Some(name) = name else { return Ok(None) };
        let mut uris: Vec<Uri> = self.docs.iter().map(|e| e.key().clone()).collect();
        for uri in self.index.uris() {
            if !uris.contains(&uri) {
                uris.push(uri);
            }
        }
        let mut changes = std::collections::HashMap::new();
        for uri in uris {
            let edits = match self.docs.get(&uri) {
                Some(doc) => rename_edits(&doc.rope, &doc.parse().syntax(), &name, &params.new_name),
                None => {
                    let Some(path) = uri.to_file_path() else { continue };
                    let Ok(text) = tokio::fs::read_to_string(&path).await else { continue };
                    let doc = crate::document::Document::new(&text, 0);
                    rename_edits(&doc.rope, &doc.parse().syntax(), &name, &params.new_name)
                }
            };
            if !edits.is_empty() {
                changes.insert(uri, edits);
            }
        }
        Ok(Some(WorkspaceEdit { changes: Some(changes), ..Default::default() }))
    }

    async fn goto_definition(&self, params: GotoDefinitionParams) -> Result<Option<GotoDefinitionResponse>> {
        let pos = params.text_document_position_params;
        let qualified = match self.docs.get(&pos.text_document.uri) {
            Some(doc) => {
                let offset = position_to_offset(&doc.rope, pos.position);
                qualified_name_at(doc.parse().syntax(), offset, self.index.as_ref())
            }
            None => None,
        };
        let Some(qualified) = qualified else { return Ok(None) };
        let mut entry = self.index.get(&qualified);
        if entry.is_none() {
            self.wait_for_scan().await;
            entry = self.index.get(&qualified);
        }
        Ok(entry.map(|e| GotoDefinitionResponse::Scalar(Location { uri: e.uri, range: e.range })))
    }
}

impl Backend {
    fn with_doc<T>(&self, uri: &Uri, f: impl FnOnce(&Document) -> T) -> Option<T> {
        self.docs.get(uri).map(|d| f(&d))
    }
}

/// Qualified name of the type referenced at `offset` (import or type usage).
pub fn qualified_name_at(
    root: crate::syntax::SyntaxNode,
    offset: TextSize,
    lookup: &dyn crate::check::TypeLookup,
) -> Option<String> {
    let tok = root
        .token_at_offset(offset)
        .max_by_key(|t| matches!(t.kind(), SyntaxKind::IDENT | SyntaxKind::DOT) as u8)?;
    for node in tok.parent_ancestors() {
        if let Some(imp) = ImportDecl::cast(node.clone()) {
            return imp.name();
        }
        if let Some(ty) = TypeRef::cast(node.clone()) {
            let file = SourceFile::cast(root.clone())?;
            let scope = Scope::new(&file, lookup);
            let name = ty.base_name();
            return scope.qualify(&name).map(|(q, _)| q).or(Some(name));
        }
    }
    None
}

fn rename_edits(rope: &ropey::Rope, root: &crate::syntax::SyntaxNode, name: &str, new_name: &str) -> Vec<TextEdit> {
    features::ident_ranges(root, name)
        .into_iter()
        .map(|r| TextEdit { range: crate::line_index::range_to_lsp(rope, r), new_text: new_name.to_string() })
        .collect()
}
