#!/usr/bin/env bash
# Linux/macOS counterpart of stop.ps1: stop the servers recorded by start.sh,
# refusing any recorded PID whose command line is not this project's server.
set -euo pipefail

project_directory="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
process_file="$project_directory/artifacts/app-processes.json"
if [ ! -f "$process_file" ]; then
    echo 'No managed project servers recorded.'
    exit 0
fi

python_executable="$(command -v python3 || command -v python || true)"
[ -n "$python_executable" ] || { echo 'Python 3.10+ is required on PATH.' >&2; exit 1; }
read -r backend_pid frontend_pid < <("$python_executable" -I -c '
import json, sys
record = json.load(open(sys.argv[1]))
print(int(record["backend"]), int(record["frontend"]))
' "$process_file")

stop_process() {
    local pid="$1" expected_path="$2" command_line
    command_line="$(ps -ww -o command= -p "$pid" 2>/dev/null || true)"
    [ -n "$command_line" ] || return 0
    case "$command_line" in
        *"$expected_path"*) ;;
        *) echo "Process $pid does not match this project. Refusing to stop it." >&2; exit 1 ;;
    esac
    kill "$pid" 2>/dev/null || true
    # Give Spring and Vite a moment to shut down cleanly before forcing it.
    for _ in $(seq 1 20); do
        kill -0 "$pid" 2>/dev/null || break
        sleep 0.25
    done
    if kill -0 "$pid" 2>/dev/null; then kill -9 "$pid" 2>/dev/null || true; fi
    echo "Stopped project process $pid"
}

stop_process "$backend_pid" "$project_directory/backend/runtime/dictation-api.jar"
stop_process "$frontend_pid" "$project_directory/frontend/node_modules/vite/bin/vite.js"
rm -f "$process_file"
