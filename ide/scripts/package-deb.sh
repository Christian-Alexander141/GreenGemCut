#!/usr/bin/env bash
# GreenGemCut – turns the Linux tar.gz of the GreenGemCut IDE into a .deb package (Linux Mint, Ubuntu, Debian).
#
# Usage: package-deb.sh <greengemcut-*.tar.gz> [output dir]
#
# The package installs the IDE to /opt/greengemcut, a start menu entry, icons, the MIME type of
# .grcode files and the command `greengemcut`. It is built without root rights (dpkg-deb --root-owner-group).
#
# GREENGEMCUT_DEB_MAINTAINER  value of the Maintainer field (default: "GreenGemCut-Projekt")
set -euo pipefail
source "$(dirname "$0")/common.sh"

tarball="${1:?Usage: package-deb.sh <greengemcut-*.tar.gz> [output dir]}"
out_dir="${2:-$(dirname "$tarball")}"
maintainer="${GREENGEMCUT_DEB_MAINTAINER:-GreenGemCut-Projekt}"

project_version="$(sed -n 's/^version *= *//p' "$repo_root/gradle.properties")"
platform_version="${ide_tag#idea/}"
# Debian versions sort "~" before everything, so 0.1.0~snapshot < 0.1.0.
deb_version="$(echo "$project_version" | tr '[:upper:]' '[:lower:]' | sed 's/-/~/g')+ij${platform_version}"

stage="$(mktemp -d)"
trap 'rm -rf "$stage"' EXIT
root="$stage/root"
mkdir -p "$root/opt" "$root/usr/bin" "$root/DEBIAN"

echo "==> Unpacking $(basename "$tarball")"
tar -xzf "$tarball" -C "$root/opt"
top="$(ls "$root/opt")"
if [[ "$top" != "greengemcut" ]]; then
  mv "$root/opt/$top" "$root/opt/greengemcut"
fi
app="$root/opt/greengemcut"

launcher=""
for candidate in bin/greengemcut bin/greengemcut.sh; do
  if [[ -x "$app/$candidate" ]]; then launcher="/opt/greengemcut/$candidate"; break; fi
done
if [[ -z "$launcher" ]]; then
  echo "No launcher bin/greengemcut(.sh) in $tarball" >&2
  exit 1
fi
ln -s "$launcher" "$root/usr/bin/greengemcut"

images="$repo_root/ide/product/build/images/linux"
resources="$repo_root/ide/product/resources"
install -Dm644 "$images/product_128.png" "$root/usr/share/icons/hicolor/128x128/apps/greengemcut.png"
install -Dm644 "$images/product_256.png" "$root/usr/share/icons/hicolor/256x256/apps/greengemcut.png"
install -Dm644 "$resources/greengemcut.svg" "$root/usr/share/icons/hicolor/scalable/apps/greengemcut.svg"
install -Dm644 "$repo_root/ide/linux/greengemcut.desktop" "$root/usr/share/applications/greengemcut.desktop"
install -Dm644 "$repo_root/ide/linux/greengemcut-mime.xml" "$root/usr/share/mime/packages/greengemcut.xml"
install -Dm644 "$repo_root/LICENSE" "$root/usr/share/doc/greengemcut/copyright"
install -Dm644 "$repo_root/NOTICE" "$root/usr/share/doc/greengemcut/NOTICE"
install -Dm644 "$repo_root/licenses/LGPL-2.1.txt" "$root/usr/share/doc/greengemcut/LGPL-2.1.txt"

# Debian expects files writable by root only; keep the executable bits of the launchers.
chmod -R u+rwX,go+rX,go-w "$root"

installed_size="$(du -sk --exclude=DEBIAN "$root" | cut -f1)"
cat > "$root/DEBIAN/control" <<CONTROL
Package: greengemcut
Version: $deb_version
Section: devel
Priority: optional
Architecture: amd64
Maintainer: $maintainer
Installed-Size: $installed_size
Depends: libc6 (>= 2.28), libfreetype6, libfontconfig1, libxrender1, libxtst6, libxi6
Homepage: https://github.com/Christian-Alexander141/GreenGemCut
Description: Entwicklungsumgebung für Edelstein-Schliffdesigns
 GreenGemCut ist eine quelloffene Entwicklungsumgebung für Facettenschliffe.
 Schliffe werden in der Sprache Greencode beschrieben; GreenGemCut prüft sie
 auf geometrische und materialbedingte Probleme und zeigt den Stein in 3D.
 Die IDE beruht auf der IntelliJ Platform ($platform_version).
CONTROL

deb="$out_dir/greengemcut_${deb_version}_amd64.deb"
echo "==> Building $deb"
dpkg-deb --root-owner-group -Zxz --build "$root" "$deb"
echo "$deb"
