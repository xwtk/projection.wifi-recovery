#!/usr/bin/env bash
# Called by projection-tools' ci/build.sh (the job has a JDK).
set -euo pipefail
bash native/tests/wifi_ap_test.sh
