#!/usr/bin/env bash
set -uo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
mkdir -p ci-report/logs
: > ci-report/task-status.tsv
FAILED=0

run_task() {
  local label="$1"; shift
  local start end rc
  start=$(date +%s)
  echo "===== $label ====="
  set +e
  "$@" 2>&1 | tee "ci-report/logs/${label//[^A-Za-z0-9_-]/_}.log"
  rc=${PIPESTATUS[0]}
  set -e
  end=$(date +%s)
  if [ "$rc" -eq 0 ]; then status=PASS; else status=FAIL; FAILED=1; fi
  printf '%s\t%s\t%s\t%s\n' "$label" "$status" "$rc" "$((end-start))" >> ci-report/task-status.tsv
  echo "$label: $status (exit $rc)"
  return 0
}

run_task "Gradle version" gradle --version
run_task "Clean" gradle --no-daemon clean
run_task "Unit tests" gradle --no-daemon :app:testDebugUnitTest
run_task "Android lint" gradle --no-daemon :app:lintDebug
run_task "Debug APK" gradle --no-daemon :app:assembleDebug
run_task "Instrumented test APK" gradle --no-daemon :app:assembleDebugAndroidTest
run_task "Dependency report" bash -lc 'gradle --no-daemon :app:dependencies --configuration debugRuntimeClasspath > ci-report/dependencies-debugRuntimeClasspath.txt'
run_task "Offline policy guard" python3 scripts/offline_guard.py

exit "$FAILED"
