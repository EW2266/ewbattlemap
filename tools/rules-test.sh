#!/usr/bin/env bash
# Compile and test the pure-Java rules/ layer WITHOUT Gradle (safe for parallel workers).
# Usage: tools/rules-test.sh [package-filter]   e.g. tools/rules-test.sh dice
# Output dir is per-filter so parallel runs don't collide.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
JAR="$ROOT/build/junit-console/junit-platform-console-standalone-1.11.3.jar"
[[ -f "$JAR" ]] || { echo "missing $JAR (see docs/dev-notes.md)"; exit 2; }
F="${1:-all}"
OUT="$ROOT/build/rules-test/$F"; rm -rf "$OUT"; mkdir -p "$OUT/main" "$OUT/test"
find "$ROOT/src/main/java/io/github/ew2266/battlemap/rules" -name '*.java' > "$OUT/main.txt"
javac --release 21 -d "$OUT/main" @"$OUT/main.txt"
if [[ "$F" == all ]]; then TESTS="$ROOT/src/test/java/io/github/ew2266/battlemap/rules"
else TESTS="$ROOT/src/test/java/io/github/ew2266/battlemap/rules/$F"; fi
find "$TESTS" -name '*.java' > "$OUT/test.txt"
[[ -s "$OUT/test.txt" ]] || { echo "no tests under $TESTS"; exit 1; }
javac --release 21 -cp "$OUT/main:$JAR" -d "$OUT/test" @"$OUT/test.txt"
cd "$ROOT" && java -jar "$JAR" execute --class-path "$OUT/main:$OUT/test" --scan-class-path "$OUT/test" --disable-banner --details=summary
