#!/usr/bin/env bash
set -euo pipefail

project_dir="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
managed_jdk="$HOME/.local/share/simpletg/jdk17/Contents/Home"

if [[ -z "${JAVA_HOME:-}" ]]; then
    if [[ -x "$managed_jdk/bin/java" ]]; then
        export JAVA_HOME="$managed_jdk"
    elif [[ -x /usr/libexec/java_home ]]; then
        export JAVA_HOME="$(/usr/libexec/java_home -v 17)"
    fi
fi

cd "$project_dir"
if [[ $# -eq 0 ]]; then
    set -- :TMessagesProj_App:assembleAfatRelease
fi
exec ./gradlew "$@"
