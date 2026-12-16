#!/usr/bin/env bash
# Hot-swap changed mod classes into the RUNNING Windows game (Prism instance started with the debug JVM argument,
# see docs/dev-notes.md "Hot-swap"). WSL only. Usage: tools/hotswap.sh
# Compiles, compares every class with what is in the game (baseline written by tools/deploy-prism.sh and updated
# after each swap), and pushes the changed ones through tools/HotSwap.java, run by the game's own Windows Java so it
# can reach the debug port on Windows' 127.0.0.1. Exit 3 = some changes need a restart: run tools/deploy-prism.sh.
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
CLASSES="$ROOT/build/classes/java/main"
BASE="$ROOT/build/hotswap-baseline.txt"
PORT="${HOTSWAP_PORT:-5005}"
[[ -f "$BASE" ]] || { echo "no baseline: deploy first (tools/deploy-prism.sh), then start the game"; exit 2; }

"$ROOT/tools/gradle.sh" -q compileJava

JAVA_WIN="${HOTSWAP_JAVA:-$(grep -h '^JavaPath=' "$("$ROOT/tools/deploy-prism.sh" --instance-dir)/instance.cfg" | cut -d= -f2- | tr -d '\r')}"
JAVA_WIN="${JAVA_WIN/javaw.exe/java.exe}"
JAVA="$(wslpath -u "$JAVA_WIN")"
[[ -x "$JAVA" ]] || { echo "Windows Java not found: $JAVA_WIN (set HOTSWAP_JAVA)"; exit 2; }

cd "$CLASSES"
CURRENT="$(mktemp)"
trap 'rm -f "$CURRENT"' EXIT
find . -name '*.class' -printf '%P\n' | sort | xargs -d '\n' sha1sum > "$CURRENT"
mapfile -t CHANGED < <(comm -13 <(sort "$BASE") <(sort "$CURRENT") | awk '{print $2}')
if [[ ${#CHANGED[@]} -eq 0 ]]; then echo "nothing changed since the game was deployed / last swap"; exit 0; fi

set +e
OUT="$("$JAVA" "$(wslpath -w "$ROOT/tools/HotSwap.java")" "127.0.0.1:$PORT" "$(wslpath -w "$CLASSES")" "${CHANGED[@]}" 2>&1)"
CODE=$?
OUT="${OUT//$'\r'/}" # Windows Java ends lines with CRLF; a stray \r kept swapped classes out of the baseline update
set -e
echo "$OUT"
# Remember what is now in the game: swapped classes take their new hash, everything else keeps the old one.
if [[ $CODE -eq 0 || $CODE -eq 3 ]]; then
    NEW="$(mktemp)"
    swapped="$(sed -n 's/^swapped  //p' <<<"$OUT" | tr '.' '/' | sed 's/$/.class/')"
    awk -v list="$swapped" 'BEGIN { n = split(list, a, "\n"); for (i = 1; i <= n; i++) s[a[i]] = 1 }
        FNR == NR { if ($2 in s) cur[$2] = $0; next }
        { if ($2 in cur) { print cur[$2]; delete cur[$2] } else print }
        END { for (k in cur) print cur[k] }' "$CURRENT" "$BASE" | sort -k2 > "$NEW"
    mv "$NEW" "$BASE"
fi
[[ $CODE -eq 3 ]] && echo "Some changes need a restart: close the game, run tools/deploy-prism.sh, start it again."
exit $CODE
