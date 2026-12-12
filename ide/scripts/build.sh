#!/usr/bin/env bash
# GreenGemCut – builds the GreenGemCut IDE: the plugin with Gradle, then the IDE with the IntelliJ build
# scripts (Linux tar.gz and Windows .exe installer), then the .deb package.
#
# Run ide/scripts/setup.sh first. Extra arguments are passed to the IntelliJ build as JVM options,
# e.g. -Dintellij.build.target.os=linux to build only for Linux.
set -euo pipefail
source "$(dirname "$0")/common.sh"

if [[ ! -f "$community/greengemcut/build/BUILD.bazel" ]]; then
  echo "Please run ide/scripts/setup.sh first." >&2
  exit 1
fi

echo "==> Building the GreenGemCut plugin and the language pack"
(cd "$repo_root" && ./gradlew --quiet :intellij-plugin:buildPlugin :intellij-plugin:languagePack)
plugin_zip="$(ls -t "$repo_root"/intellij-plugin/build/distributions/GreenGemCut-*.zip | head -1)"
plugin_stage="$work_dir/plugin"
rm -rf "$plugin_stage"
mkdir -p "$plugin_stage"
unzip -q "$plugin_zip" -d "$plugin_stage"
# Language pack plugin "GreenGemCut Deutsch" next to the main plugin; GreenGemCutProperties expects it there.
cp -r "$repo_root/intellij-plugin/build/languagePack/GreenGemCut-Deutsch" "$plugin_stage/"

echo "==> Building the GreenGemCut IDE (the first build takes hours)"
with_bazel_home "$community/greengemcut/installers.cmd" "-Dgreengemcut.plugin.dir=$plugin_stage/GreenGemCut" "$@"

artifacts="$community/out/greengemcut/artifacts"
if compgen -G "$artifacts/*.tar.gz" > /dev/null; then
  "$(dirname "$0")/package-deb.sh" "$(ls -t "$artifacts"/*.tar.gz | head -1)"
fi

echo "==> Artifacts:"
ls -la "$artifacts"
