#!/usr/bin/env bash
# Build the mod jar and copy it into the Prism Launcher test instances on Windows (WSL only) that should have EW's
# Battle Map: "EW Battle Map" and "EW Battle Map + D20" (user decision 2026-12-17: one instance per mod plus one with
# both, so a bug can be pinned to one mod). EW's D20 has its own tools/deploy-prism.sh for "EW D20" and the combined
# instance. Replaces older ewbattlemap jars. Also records which classes are now deployed, for tools/hotswap.sh.
# Usage: tools/deploy-prism.sh [--launch] [--world NAME] [instance-name]
#        tools/deploy-prism.sh --instance-dir   (print the first match)
# --launch: afterwards start the game through Prism straight into a singleplayer world (Prism's --launch/--world
#   command line; if Prism is already open it takes the command over). World: --world NAME, else the most recently
#   played save of that instance.
# Prism data dir: $PRISM_DIR, else /mnt/c/Users/*/AppData/Roaming/PrismLauncher; Prism exe: $PRISM_EXE, else
# /mnt/c/Users/*/AppData/Local/Programs/PrismLauncher/prismlauncher.exe. The game must be closed (Windows locks the
# jar while it runs).
set -euo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
PRISM="${PRISM_DIR:-$(ls -d /mnt/c/Users/*/AppData/Roaming/PrismLauncher 2>/dev/null | head -1)}"
[[ -d "$PRISM/instances" ]] || { echo "Prism instances folder not found (set PRISM_DIR)" >&2; exit 2; }

TARGETS=("EW Battle Map" "EW Battle Map + D20")

instances() {
    for name in "${TARGETS[@]}"; do
        local inst="$PRISM/instances/$name" pack="$PRISM/instances/$name/mmc-pack.json"
        [[ -f "$pack" ]] && grep -q '"net.neoforged"' "$pack" && grep -q '"1.21.1"' "$pack" && echo "$inst"
    done
}

LAUNCH=0; WORLD=""; ONLY=""
while [[ $# -gt 0 ]]; do
    case "$1" in
        --launch) LAUNCH=1 ;;
        --world) WORLD="$2"; shift ;;
        --instance-dir) MODE=dir ;;
        *) ONLY="$1" ;;
    esac
    shift
done

if [[ "${MODE:-}" == "dir" ]]; then
    dir="$(instances | head -1)"
    [[ -n "$dir" ]] || { echo "no NeoForge 1.21.1 instance found" >&2; exit 1; }
    echo "$dir"; exit 0
fi

"$ROOT/tools/gradle.sh" -q jar
JAR="$(ls -t "$ROOT"/build/libs/ewbattlemap-*.jar | grep -v -- '-sources' | head -1)"
n=0
while read -r inst; do
    name="$(basename "$inst")"
    [[ -n "$ONLY" && "$name" != "$ONLY" ]] && continue
    mods="$inst/minecraft/mods"
    [[ -d "$inst/.minecraft" && ! -d "$inst/minecraft" ]] && mods="$inst/.minecraft/mods"
    mkdir -p "$mods"
    # ewturnbase-*.jar: the mod's jar before it was renamed to EW's Battle Map (2026-12-16); never load both.
    if ! rm -f "$mods"/ewbattlemap-*.jar "$mods"/ewturnbase-*.jar 2>/dev/null || ! cp "$JAR" "$mods/"; then
        echo "could not replace the jar in '$name' — close the game first" >&2; exit 1
    fi
    echo "copied $(basename "$JAR") -> $name"
    [[ $n -eq 0 ]] && FIRST="$inst"
    n=$((n + 1))
done < <(instances)
[[ $n -gt 0 ]] || { echo "none of the instances (${TARGETS[*]}) found in $PRISM/instances" >&2; exit 1; }

# Baseline for hot-swap: the classes inside the jar just deployed.
(cd "$ROOT/build/classes/java/main" && find . -name '*.class' -printf '%P\n' | sort | xargs -d '\n' sha1sum) \
    > "$ROOT/build/hotswap-baseline.txt"

if [[ $LAUNCH -eq 1 ]]; then
    EXE="${PRISM_EXE:-$(ls /mnt/c/Users/*/AppData/Local/Programs/PrismLauncher/prismlauncher.exe 2>/dev/null | head -1)}"
    [[ -x "$EXE" ]] || { echo "prismlauncher.exe not found (set PRISM_EXE)" >&2; exit 2; }
    saves="$FIRST/minecraft/saves"; [[ -d "$saves" ]] || saves="$FIRST/.minecraft/saves"
    if [[ -z "$WORLD" ]]; then
        WORLD="$(ls -t "$saves"/*/level.dat 2>/dev/null | head -1 | xargs -r -d '\n' dirname | xargs -r -d '\n' basename)"
    fi
    args=(--launch "$(basename "$FIRST")")
    [[ -n "$WORLD" ]] && args+=(--world "$WORLD")
    # Start-Process (shell execute) gives the launcher its own console, so WSL doesn't wait on it; "cmd /c start" left
    # this script hanging because Prism inherited cmd's handles. Arguments are quoted for PowerShell ('' escapes ').
    ps_args=""
    for a in "${args[@]}"; do ps_args+="${ps_args:+,}'\"${a//\'/\'\'}\"'"; done
    (cd /mnt/c && powershell.exe -NoProfile -Command \
        "Start-Process -FilePath '$(wslpath -w "$EXE")' -ArgumentList $ps_args") </dev/null >/dev/null 2>&1
    echo "launching $(basename "$FIRST")${WORLD:+ into world '$WORLD'}"
fi
