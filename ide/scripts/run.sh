#!/usr/bin/env bash
# GreenGemCut – starts the GreenGemCut IDE that ide/scripts/build.sh built last, without installing it.
#
# Usage: run.sh [file or folder to open …]
#
# The newest Linux archive in <intellij-community>/out/greengemcut/artifacts is unpacked once to
# $GREENGEMCUT_IDE_WORK/run/<archive name>/greengemcut and started from there. Settings and caches are the
# same as those of an installed GreenGemCut (~/.config/GreenGemCut-Projekt/…).
#
# Not to be confused with `./gradlew :intellij-plugin:runIde`: that is the developer sandbox, an IntelliJ IDEA
# Ultimate with the plugin loaded into it (IntelliJ logo, Java, Ultimate hints). The GreenGemCut IDE itself
# only comes from build.sh.
set -euo pipefail
source "$(dirname "$0")/common.sh"

artifacts="$community/out/greengemcut/artifacts"
tarball="$(ls -t "$artifacts"/greengemcut-*.tar.gz 2>/dev/null | head -1 || true)"
if [[ -z "$tarball" ]]; then
  echo "No built GreenGemCut IDE in $artifacts – run ide/scripts/build.sh first." >&2
  exit 1
fi

name="$(basename "$tarball" .tar.gz)"
run_dir="$work_dir/run/$name"
app="$run_dir/greengemcut"
# Unpack again if the archive is newer than the unpacked copy (same name after a new build).
if [[ ! -d "$app" || "$tarball" -nt "$run_dir/.unpacked" ]]; then
  echo "==> Unpacking $(basename "$tarball") to $run_dir"
  rm -rf "$run_dir"
  mkdir -p "$run_dir"
  tar -xzf "$tarball" -C "$run_dir"
  top="$(ls "$run_dir")"
  if [[ "$top" != "greengemcut" ]]; then
    mv "$run_dir/$top" "$app"
  fi
  touch "$run_dir/.unpacked"
fi

for launcher in bin/greengemcut bin/greengemcut.sh; do
  if [[ -x "$app/$launcher" ]]; then
    echo "==> Starting $app/$launcher"
    exec "$app/$launcher" "$@"
  fi
done
echo "No launcher bin/greengemcut(.sh) in $app" >&2
exit 1
