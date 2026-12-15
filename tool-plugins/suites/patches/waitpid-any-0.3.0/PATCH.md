# waitpid-any 0.3.0 für Android

Kopie von waitpid-any 0.3.0 (crates.io, MIT OR Apache-2.0, https://github.com/oxalica/waitpid-any) mit einer Ergänzung:
`src/android.rs` (neu) und ein `#[cfg(target_os = "android")]`-Zweig in `src/lib.rs`. rustix bietet `pidfd_open` unter
Android nicht an; die Ersatz-Umsetzung fragt `/proc/<pid>` ab. Ohne sie baut protols (über async-lsp, „client-monitor“)
nicht für Android. Eingebunden von `build_rust_crate.sh` über `CRATE_PATCHES`.
