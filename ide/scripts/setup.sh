#!/usr/bin/env bash
# GreenGemCut – prepares the IntelliJ Platform sources for building the GreenGemCut IDE.
#
# 1. clones intellij-community (and the android plugin sources it expects) at the tag in ide/ide-version,
# 2. applies the small platform fixes in ide/patches,
# 3. copies the GreenGemCut product (ide/product) to <intellij-community>/greengemcut,
# 4. registers its modules in the IntelliJ project and generates the Bazel build files.
#
# Safe to run again, e.g. after changing files in ide/product.
set -euo pipefail
source "$(dirname "$0")/common.sh"

mkdir -p "$work_dir"

if [[ ! -d "$community/.git" ]]; then
  echo "==> Cloning intellij-community $ide_tag (several GB) to $community"
  git clone --depth 1 --branch "$ide_tag" https://github.com/JetBrains/intellij-community.git "$community"
fi
if [[ ! -d "$community/android/.git" ]]; then
  echo "==> Cloning android $ide_tag to $community/android"
  git clone --depth 1 --branch "$ide_tag" https://github.com/JetBrains/android.git "$community/android"
fi

actual_tag="$(git -C "$community" describe --tags --exact-match 2>/dev/null || true)"
if [[ "$actual_tag" != "$ide_tag" ]]; then
  echo "intellij-community is at '${actual_tag:-unknown}', expected '$ide_tag'. Remove $community or check out the tag." >&2
  exit 1
fi

echo "==> Applying the GreenGemCut patches to the platform"
for patch in "$repo_root"/ide/patches/*.patch; do
  [[ -e "$patch" ]] || continue
  if git -C "$community" apply --reverse --check "$patch" 2>/dev/null; then
    echo "    already applied: $(basename "$patch")"
  else
    git -C "$community" apply "$patch"
    echo "    applied: $(basename "$patch")"
  fi
done

echo "==> Copying the GreenGemCut product to $community/greengemcut"
target="$community/greengemcut"
rm -rf "$target"
mkdir -p "$target"
cp -r "$repo_root/ide/product/." "$target/"
cp "$repo_root/LICENSE" "$target/LICENSE"
cp "$repo_root/NOTICE" "$target/NOTICE"
mkdir -p "$target/licenses"
cp "$repo_root/licenses/"* "$target/licenses/"

echo "==> Registering the GreenGemCut modules"
python3 - "$community/.idea/modules.xml" <<'PY'
import sys
path = sys.argv[1]
modules = [
    "greengemcut/intellij.greengemcut.iml",
    "greengemcut/customization/intellij.greengemcut.customization.iml",
    "greengemcut/build/intellij.greengemcut.build.iml",
]
text = open(path, encoding="utf-8").read()
lines = []
for module in modules:
    if f"$PROJECT_DIR$/{module}" not in text:
        lines.append(f'      <module fileurl="file://$PROJECT_DIR$/{module}" filepath="$PROJECT_DIR$/{module}" />\n')
if lines:
    marker = "    </modules>"
    if marker not in text:
        sys.exit(f"Unexpected format of {path}")
    text = text.replace(marker, "".join(lines) + marker, 1)
    open(path, "w", encoding="utf-8").write(text)
PY

echo "==> Generating Bazel build files (jps-to-bazel)"
with_bazel_home "$community/build/jpsModelToBazelCommunityOnly.cmd"

echo "==> Done. Build the IDE with ide/scripts/build.sh"
