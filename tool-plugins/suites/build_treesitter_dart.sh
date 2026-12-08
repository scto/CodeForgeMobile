#!/usr/bin/env bash
# Baut libtree-sitter-dart.so für arm64-v8a, armeabi-v7a, x86_64 und x86 (Android API 24) samt Queries.
#
# Die Grammatik (UserNobody14/tree-sitter-dart, MIT) wird mit tree-sitter-cli für ABI-Version 14 neu erzeugt: die
# Tree-sitter-Laufzeit des Editors (android-tree-sitter 4.3) liest Grammatiken der Versionen 13–14.
#
# Aufruf: tool-plugins/suites/build_treesitter_dart.sh <ausgabeordner>
#   Ergebnis: <ausgabe>/native/<abi>/libtree-sitter-dart.so, <ausgabe>/queries/highlights.scm, <ausgabe>/LICENSE
# Braucht: git, node/npm, ein Android-NDK (ANDROID_NDK_HOME oder $ANDROID_HOME/ndk/<neueste>).
set -euo pipefail

OUT=$(realpath -m "${1:?Ausgabeordner fehlt}")
REPO_URL=https://github.com/UserNobody14/tree-sitter-dart.git
COMMIT=0038280b774b65c1b89ba7fec50624d8baed9fe1
CLI_VERSION=0.25.10
API=24

NDK=${ANDROID_NDK_HOME:-$(ls -d "${ANDROID_HOME:-/opt/android-sdk}"/ndk/* 2>/dev/null | sort -V | tail -n1)}
[ -d "$NDK" ] || { echo "Kein NDK gefunden (ANDROID_NDK_HOME setzen)" >&2; exit 1; }
TC=$(ls -d "$NDK"/toolchains/llvm/prebuilt/*/bin | head -n1)

WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
git -c advice.detachedHead=false clone -q "$REPO_URL" "$WORK/src"
git -C "$WORK/src" checkout -q "$COMMIT"
(cd "$WORK" && npm init -y >/dev/null && npm i -s "tree-sitter-cli@$CLI_VERSION" >/dev/null)
(cd "$WORK/src" && "$WORK/node_modules/.bin/tree-sitter" generate --abi 14 src/grammar.json)
grep -q "define LANGUAGE_VERSION 14" "$WORK/src/src/parser.c" || { echo "ABI-Version nicht 14" >&2; exit 1; }

for pair in arm64-v8a:aarch64-linux-android armeabi-v7a:armv7a-linux-androideabi \
            x86_64:x86_64-linux-android x86:i686-linux-android; do
  abi=${pair%%:*}; triple=${pair#*:}
  mkdir -p "$OUT/native/$abi"
  "$TC/${triple}${API}-clang" -shared -fPIC -O2 -std=c11 -I"$WORK/src/src" \
    "$WORK/src/src/parser.c" "$WORK/src/src/scanner.c" \
    -Wl,-soname,libtree-sitter-dart.so -Wl,-z,max-page-size=16384 \
    -o "$OUT/native/$abi/libtree-sitter-dart.so"
  "$TC/llvm-strip" --strip-unneeded "$OUT/native/$abi/libtree-sitter-dart.so"
done
mkdir -p "$OUT/queries"
cp "$WORK/src/queries/highlights.scm" "$OUT/queries/highlights.scm"
cp "$WORK/src/LICENSE" "$OUT/LICENSE"
echo "tree-sitter-dart $COMMIT (ABI 14) → $OUT"
