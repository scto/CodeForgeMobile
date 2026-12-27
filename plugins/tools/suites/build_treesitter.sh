#!/usr/bin/env bash
# Baut libtree-sitter-<sprache>.so für arm64-v8a, armeabi-v7a, x86_64 und x86 (Android API 24) samt Queries.
#
# Die Grammatik wird mit tree-sitter-cli für ABI-Version 14 neu erzeugt: die Tree-sitter-Laufzeit des Editors
# (android-tree-sitter 4.3) liest Grammatiken der Versionen 13–14.
#
# Aufruf: plugins/tools/suites/build_treesitter.sh <sprache> <git-url|ordner> <commit> <ausgabeordner> [unterordner]
#   <ordner>: eigene Grammatik (grammar.js) aus dem Repo; <commit> dient dann nur als Cache-Schlüssel
#   [unterordner]: Grammatik liegt in einem Unterordner (z. B. tree-sitter-typescript: typescript, tsx)
#   Ergebnis: <ausgabe>/native/<abi>/libtree-sitter-<sprache>.so, <ausgabe>/queries/*.scm, <ausgabe>/LICENSE
# Speicher: große Grammatiken (tree-sitter-sql) brauchen beim Erzeugen über 8 GB RAM (notfalls Swap anlegen).
# Braucht: git, node/npm, ein Android-NDK (ANDROID_NDK_HOME oder $ANDROID_HOME/ndk/<neueste>).
set -euo pipefail

LANG_ID=${1:?Sprache fehlt}
REPO_URL=${2:?Git-URL fehlt}
COMMIT=${3:?Commit fehlt}
OUT=$(realpath -m "${4:?Ausgabeordner fehlt}")
SUB=${5:-.}
CLI_VERSION=0.25.10
API=24

NDK=${ANDROID_NDK_HOME:-$(ls -d "${ANDROID_HOME:-/opt/android-sdk}"/ndk/* 2>/dev/null | sort -V | tail -n1)}
[ -d "$NDK" ] || { echo "Kein NDK gefunden (ANDROID_NDK_HOME setzen)" >&2; exit 1; }
TC=$(ls -d "$NDK"/toolchains/llvm/prebuilt/*/bin | head -n1)

WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
if [ -d "$REPO_URL" ]; then
  # Eigene Grammatik aus dem Repo (plugins/tools/suites/treesitter/<sprache>): grammar.js, queries/, LICENSE
  cp -r "$REPO_URL" "$WORK/src"
else
  git init -q "$WORK/src"
  git -C "$WORK/src" fetch -q --depth 1 "$REPO_URL" "$COMMIT"
  git -C "$WORK/src" -c advice.detachedHead=false checkout -q FETCH_HEAD
fi
(cd "$WORK" && npm init -y >/dev/null && npm i -s "tree-sitter-cli@$CLI_VERSION" >/dev/null)
G="$WORK/src/$SUB"
if [ -f "$G/src/grammar.json" ]; then
  (cd "$G" && "$WORK/node_modules/.bin/tree-sitter" generate --abi 14 src/grammar.json)
else
  (cd "$G" && "$WORK/node_modules/.bin/tree-sitter" generate --abi 14)
fi
grep -q "define LANGUAGE_VERSION 14" "$G/src/parser.c" || { echo "ABI-Version nicht 14" >&2; exit 1; }

SOURCES=("$G/src/parser.c")
[ -f "$G/src/scanner.c" ] && SOURCES+=("$G/src/scanner.c")
for pair in arm64-v8a:aarch64-linux-android armeabi-v7a:armv7a-linux-androideabi \
            x86_64:x86_64-linux-android x86:i686-linux-android; do
  abi=${pair%%:*}; triple=${pair#*:}
  mkdir -p "$OUT/native/$abi"
  "$TC/${triple}${API}-clang" -shared -fPIC -O2 -std=c11 -I"$G/src" "${SOURCES[@]}" \
    -Wl,-soname,"libtree-sitter-$LANG_ID.so" -Wl,-z,max-page-size=16384 \
    -o "$OUT/native/$abi/libtree-sitter-$LANG_ID.so"
  "$TC/llvm-strip" --strip-unneeded "$OUT/native/$abi/libtree-sitter-$LANG_ID.so"
done
mkdir -p "$OUT/queries"
# Queries in Unterordnern (z. B. tree-sitter-vue: queries/vue/) setzt build_suites.py über QUERY_PARTS zusammen.
if [ -d "$G/queries" ]; then cp "$G/queries/"*.scm "$OUT/queries/" 2>/dev/null || true; else cp "$WORK/src/queries/"*.scm "$OUT/queries/" 2>/dev/null || true; fi
cp "$(ls "$WORK"/src/LICENSE* | head -n1)" "$OUT/LICENSE"
echo "tree-sitter-$LANG_ID $COMMIT (ABI 14) → $OUT"
