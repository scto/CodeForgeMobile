#!/usr/bin/env bash
# Baut den Lua-5.4-Interpreter (lua, MIT-Lizenz) für Android arm64-v8a, armeabi-v7a und x86_64 (API 24).
# Das APT-Repo von CodeForge hat kein Paket lua54 – die Lua-Suite bringt den Interpreter deshalb selbst mit.
#
# Aufruf: plugins/tools/suites/build_lua.sh <ausgabeordner>
#   Ergebnis: <ausgabe>/<abi>/lua, <ausgabe>/LICENSE
# Braucht: git, ein Android-NDK.
set -euo pipefail

OUT=$(realpath -m "${1:?Ausgabeordner fehlt}")
REPO_URL=https://github.com/lua/lua.git
COMMIT=1ab3208a1fceb12fca8f24ba57d6e13c5bff15e3   # Tag v5.4.7
API=24

NDK=${ANDROID_NDK_HOME:-$(ls -d "${ANDROID_HOME:-/opt/android-sdk}"/ndk/* 2>/dev/null | sort -V | tail -n1)}
[ -d "$NDK" ] || { echo "Kein NDK gefunden (ANDROID_NDK_HOME setzen)" >&2; exit 1; }
TC=$(ls -d "$NDK"/toolchains/llvm/prebuilt/*/bin | head -n1)

WORK=$(mktemp -d)
trap 'rm -rf "$WORK"' EXIT
git init -q "$WORK/src"
git -C "$WORK/src" fetch -q --depth 1 "$REPO_URL" "$COMMIT"
git -C "$WORK/src" -c advice.detachedHead=false checkout -q FETCH_HEAD
S="$WORK/src"
# Quellen des Interpreters: alles außer luac.c und dem Test-Harness ltests.c
SOURCES=()
for f in "$S"/l*.c; do
  case "$(basename "$f")" in luac.c|ltests.c|onelua.c) ;; *) SOURCES+=("$f") ;; esac
done
for pair in arm64-v8a:aarch64-linux-android armeabi-v7a:armv7a-linux-androideabi x86_64:x86_64-linux-android; do
  abi=${pair%%:*}; triple=${pair#*:}
  mkdir -p "$OUT/$abi"
  "$TC/${triple}${API}-clang" -O2 -std=gnu99 -DLUA_COMPAT_5_3 -DLUA_USE_LINUX -I"$S" "${SOURCES[@]}" \
    -Wl,-E -Wl,-z,max-page-size=16384 -lm -ldl -o "$OUT/$abi/lua"
  "$TC/llvm-strip" --strip-unneeded "$OUT/$abi/lua"
done
# Lizenz steht in lua.h (MIT)
sed -n '/^\* Copyright (C) 1994/,/SOFTWARE\./p' "$S/lua.h" | sed 's/^\* \{0,1\}//' > "$OUT/LICENSE"
[ -s "$OUT/LICENSE" ] || { echo "Lizenztext nicht gefunden" >&2; exit 1; }
echo "lua 5.4.7 → $OUT"
