#!/usr/bin/env bash
# Linux/macOS counterpart of start.ps1: build, start the API and the Vite preview,
# and report ready only once both serve the 30 HSK 3.0 lessons.
# Usage: scripts/start.sh [--skip-build]
set -euo pipefail

skip_build=false
for argument in "$@"; do
    case "$argument" in
        --skip-build|-SkipBuild) skip_build=true ;;
        *) echo "Unknown option: $argument (usage: scripts/start.sh [--skip-build])" >&2; exit 2 ;;
    esac
done

project_directory="$(cd "$(dirname "${BASH_SOURCE[0]}")/.." && pwd)"
backend_directory="$project_directory/backend"
frontend_directory="$project_directory/frontend"
artifact_directory="$project_directory/artifacts"
runtime_directory="$backend_directory/runtime"
runtime_jar="$runtime_directory/dictation-api.jar"
vite_script="$frontend_directory/node_modules/vite/bin/vite.js"
process_file="$artifact_directory/app-processes.json"

fail() { echo "$1" >&2; exit 1; }

python_executable="$(command -v python3 || command -v python || true)"
[ -n "$python_executable" ] || fail 'Python 3.10+ is required on PATH.'

for port in 8080 5173; do
    # A successful connect means something already listens on the port.
    if (exec 3<>"/dev/tcp/127.0.0.1/$port") 2>/dev/null; then
        fail "Port $port is in use. Stop the existing project server before starting."
    fi
done
for name in DATASET_DIRECTORY DATABASE_URL SPRING_PROFILES_ACTIVE PORT API_PROXY_TARGET; do
    if [ -n "${!name:-}" ]; then
        fail "Environment variable $name overrides the default setup. Clear it before using this launcher."
    fi
done
[ -f "$project_directory/data/processed/hsk3/lessons.json" ] ||
    fail 'Prepare the dataset first: python3 scripts/prepare_hsk3.py'
[ -f "$vite_script" ] ||
    fail 'Install frontend dependencies first: (cd frontend && npm ci)'

mkdir -p "$artifact_directory" "$runtime_directory"
if [ "$skip_build" = false ]; then
    (cd "$backend_directory" && mvn clean package) || fail 'Backend build failed.'
    (cd "$frontend_directory" && npm run build) || fail 'Frontend build failed.'
fi

# Run a copy outside target so Maven clean can rebuild while the app is running.
built_jar="$backend_directory/target/dictation-api-0.1.0.jar"
[ -f "$built_jar" ] || fail 'No backend build found. Run without --skip-build first.'
cp -f "$built_jar" "$runtime_jar"

java_executable="$(command -v java || true)"
if [ -n "${JAVA_HOME:-}" ] && [ -x "$JAVA_HOME/bin/java" ]; then
    java_executable="$JAVA_HOME/bin/java"
fi
[ -n "$java_executable" ] || fail 'Java 17+ is required on PATH or in JAVA_HOME.'
node_executable="$(command -v node || true)"
[ -n "$node_executable" ] || fail 'Node 22.12+ is required on PATH.'

api_pid=""
web_pid=""
started=false
cleanup() {
    if [ "$started" = false ]; then
        for pid in "$web_pid" "$api_pid"; do
            if [ -n "$pid" ] && kill -0 "$pid" 2>/dev/null; then kill -9 "$pid" 2>/dev/null || true; fi
        done
    fi
}
trap cleanup EXIT

# nohup keeps both servers running after this terminal closes, like the hidden windows of start.ps1.
(cd "$backend_directory" && exec nohup "$java_executable" -Xms64m -Xmx256m -jar "$runtime_jar" \
    >"$artifact_directory/backend.log" 2>"$artifact_directory/backend-error.log" </dev/null) &
api_pid=$!
(cd "$frontend_directory" && exec nohup "$node_executable" "$vite_script" preview --host 127.0.0.1 \
    >"$artifact_directory/frontend.log" 2>"$artifact_directory/frontend-error.log" </dev/null) &
web_pid=$!

# Exit 0 when the catalog at $1 lists 30 HSK 3.0 lessons (with $2 = levels, also 15 per level).
catalog_ready() {
    "$python_executable" -I - "$1" "${2:-}" <<'PYTHON' 2>/dev/null
import json, sys, urllib.request
with urllib.request.urlopen(sys.argv[1], timeout=2) as response:
    catalog = json.load(response)
ready = catalog.get("source") == "HSK 3.0" and catalog.get("totalLessons") == 30
if sys.argv[2] == "levels":
    ready = ready and sum(1 for level in catalog.get("hskLevels") or [] if level.get("count") == 15) == 2
sys.exit(0 if ready else 1)
PYTHON
}

ready=false
for _ in $(seq 1 40); do
    if ! kill -0 "$api_pid" 2>/dev/null || ! kill -0 "$web_pid" 2>/dev/null; then
        fail 'Server exited. Check artifacts/backend-error.log and artifacts/frontend-error.log.'
    fi
    # HTTP starts before the transactional dataset import finishes, so wait for the full catalog.
    if catalog_ready 'http://127.0.0.1:8080/api/catalog' levels; then ready=true; break; fi
    sleep 0.5
done
[ "$ready" = true ] ||
    fail 'Expected 30 HSK 3.0 lessons (15 per level) before startup timeout. Check artifacts/backend.log and dataset/database configuration.'
catalog_ready 'http://127.0.0.1:5173/api/catalog' ||
    fail 'Frontend proxy did not return the 30 HSK 3.0 lessons.'

cat >"$process_file" <<JSON
{
  "backend": $api_pid,
  "frontend": $web_pid,
  "url": "http://127.0.0.1:5173",
  "api": "http://127.0.0.1:8080",
  "profile": "hsk3"
}
JSON
started=true
echo 'Ready: http://127.0.0.1:5173 (30 HSK 3.0 lessons)'
