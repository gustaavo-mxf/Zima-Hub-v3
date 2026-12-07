#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$0")/.."
tmp=$(mktemp -d)
trap 'rm -rf "$tmp"' EXIT
src=app/src/main/java/com/zimahub/launcher
javac -encoding UTF-8 --release 8 -d "$tmp" "$src/RomArt.java" "$src/EmulatorProfiles.java" tests/RomArtTest.java tests/EmulatorProfilesTest.java
java -cp "$tmp" com.zimahub.launcher.RomArtTest
java -cp "$tmp" com.zimahub.launcher.EmulatorProfilesTest
