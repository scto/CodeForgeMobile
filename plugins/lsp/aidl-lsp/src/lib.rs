//! AIDL language server: fault-tolerant parser (logos + rowan), semantic Binder-IPC
//! checks with quick-fixes, workspace index and go-to-definition.

pub mod ast;
pub mod check;
pub mod diag;
pub mod document;
pub mod features;
pub mod index;
pub mod lexer;
pub mod line_index;
pub mod parser;
pub mod server;
pub mod syntax;

pub use parser::{Parse, parse};
