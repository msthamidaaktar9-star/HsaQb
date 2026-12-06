#!/usr/bin/env bash
set -uo pipefail
ROOT="$(cd "$(dirname "$0")/.." && pwd)"
cd "$ROOT"
mkdir -p ci-report/logs
start=$(date +%s)
set +e
gradle --no-daemon :app:connectedDebugAndroidTest 2>&1 | tee ci-report/logs/instrumented-tests.log
rc=${PIPESTATUS[0]}
set -e
end=$(date +%s)
if [ "$rc" -eq 0 ]; then status=PASS; else status=FAIL; fi
printf 'Instrumented UI tests\t%s\t%s\t%s\n' "$status" "$rc" "$((end-start))" >> ci-report/task-status.tsv
exit "$rc"
