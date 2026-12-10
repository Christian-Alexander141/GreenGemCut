:<<"::CMDLITERAL"
@ECHO OFF
GOTO :CMDSCRIPT
::CMDLITERAL

# GreenGemCut – builds the installers of the GreenGemCut IDE (Linux tar.gz, Windows .exe).
# Adapted from installers.cmd of intellij-community (Copyright JetBrains s.r.o., Apache-2.0);
# changed to build the GreenGemCut product. Licensed under Apache-2.0, see LICENSE and NOTICE.
# Arguments are passed as JVM options and used in org.jetbrains.intellij.build.BuildOptions.
# The GreenGemCut plugin must be passed with -Dgreengemcut.plugin.dir=<unpacked plugin dir>;
# ide/scripts/build.sh in the GreenGemCut repository does all of this.

set -eu
root="$(cd "$(dirname "$0")" && cd .. && pwd)"

exec "$root/build/run_build_target.sh" "$root" @community//greengemcut/build:i_build_target "$@"

:CMDSCRIPT

"%SystemRoot%\system32\WindowsPowerShell\v1.0\powershell.exe" ^
  -NoLogo -NoProfile -NonInteractive -ExecutionPolicy Bypass ^
  -File "%~dp0..\build\run_build_target.ps1" ^
  "%~dp0.." ^
  "@community//greengemcut/build:i_build_target" ^
  %*
