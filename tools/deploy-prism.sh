#!/usr/bin/env bash
# Build the mod jar and copy it into every Prism Launcher instance on Windows that runs NeoForge for Minecraft 1.21.1
# (WSL only), replacing older ewturnbase jars. Also records which classes are now deployed, for tools/hotswap.sh.
# Usage: tools/deploy-prism.sh [instance-name]      tools/deploy-prism.sh --instance-dir  (print the first match)
# Prism data dir: $PRISM_DIR, else /mnt/c/Users/*/AppData/Roaming/PrismLauncher. The game must be closed
# (Windows locks the jar while it runs).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PRISM="${PRISM_DIR:-$(ls -d /mnt/c/Users/*/AppData/Roaming/PrismLauncher 2>/dev/null | head -1)}"
[[ -d "$PRISM/instances" ]] || { echo "Prism instances folder not found (set PRISM_DIR)" >&2; exit 2; }

instances() {
    for inst in "$PRISM"/instances/*/; do
        local pack="$inst/mmc-pack.json"
        [[ -f "$pack" ]] && grep -q '"net.neoforged"' "$pack" && grep -q '"1.21.1"' "$pack" && echo "${inst%/}"
    done
}

if [[ "${1:-}" == "--instance-dir" ]]; then
    dir="$(instances | head -1)"
    [[ -n "$dir" ]] || { echo "no NeoForge 1.21.1 instance found" >&2; exit 1; }
    echo "$dir"; exit 0
fi

"$ROOT/tools/gradle.sh" -q jar
JAR="$(ls -t "$ROOT"/build/libs/ewturnbase-*.jar | grep -v -- '-sources' | head -1)"
n=0
while read -r inst; do
    name="$(basename "$inst")"
    [[ -n "${1:-}" && "$name" != "$1" ]] && continue
    mods="$inst/minecraft/mods"
    [[ -d "$inst/.minecraft" && ! -d "$inst/minecraft" ]] && mods="$inst/.minecraft/mods"
    mkdir -p "$mods"
    if ! rm -f "$mods"/ewturnbase-*.jar 2>/dev/null || ! cp "$JAR" "$mods/"; then
        echo "could not replace the jar in '$name' — close the game first" >&2; exit 1
    fi
    echo "copied $(basename "$JAR") -> $name"
    n=$((n + 1))
done < <(instances)
[[ $n -gt 0 ]] || { echo "no NeoForge 1.21.1 instance found in $PRISM/instances" >&2; exit 1; }

# Baseline for hot-swap: the classes inside the jar just deployed.
(cd "$ROOT/build/classes/java/main" && find . -name '*.class' -printf '%P\n' | sort | xargs -d '\n' sha1sum) \
    > "$ROOT/build/hotswap-baseline.txt"
