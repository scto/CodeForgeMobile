//! `LanguageServer`-Implementierung – dünn, delegiert an `document`, `check` und `features`.

use dashmap::DashMap;
use tower_lsp_server::jsonrpc::Result;
use tower_lsp_server::ls_types::*;
use tower_lsp_server::{Client, LanguageServer};

use crate::document::Document;
use crate::features::completion::{self, CandidateKind};
use crate::features::code_action;
use crate::features::outline;
use crate::line_index;
use crate::profile::{Context, Profile, detect_agp_major, uri_to_path};

pub struct Backend {
    client: Client,
    docs: DashMap<Uri, Document>,
}

impl Backend {
    pub fn new(client: Client) -> Self {
        Self { client, docs: DashMap::new() }
    }

    async fn publish(&self, uri: Uri) {
        // Guard endet vor dem `.await`.
        let (diags, version) = match self.docs.get(&uri) {
            Some(doc) => (doc.diagnostics(&uri), Some(doc.version)),
            None => return,
        };
        self.client.publish_diagnostics(uri, diags, version).await;
    }
}

impl LanguageServer for Backend {
    async fn initialize(&self, _: InitializeParams) -> Result<InitializeResult> {
        Ok(InitializeResult {
            capabilities: ServerCapabilities {
                position_encoding: Some(PositionEncodingKind::UTF16),
                text_document_sync: Some(TextDocumentSyncCapability::Kind(TextDocumentSyncKind::INCREMENTAL)),
                completion_provider: Some(CompletionOptions {
                    trigger_characters: Some(vec![".".into(), "=".into(), ":".into()]),
                    ..Default::default()
                }),
                hover_provider: Some(HoverProviderCapability::Simple(true)),
                document_symbol_provider: Some(OneOf::Left(true)),
                folding_range_provider: Some(FoldingRangeProviderCapability::Simple(true)),
                document_formatting_provider: Some(OneOf::Left(true)),
                code_action_provider: Some(CodeActionProviderCapability::Options(CodeActionOptions {
                    code_action_kinds: Some(vec![CodeActionKind::QUICKFIX]),
                    ..Default::default()
                })),
                ..Default::default()
            },
            server_info: Some(ServerInfo {
                name: "properties-lsp".into(),
                version: Some(env!("CARGO_PKG_VERSION").into()),
            }),
            ..Default::default()
        })
    }

    async fn initialized(&self, _: InitializedParams) {
        tracing::info!("properties-lsp initialisiert");
    }

    async fn shutdown(&self) -> Result<()> {
        Ok(())
    }

    async fn did_open(&self, params: DidOpenTextDocumentParams) {
        let doc = params.text_document;
        let profile = Profile::from_uri(doc.uri.as_str());
        let agp_major = match profile {
            Profile::Gradle => uri_to_path(doc.uri.as_str()).as_deref().and_then(detect_agp_major),
            _ => None,
        };
        let document = Document::new(&doc.text, doc.version, profile, Context { agp_major });
        self.docs.insert(doc.uri.clone(), document);
        self.publish(doc.uri).await;
    }

    async fn did_change(&self, params: DidChangeTextDocumentParams) {
        let uri = params.text_document.uri;
        {
            let Some(mut doc) = self.docs.get_mut(&uri) else { return };
            doc.apply_changes(params.text_document.version, params.content_changes);
        }
        self.publish(uri).await;
    }

    async fn did_close(&self, params: DidCloseTextDocumentParams) {
        let uri = params.text_document.uri;
        self.docs.remove(&uri);
        self.client.publish_diagnostics(uri, Vec::new(), None).await;
    }

