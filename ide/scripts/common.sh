# GreenGemCut – shared settings of the IDE build scripts. Sourced, not executed.
#
# GREENGEMCUT_IDE_WORK  work directory for the IntelliJ sources and caches
#                       (default: <repo>/build/ide-work; needs about 60 GB)
# GREENGEMCUT_IDE_HOME  HOME for Bazel and its caches (default: $GREENGEMCUT_IDE_WORK/home)

repo_root="$(cd "$(dirname "${BASH_SOURCE[0]}")/../.." && pwd)"
ide_tag="$(tr -d '[:space:]' < "$repo_root/ide/ide-version")"
work_dir="${GREENGEMCUT_IDE_WORK:-$repo_root/build/ide-work}"
community="$work_dir/intellij-community"
bazel_home="${GREENGEMCUT_IDE_HOME:-$work_dir/home}"

# Bazel keeps its output base and caches under HOME; redirecting it keeps the system disk free.
with_bazel_home() {
  mkdir -p "$bazel_home"
  HOME="$bazel_home" XDG_CACHE_HOME="$bazel_home/.cache" "$@"
}
