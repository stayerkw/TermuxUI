#!/usr/bin/env bash
# Downloads the Android (bionic, aarch64) build of PRoot and libtalloc from the
# official Termux package repository, verifies their SHA-256 from the signed
# repository index, and places them in jniLibs so Android installs them as
# executable native files:
#   libproot.so         <- proot            (GPL-2.0, https://github.com/termux/proot)
#   libproot-loader.so  <- proot loader
#   libtalloc.so        <- libtalloc.so.2   (LGPL-3.0, https://talloc.samba.org)
# Usage: scripts/fetch-proot.sh [output-dir]
set -euo pipefail

OUT="${1:-app/src/main/jniLibs/arm64-v8a}"
MIRRORS=(
  "https://packages-cf.termux.dev/apt/termux-main"
  "https://packages.termux.dev/apt/termux-main"
  "https://grimler.se/termux/termux-main"
)
WORK="$(mktemp -d)"
trap 'rm -rf "$WORK"' EXIT

MIRROR=""
for m in "${MIRRORS[@]}"; do
  if curl -fsSL --retry 3 "$m/dists/stable/main/binary-aarch64/Packages" -o "$WORK/Packages"; then
    MIRROR="$m"; break
  fi
done
[ -n "$MIRROR" ] || { echo "No Termux mirror reachable" >&2; exit 1; }
echo "Mirror: $MIRROR"

field() { # field <package> <Field>
  awk -v p="$1" -v f="$2:" '$1=="Package:"{cur=$2} cur==p && $1==f {print $2; exit}' "$WORK/Packages"
}

mkdir -p "$WORK/x"
for pkg in proot libtalloc; do
  file="$(field "$pkg" Filename)"; sha="$(field "$pkg" SHA256)"; ver="$(field "$pkg" Version)"
  [ -n "$file" ] && [ -n "$sha" ] || { echo "Package $pkg not found" >&2; exit 1; }
  echo "$pkg $ver"
  curl -fsSL --retry 3 "$MIRROR/$file" -o "$WORK/$pkg.deb"
  echo "$sha  $WORK/$pkg.deb" | sha256sum -c -
  dpkg-deb -x "$WORK/$pkg.deb" "$WORK/x"
  echo "$pkg $ver $sha" >> "$WORK/versions.txt"
done

P="$WORK/x/data/data/com.termux/files/usr"
mkdir -p "$OUT"
cp "$P/bin/proot" "$OUT/libproot.so"
cp "$P/libexec/proot/loader" "$OUT/libproot-loader.so"
cp -L "$P/lib/libtalloc.so.2" "$OUT/libtalloc.so"
chmod 755 "$OUT"/lib*.so
mkdir -p app/src/main/assets && cp "$WORK/versions.txt" app/src/main/assets/proot-versions.txt
file "$OUT"/lib*.so
echo "Needed libraries of proot:"
readelf -d "$OUT/libproot.so" | grep NEEDED
