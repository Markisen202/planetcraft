#!/usr/bin/env bash
# Waits until the game is closed, then builds the mod and copies it into the instance.
# Returns at once; the waiting happens in the background. Progress goes to .deploy.log.
root=$(cd "$(dirname "$(readlink -f "$0")")/.." && pwd)
log="$root/.deploy.log"

if [ "$1" != "--wait" ]; then
    setsid nohup "$(readlink -f "$0")" --wait >>"$log" 2>&1 </dev/null &
    echo "Deploy waits for the game to close; log: $log"
    exit 0
fi

say() {
    echo "$(date '+%F %T') $*"
    command -v notify-send >/dev/null && notify-send "PlanetCraft" "$*"
}

# The CurseForge launcher's Java runs the game
game_running() {
    pgrep -f 'curseforge/minecraft/Install/java/[^ ]*/bin/java ' >/dev/null
}

# One waiter is enough: it builds whatever the sources are by then
exec 9>"$root/.deploy.lock"
flock -n 9 || exit 0

while game_running; do
    sleep 5
done

# Released before building, so changes made during the build get a waiter of their own
exec 9>&-

if (cd "$root" && ./gradlew build -q); then
    say "Mod deployed."
else
    say "Deploy failed, see $log"
fi
