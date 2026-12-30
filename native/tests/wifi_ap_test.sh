#!/usr/bin/env bash
# Host only: NemWifiAp's restart, Wi-Fi switch and settings screen paths against fake Wi-Fi services. Needs a JDK.
set -euo pipefail
cd "$(dirname "$0")/.."
W=$(mktemp -d)
trap 'rm -rf "$W"' EXIT
find tests -name '*.java' > "$W/src"
javac --release 8 -nowarn -Xlint:-options -d "$W" NemWifiAp.java @"$W/src"
java -cp "$W" com.daudio.app.phoneprojection.wireless.service.NemWifiApTest
