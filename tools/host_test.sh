#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d); trap 'rm -rf "$tmp"' EXIT
kotlinc core/src/main/kotlin/com/asnik/photoexplorer/core/Search.kt core/src/test/kotlin/com/asnik/photoexplorer/core/CoreCases.kt tools/HostTest.kt -include-runtime -d "$tmp/test.jar"
java -jar "$tmp/test.jar"
