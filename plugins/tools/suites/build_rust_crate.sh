#!/usr/bin/env bash
# Baut einen Sprachserver von crates.io (cargo install --locked) für Android arm64-v8a, armeabi-v7a und x86_64
# (API 24, Bionic) – für Plugins, die das Programm selbst mitbringen (typos-lsp, harper-ls, protols).
#
# Aufruf: plugins/tools/suites/build_rust_crate.sh <crate> <version> <binary> <ausgabeordner>
#   z. B.  build_rust_crate.sh typos-lsp 0.1.59 typos-lsp /tmp/out
#   Ergebnis: <ausgabe>/<abi>/<binary>
# Optional: CRATE_PATCHES="name=ordner …" ersetzt Abhängigkeiten von crates.io durch angepasste Kopien
#   (cargo --config patch.crates-io.<name>.path), z. B. waitpid-any für protols (patches/waitpid-any-0.3.0).
# Optional: CRATE_GIT="<url>#<commit>" baut aus einem Git-Repo statt von crates.io (<version> dient dann nur dem Cache).
# Braucht: Rust (rustup) und ein Android-NDK.
set -euo pipefail

CRATE=${1:?Crate fehlt}
VERSION=${2:?Version fehlt}
BIN=${3:?Programmname fehlt}
OUT=$(realpath -m "${4:?Ausgabeordner fehlt}")
API=24
ABIS=${ABIS:-arm64-v8a armeabi-v7a x86_64}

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
for abi in $ABIS; do
  case $abi in
    arm64-v8a) target=aarch64-linux-android ;;
    armeabi-v7a) target=armv7-linux-androideabi ;;
    x86_64) target=x86_64-linux-android ;;
    *) echo "Unbekannte ABI $abi" >&2; exit 1 ;;
  esac
  root="$OUT/.root-$abi"
  patch_args=()
  for p in ${CRATE_PATCHES:-}; do
    patch_args+=(--config "patch.crates-io.${p%%=*}.path=\"$(realpath "${p#*=}")\"")
  done
  if [ -n "${CRATE_GIT:-}" ]; then
    src_args=(--git "${CRATE_GIT%%#*}" --rev "${CRATE_GIT#*#}")
  else
    src_args=(--version "$VERSION")
  fi
  cargo install --locked --quiet "${patch_args[@]}" "${src_args[@]}" --target "$target" --root "$root" --bin "$BIN" "$CRATE"
  mkdir -p "$OUT/$abi"
  cp "$root/bin/$BIN" "$OUT/$abi/"
done
echo "Fertig: $OUT"
