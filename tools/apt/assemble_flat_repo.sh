#!/usr/bin/env bash
# =============================================================================
# Flaches APT-Repo (extras, extras2 …) als Assets eines GitHub-Releases zusammenbauen.
#
# Warum: Das Haupt-Repo (main) liegt auf GitHub Pages und ist durch dessen 1-GB-Limit fast voll. Weitere Repos liegen
# deshalb als „flaches“ APT-Repo (Debian-Format ohne dists/, Packages/Release im selben Ordner wie die .deb) an einem
# Release apt-<name>. Die Download-URL eines Assets ist flach (…/releases/download/<tag>/<datei>), apt folgt der
# Weiterleitung. Quelle in sources.list:
#   deb https://github.com/<owner>/<repo>/releases/download/apt-<name> ./
#
# Aufruf: assemble_flat_repo.sh <name> <neue-debs> <bestehende-assets> <ausgabe>
#   <neue-debs>          Verzeichnis mit neu gebauten .deb (rekursiv)
#   <bestehende-assets>  Verzeichnis mit den bisherigen .deb des Releases (darf leer sein oder fehlen)
#   <ausgabe>            wird neu angelegt: .deb, Packages(.gz), Release, InRelease, Release.gpg, packages.json,
#                        obsolete.txt (Assets, die am Release gelöscht werden können)
# Umgebung (optional):
#   MAIN_PACKAGES               Packages-Dateien des Haupt-Repos (Leerzeichen-getrennt): Pakete, die es dort schon
#                               gibt, kommen nicht ins flache Repo (beim Bau mitgebaute Abhängigkeiten).
#   GPG_KEY_FILE                privater Schlüssel (Standard .gpg/private/codeforge.gpg); ohne Schlüssel bleibt das
#                               Repo unsigniert (nur für Tests, ALLOW_UNSIGNED=1).
#   CODEFORGE_GPG_PASSPHRASE    Passphrase des Schlüssels
# Braucht: dpkg-deb, dpkg, apt-ftparchive, gzip, gpg, python3
# =============================================================================
set -euo pipefail

