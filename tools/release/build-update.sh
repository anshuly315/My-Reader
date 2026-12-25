#!/usr/bin/env bash
# Builds the app on this laptop for publishing: the same optimised build GitHub used to make on every push.
#
# Usage: bash tools/release/build-update.sh [highest number installed by hand]
#
# The build number is one more than the highest one published, or than the number given when a phone already has a
# higher one installed by cable, so the app sees it as newer. The file lands in
# android/build/updates (git-ignored) under the name the app's updater reads the number from.
set -euo pipefail
cd "$(dirname "$0")/../../android"
: "${JAVA_HOME:=C:/Program Files/Android/Android Studio1/jbr}"; export JAVA_HOME
name=$(sed -n 's/^flowfolio.versionName=//p' gradle.properties)
last=$(python -I ../tools/release/publish-update.py --last)
installed=${1:-0}
code=$(((last > installed ? last : installed) + 1))
echo "Building $name as build $code (published now: $last)"
./gradlew.bat --no-daemon --max-workers=2 :core:ai:testDebugUnitTest :core:pdftools:testDebugUnitTest \
  :app:assembleEssentialSideload -Pflowfolio.abis=arm64-v8a "-Pflowfolio.versionCode=$code"
mkdir -p build/updates
out="build/updates/pagewell-$name-$code.apk"
# Signed with the private key and the record that the old public one handed over to it (ADR-0064): this is what lets
# it install over every Pagewell out there.
python -I ../tools/release/sign_rotated.py app/build/outputs/apk/essential/sideload/app-essential-sideload.apk "$out"
tools_dir=$(ls -d "${ANDROID_HOME:-$LOCALAPPDATA/Android/Sdk}"/build-tools/*/ | tail -1)
"${tools_dir}aapt2.exe" dump badging "$out" | head -1
echo "Built $out"
