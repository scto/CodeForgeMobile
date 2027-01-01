#!/usr/bin/env bash
# Test für assemble_flat_repo.sh: baut Mini-Pakete, erzeugt ein signiertes flaches Repo und prüft es mit einem echten
# apt-get (eigene Konfiguration, file://-Quelle "deb [signed-by=…] file://… ./").
# Braucht: dpkg-deb, dpkg, apt-ftparchive, apt-get, gpg, python3
set -euo pipefail
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
T="$(mktemp -d)"; trap 'rm -rf "$T"' EXIT
fail() { echo "FAIL: $*" >&2; exit 1; }

mkdeb() { # name version arch ziel
  local d="$T/src/$1-$2-$3"
  mkdir -p "$d/DEBIAN" "$d/data/data/com.codeforge.app/files/usr/bin"
  printf 'Package: %s\nVersion: %s\nArchitecture: %s\nMaintainer: test\nInstalled-Size: 1\nDescription: %s test\n' \
    "$1" "$2" "$3" "$1" > "$d/DEBIAN/control"
  echo "#!/bin/sh" > "$d/data/data/com.codeforge.app/files/usr/bin/$1"
  mkdir -p "$4"; dpkg-deb --root-owner-group -Zgzip --build "$d" "$4/$1_$2_$3.deb" >/dev/null
}

# Bestand: lazygit 0.40 (wird ersetzt), tig 2.5 (bleibt); neu: lazygit 0.44, bat mit Epoche, scala (all), git (im Haupt-Repo)
mkdeb lazygit 0.40 aarch64 "$T/base"
mkdeb tig 2.5 aarch64 "$T/base"
mkdeb lazygit 0.44 aarch64 "$T/new"
mkdeb bat 1:0.24+1 arm "$T/new"
mkdeb scala 3.5.0 all "$T/new/sub"
mkdeb git 2.47 aarch64 "$T/new"
printf 'Package: git\nVersion: 2.47\n\nPackage: zip\nVersion: 3.0\n' > "$T/main-Packages"

# Test-Schlüssel
export GNUPGHOME="$T/keyhome"; mkdir -m 700 "$GNUPGHOME"
gpg --batch --pinentry-mode loopback --passphrase test --quick-gen-key "Test <t@example.org>" rsa2048 sign never 2>/dev/null
gpg --batch --pinentry-mode loopback --passphrase test --armor --export-secret-keys > "$T/key.asc"
gpg --export > "$T/pub.gpg"
unset GNUPGHOME

MAIN_PACKAGES="$T/main-Packages" GPG_KEY_FILE="$T/key.asc" CODEFORGE_GPG_PASSPHRASE=test \
  bash "$HERE/assemble_flat_repo.sh" extras "$T/new" "$T/base" "$T/out"

o="$T/out"
for f in Packages Packages.gz Release InRelease Release.gpg packages.json obsolete.txt; do
  [ -f "$o/$f" ] || fail "$f fehlt"
done
[ -f "$o/lazygit_0.44_aarch64.deb" ] || fail "neue lazygit-Version fehlt"
[ ! -e "$o/lazygit_0.40_aarch64.deb" ] || fail "alte lazygit-Version nicht entfernt"
[ -f "$o/tig_2.5_aarch64.deb" ] || fail "Bestand tig fehlt"
[ -f "$o/bat_1_0.24_1_arm.deb" ] || fail "Asset-Name mit Epoche/+ nicht bereinigt: $(ls "$o")"
[ -f "$o/scala_3.5.0_all.deb" ] || fail "scala (all) fehlt"
[ ! -e "$o/git_2.47_aarch64.deb" ] || fail "Paket des Haupt-Repos nicht ausgelassen"
grep -qx "lazygit_0.40_aarch64.deb" "$o/obsolete.txt" || fail "obsolete.txt ohne alte lazygit"
grep -q "^Filename: ./bat_1_0.24_1_arm.deb" "$o/Packages" || fail "Filename in Packages passt nicht zum Asset"
grep -q "^Architectures: aarch64 all arm" "$o/Release" || fail "Architectures im Release: $(grep Arch "$o/Release")"
python3 - "$o/packages.json" <<'PY' || fail "packages.json falsch"
import json, sys
items = json.load(open(sys.argv[1]))["items"]
a = [r[0] for r in items["aarch64"]]; b = [r[0] for r in items["arm"]]
assert a == ["lazygit", "scala", "tig"], a
assert b == ["bat", "scala"], b
PY

# Echter apt-Lauf gegen das flache Repo
A="$T/apt"; mkdir -p "$A/etc/sources.list.d" "$A/etc/preferences.d" "$A/state/lists/partial" "$A/cache/archives/partial" "$A/status"
: > "$A/status/status"
echo "deb [signed-by=$T/pub.gpg] file://$o ./" > "$A/etc/sources.list"
opts=(-o "Dir::Etc=$A/etc" -o "Dir::State=$A/state" -o "Dir::State::status=$A/status/status" -o "Dir::Cache=$A/cache"
      -o "APT::Architecture=aarch64" -o "APT::Architectures::=aarch64" -o "Debug::NoLocking=1" -o "APT::Sandbox::User=root" -o "Dir::Etc::trusted=/dev/null"
      -o "Dir::Etc::trustedparts=$A/etc/none")
apt-get "${opts[@]}" -q update > "$T/apt.log" 2>&1 || { cat "$T/apt.log"; fail "apt-get update"; }
grep -q "^[WE]:" "$T/apt.log" && { cat "$T/apt.log"; fail "apt-get update meldet Warnungen/Fehler"; }
apt-cache "${opts[@]}" policy lazygit | grep -q "Candidate: 0.44" || fail "apt kennt lazygit 0.44 nicht"
apt-cache "${opts[@]}" policy scala | grep -q "Candidate: 3.5.0" || fail "apt kennt scala (all) nicht"
echo "OK: flaches Repo signiert und von apt lesbar"
