#!/usr/bin/env bash
# Baut die eigenen Sprachserver aus lsp-servers/<name>-lsp (Rust) für Android arm64-v8a, armeabi-v7a und x86_64
# (API 24, Bionic) – für die Suiten AIDL, Properties, Log und Smali (Plugin enthält die Programme).
#
# Aufruf: tool-plugins/suites/build_rust_lsp.sh <name> <ausgabeordner>     z. B. aidl /tmp/out
#   Ergebnis: <ausgabe>/<abi>/<name>-lsp
# Braucht: Rust (rustup) und ein Android-NDK.
set -euo pipefail

NAME=${1:?Name fehlt (aidl, properties, log, smali)}
OUT=$(realpath -m "${2:?Ausgabeordner fehlt}")
API=24
SRC=$(cd "$(dirname "$0")/../../lsp-servers/$NAME-lsp" && pwd)

NDK=${ANDROID_NDK_HOME:-$(ls -d "${ANDROID_HOME:-/opt/android-sdk}"/ndk/* 2>/dev/null | sort -V | tail -n1)}
[ -d "$NDK" ] || { echo "Kein NDK gefunden (ANDROID_NDK_HOME setzen)" >&2; exit 1; }
TC=$(ls -d "$NDK"/toolchains/llvm/prebuilt/*/bin | head -n1)
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android >/dev/null

export CARGO_TARGET_DIR=${CARGO_TARGET_DIR:-$OUT/.target}
export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER=$TC/aarch64-linux-android$API-clang
export CC_aarch64_linux_android=$TC/aarch64-linux-android$API-clang AR_aarch64_linux_android=$TC/llvm-ar
export CARGO_TARGET_ARMV7_LINUX_ANDROIDEABI_LINKER=$TC/armv7a-linux-androideabi$API-clang
export CC_armv7_linux_androideabi=$TC/armv7a-linux-androideabi$API-clang AR_armv7_linux_androideabi=$TC/llvm-ar
export CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER=$TC/x86_64-linux-android$API-clang
export CC_x86_64_linux_android=$TC/x86_64-linux-android$API-clang AR_x86_64_linux_android=$TC/llvm-ar
export CARGO_PROFILE_RELEASE_LTO=thin CARGO_PROFILE_RELEASE_STRIP=true CARGO_PROFILE_RELEASE_CODEGEN_UNITS=4
# 16-KB-Seiten (Android 15+).
export RUSTFLAGS="-C link-arg=-Wl,-z,max-page-size=16384"
cd "$SRC"
for pair in arm64-v8a:aarch64-linux-android armeabi-v7a:armv7-linux-androideabi x86_64:x86_64-linux-android; do
  abi=${pair%%:*}; target=${pair#*:}
  cargo build --release --locked --target "$target" --bin "$NAME-lsp"
  mkdir -p "$OUT/$abi"
  cp "$CARGO_TARGET_DIR/$target/release/$NAME-lsp" "$OUT/$abi/"
done
echo "Fertig: $OUT"
