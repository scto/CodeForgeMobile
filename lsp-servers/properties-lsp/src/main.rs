use properties_lsp::server::Backend;
use tower_lsp_server::{LspService, Server};

#[tokio::main]
async fn main() {
    // stdout gehört dem JSON-RPC-Stream – Logging ausschließlich auf stderr.
    tracing_subscriber::fmt()
        .with_writer(std::io::stderr)
        .with_ansi(false)
        .with_env_filter(tracing_subscriber::EnvFilter::from_default_env())
        .init();

    let (service, socket) = LspService::new(Backend::new);
    Server::new(tokio::io::stdin(), tokio::io::stdout(), socket)
        .serve(service)
        .await;
}
