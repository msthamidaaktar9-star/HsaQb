#!/usr/bin/env bash
# Runs inside android-emulator-runner. Kept as a real bash script because that action executes every
# line of an inline `script:` in a separate `sh -c` (dash), where pipefail, [[ ]] and arrays do not work.
set -euo pipefail

python3 scripts/prepare_installable.py --input input --out build/dynamic/app.apk --metadata build/dynamic/package-info.txt

EXTRA_ARGS=()
if [[ "${ALLOW_NETWORK:-false}" == "true" ]]; then
  EXTRA_ARGS+=(--allow-network)
fi

python3 dynamic/explore.py --apk build/dynamic/app.apk --out build/dynamic --steps "${EXPLORE_STEPS:-28}" ${EXTRA_ARGS[@]+"${EXTRA_ARGS[@]}"}