die() { echo "FEHLER: $*" >&2; exit 1; }
[ $# -eq 4 ] || die "Aufruf: $0 <name> <neue-debs> <bestehende-assets> <ausgabe>"
NAME=$1 NEW=$2 BASE=$3 OUT=$4
[[ "$NAME" =~ ^[a-z][a-z0-9-]{0,30}$ ]] || die "Ungültiger Repo-Name '$NAME'"
[ "$NAME" != main ] || die "main ist das gh-pages-Repo, kein flaches Repo"
[ -d "$NEW" ] || die "Verzeichnis $NEW fehlt"
HERE="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"

rm -rf "$OUT"; mkdir -p "$OUT"
work="$(mktemp -d)"; trap 'rm -rf "$work"' EXIT

# Pakete des Haupt-Repos (nur Namen)
: > "$work/main-names"
for f in ${MAIN_PACKAGES:-}; do
  [ -f "$f" ] && awk -F': ' '$1=="Package" {print $2}' "$f" >> "$work/main-names"
done
sort -u -o "$work/main-names" "$work/main-names"

# Asset-taugliche Dateinamen: GitHub ersetzt Sonderzeichen in Asset-Namen; der Name in Packages (Filename) muss exakt
# dem Asset entsprechen. Deshalb nur [A-Za-z0-9._-]; Epoche ':' und '+', '~' werden zu '_'.
asset_name() { printf '%s_%s_%s.deb' "$1" "$2" "$3" | sed 's/[^A-Za-z0-9._-]/_/g'; }

# Bestand zuerst, dann neue Pakete (gleicher Name ersetzt den alten)
added=0 skipped_main=0
while IFS= read -r -d '' deb; do
  pkg="$(dpkg-deb -f "$deb" Package)"; ver="$(dpkg-deb -f "$deb" Version)"; arch="$(dpkg-deb -f "$deb" Architecture)"
  if grep -qxF "$pkg" "$work/main-names"; then
    skipped_main=$((skipped_main + 1)); continue
  fi
  cp -f "$deb" "$OUT/$(asset_name "$pkg" "$ver" "$arch")"
  added=$((added + 1))
done < <({ [ -d "$BASE" ] && find "$BASE" -name '*.deb' -print0; find "$NEW" -name '*.deb' -print0; })
echo "Übernommen: $added .deb · bereits im Haupt-Repo (ausgelassen): $skipped_main"

# Je Paket und Architektur nur die neueste Version behalten (Release-Assets sind nicht versioniert sortiert).
declare -A best=()
for deb in "$OUT"/*.deb; do
  [ -e "$deb" ] || continue
  key="$(dpkg-deb -f "$deb" Package)|$(dpkg-deb -f "$deb" Architecture)"
  ver="$(dpkg-deb -f "$deb" Version)"
  if [ -n "${best[$key]:-}" ]; then
    old="${best[$key]}"
    if dpkg --compare-versions "$ver" gt "$(dpkg-deb -f "$old" Version)"; then
      rm -f "$old"; best[$key]="$deb"
    else
      rm -f "$deb"
    fi
  else
    best[$key]="$deb"
  fi
done
count="$(find "$OUT" -maxdepth 1 -name '*.deb' | wc -l)"
[ "$count" -gt 0 ] || die "Keine Pakete für das Repo '$NAME'"

archs="$(for d in "$OUT"/*.deb; do dpkg-deb -f "$d" Architecture; done | sort -u | tr '\n' ' ' | sed 's/ $//')"
(
  cd "$OUT"
  apt-ftparchive packages . > Packages
  gzip -9nk Packages
  apt-ftparchive \
    -o "APT::FTPArchive::Release::Origin=CodeForge" \
    -o "APT::FTPArchive::Release::Label=CodeForge ${NAME}" \
    -o "APT::FTPArchive::Release::Suite=${NAME}" \
    -o "APT::FTPArchive::Release::Codename=${NAME}" \
    -o "APT::FTPArchive::Release::Architectures=${archs}" \
    -o "APT::FTPArchive::Release::Description=CodeForge package repository '${NAME}' (prefix com.codeforge.app)" \
    release . > "$work/Release"
  mv "$work/Release" Release
)

key="${GPG_KEY_FILE:-.gpg/private/codeforge.gpg}"
if [ -s "$key" ]; then
  export GNUPGHOME="$work/gnupg"; mkdir -m 700 "$GNUPGHOME"
  gp() { printf '%s\n' "${CODEFORGE_GPG_PASSPHRASE:-}" | gpg --batch --yes --pinentry-mode loopback --passphrase-fd 0 "$@"; }
  gp --import "$key" 2>/dev/null
  fpr="$(gpg --list-secret-keys --with-colons | awk -F: '/^fpr:/ {print $10; exit}')"
  [ -n "$fpr" ] || die "Kein Schlüssel in $key"
  gp --local-user "$fpr" --armor --detach-sign -o "$OUT/Release.gpg" "$OUT/Release"
  gp --local-user "$fpr" --clearsign -o "$OUT/InRelease" "$OUT/Release"
  gpg --verify "$OUT/InRelease" 2>&1 | grep -q "Good signature" || die "InRelease: keine gültige Signatur"
  echo "Signiert mit $fpr"
elif [ "${ALLOW_UNSIGNED:-0}" = 1 ]; then
  echo "WARNUNG: unsigniertes Repo (ALLOW_UNSIGNED=1)" >&2
else
  die "Privater Schlüssel $key fehlt (ALLOW_UNSIGNED=1 nur für Tests)"
fi

python3 -I "$HERE/apt_packages_json.py" "$OUT"

# Bisherige Assets, die nicht mehr gebraucht werden (ältere Versionen, nun im Haupt-Repo …)
: > "$OUT/obsolete.txt"
if [ -d "$BASE" ]; then
  find "$BASE" -maxdepth 1 -name '*.deb' -printf '%f\n' | sort | while read -r f; do
    [ -e "$OUT/$f" ] || echo "$f"
  done > "$OUT/obsolete.txt"
fi
echo "Repo '$NAME': $count Pakete ($archs) · veraltete Assets: $(wc -l < "$OUT/obsolete.txt")"
