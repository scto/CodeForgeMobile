//! Language Server für `.properties`-Dateien mit exakter `java.util.Properties`-Semantik und
//! dateispezifischen Profilen für `gradle.properties` und `local.properties`.

pub mod check;
pub mod decode;
pub mod document;
pub mod features;
pub mod issue;
pub mod lexer;
pub mod line_index;
pub mod parser;
pub mod profile;
pub mod schema;
pub mod server;
pub mod syntax;