    async fn completion(&self, params: CompletionParams) -> Result<Option<CompletionResponse>> {
        let pos = params.text_document_position;
        let Some(doc) = self.docs.get(&pos.text_document.uri) else { return Ok(None) };
        let offset = line_index::byte_offset(&doc.rope, pos.position);
        let items: Vec<CompletionItem> = completion::complete(&doc.text, &doc.parse, doc.profile, offset)
            .into_iter()
            .map(|c| CompletionItem {
                label: c.label.clone(),
                kind: Some(match c.kind {
                    CandidateKind::Key => CompletionItemKind::PROPERTY,
                    CandidateKind::Value => CompletionItemKind::VALUE,
                }),
                detail: c.detail,
                documentation: c.documentation.map(|value| {
                    Documentation::MarkupContent(MarkupContent { kind: MarkupKind::Markdown, value })
                }),
                tags: c.deprecated.then(|| vec![CompletionItemTag::DEPRECATED]),
                sort_text: Some(c.sort_text),
                filter_text: Some(c.label),
                text_edit: Some(CompletionTextEdit::Edit(TextEdit {
                    range: line_index::range(&doc.rope, &c.edit.range),
                    new_text: c.edit.new_text,
                })),
                ..Default::default()
            })
            .collect();
        Ok(Some(CompletionResponse::Array(items)))
    }

    async fn hover(&self, params: HoverParams) -> Result<Option<Hover>> {
        let pos = params.text_document_position_params;
        let Some(doc) = self.docs.get(&pos.text_document.uri) else { return Ok(None) };
        let offset = line_index::byte_offset(&doc.rope, pos.position);
        Ok(outline::hover(&doc.text, &doc.parse, doc.profile, offset).map(|(value, r)| Hover {
            contents: HoverContents::Markup(MarkupContent { kind: MarkupKind::Markdown, value }),
            range: Some(line_index::range(&doc.rope, &r)),
        }))
    }

    #[allow(deprecated)] // DocumentSymbol::deprecated ist ein Pflichtfeld
    async fn document_symbol(&self, params: DocumentSymbolParams) -> Result<Option<DocumentSymbolResponse>> {
        let Some(doc) = self.docs.get(&params.text_document.uri) else { return Ok(None) };
        fn conv(rope: &ropey::Rope, s: outline::Symbol) -> DocumentSymbol {
            let group = !s.children.is_empty();
            DocumentSymbol {
                name: s.name,
                detail: s.detail,
                kind: if group { SymbolKind::NAMESPACE } else { SymbolKind::PROPERTY },
                tags: None,
                deprecated: None,
                range: line_index::range(rope, &s.range),
                selection_range: line_index::range(rope, &s.selection),
                children: group.then(|| s.children.into_iter().map(|c| conv(rope, c)).collect()),
            }
        }
        let syms = outline::symbols(&doc.parse).into_iter().map(|s| conv(&doc.rope, s)).collect();
        Ok(Some(DocumentSymbolResponse::Nested(syms)))
    }

    async fn folding_range(&self, params: FoldingRangeParams) -> Result<Option<Vec<FoldingRange>>> {
        let Some(doc) = self.docs.get(&params.text_document.uri) else { return Ok(None) };
        let ranges = outline::folding(&doc.parse, |b| line_index::position(&doc.rope, b).line)
            .into_iter()
            .map(|(s, e, comment)| FoldingRange {
                start_line: s,
                end_line: e,
                kind: comment.then_some(FoldingRangeKind::Comment),
                ..Default::default()
            })
            .collect();
        Ok(Some(ranges))
    }

    async fn formatting(&self, params: DocumentFormattingParams) -> Result<Option<Vec<TextEdit>>> {
        let Some(doc) = self.docs.get(&params.text_document.uri) else { return Ok(None) };
        let formatted = outline::format(&doc.text, &doc.parse);
        if formatted == doc.text {
            return Ok(Some(Vec::new()));
        }
        let end = line_index::position(&doc.rope, doc.text.len());
        Ok(Some(vec![TextEdit { range: Range::new(Position::new(0, 0), end), new_text: formatted }]))
    }

    async fn code_action(&self, params: CodeActionParams) -> Result<Option<CodeActionResponse>> {
        let uri = &params.text_document.uri;
        let Some(doc) = self.docs.get(uri) else { return Ok(None) };
        Ok(Some(code_action::code_actions(&doc, uri, &params)))
    }
}
