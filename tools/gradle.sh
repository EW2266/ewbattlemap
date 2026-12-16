#!/usr/bin/env bash
# Run Gradle with a machine-wide lock so only ONE Gradle process runs at a time (RAM limit).
# Usage: tools/gradle.sh compileJava | build | runGameTestServer   (waits for the lock, max 40 min)
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
mkdir -p "$ROOT/build"
cd "$ROOT"
exec flock -w 2400 "$ROOT/build/.gradle.lock" timeout 1800 ./gradlew --console=plain "$@"
