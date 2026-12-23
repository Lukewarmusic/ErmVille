#!/usr/bin/env bash
set -euo pipefail
cd -- "$(dirname -- "$0")"
if [[ -x runtime/bin/java.exe && "$(uname -s)" =~ ^(MINGW|MSYS|CYGWIN) ]]; then
    java="$PWD/runtime/bin/java.exe"
elif [[ -n "${JAVA_HOME:-}" && -x "$JAVA_HOME/bin/java" ]]; then
    java="$JAVA_HOME/bin/java"
else
    java=java
fi
if ! "$java" -version >/dev/null 2>&1; then
    echo 'Install a 64-bit JDK 21 or newer at https://adoptium.net/ and try again.' >&2
    exit 1
fi
args=(-Djava.awt.headless=true)
if [[ $(uname -s) == Darwin ]]; then args+=(-XstartOnFirstThread); fi
if [[ -f ErmVille.jar ]]; then
    exec "$java" "${args[@]}" -jar ErmVille.jar "$@"
else
    exec "$java" "${args[@]}" Setup.java "$@"
fi
