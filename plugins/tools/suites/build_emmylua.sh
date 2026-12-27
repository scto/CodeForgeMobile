#!/usr/bin/env bash
# Baut emmylua_ls (Sprachserver) und luafmt (Formatierer) aus EmmyLuaLs/emmylua-analyzer-rust (MIT) für Android
# arm64-v8a, armeabi-v7a und x86_64 (API 24, Bionic). Upstream veröffentlicht nur glibc-Builds, die unter Android nicht laufen.
#
# Aufruf: plugins/tools/suites/build_emmylua.sh <ausgabeordner>
#   Ergebnis: <ausgabe>/<abi>/emmylua_ls, <ausgabe>/<abi>/luafmt, <ausgabe>/LICENSE
# Braucht: git, Rust (rustup), ein Android-NDK.
set -euo pipefail

OUT=$(realpath -m "${1:?Ausgabeordner fehlt}")
REPO_URL=https://github.com/EmmyLuaLs/emmylua-analyzer-rust.git
COMMIT=6f8b4246634aa24c140bd7abb78f0a3083d67e73   # Tag 0.25.1
API=24

NDK=${ANDROID_NDK_HOME:-$(ls -d "${ANDROID_HOME:-/opt/android-sdk}"/ndk/* 2>/dev/null | sort -V | tail -n1)}
[ -d "$NDK" ] || { echo "Kein NDK gefunden (ANDROID_NDK_HOME setzen)" >&2; exit 1; }
TC=$(ls -d "$NDK"/toolchains/llvm/prebuilt/*/bin | head -n1)
rustup target add aarch64-linux-android armv7-linux-androideabi x86_64-linux-android >/dev/null

WORK=${EMMYLUA_WORK:-$(mktemp -d)}
if [ ! -d "$WORK/src/.git" ]; then
  git init -q "$WORK/src"
  git -C "$WORK/src" fetch -q --depth 1 "$REPO_URL" "$COMMIT"
  git -C "$WORK/src" -c advice.detachedHead=false checkout -q FETCH_HEAD
fi
cd "$WORK/src"
export CARGO_TARGET_AARCH64_LINUX_ANDROID_LINKER=$TC/aarch64-linux-android$API-clang
export CC_aarch64_linux_android=$TC/aarch64-linux-android$API-clang AR_aarch64_linux_android=$TC/llvm-ar
export CARGO_TARGET_ARMV7_LINUX_ANDROIDEABI_LINKER=$TC/armv7a-linux-androideabi$API-clang
export CC_armv7_linux_androideabi=$TC/armv7a-linux-androideabi$API-clang AR_armv7_linux_androideabi=$TC/llvm-ar
export CARGO_TARGET_X86_64_LINUX_ANDROID_LINKER=$TC/x86_64-linux-android$API-clang
export CC_x86_64_linux_android=$TC/x86_64-linux-android$API-clang AR_x86_64_linux_android=$TC/llvm-ar
export CARGO_PROFILE_RELEASE_LTO=thin CARGO_PROFILE_RELEASE_STRIP=true CARGO_PROFILE_RELEASE_CODEGEN_UNITS=4
export RUSTFLAGS="-C link-arg=-Wl,-z,max-page-size=16384"
for pair in arm64-v8a:aarch64-linux-android armeabi-v7a:armv7-linux-androideabi x86_64:x86_64-linux-android; do
  abi=${pair%%:*}; target=${pair#*:}
  cargo build --release --locked --target "$target" -p emmylua_ls -p emmylua_formatter \
    --features emmylua_ls/cli,emmylua_formatter/cli
  mkdir -p "$OUT/$abi"
  cp "target/$target/release/emmylua_ls" "target/$target/release/luafmt" "$OUT/$abi/"
done
cp LICENSE "$OUT/LICENSE"
echo "emmylua $COMMIT → $OUT"
