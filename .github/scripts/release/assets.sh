#!/usr/bin/env bash
# Names every release apk by architecture alone (arm64-v8a.apk, universal.apk),
# writes that apk's own sha256 beside it, and prints what was written. Bare
# names are constant across releases, so /releases/latest/download/<arch>.apk
# always means the newest build; the updater matches these first.
set -euo pipefail

mkdir -p release
for apk in legato/app/build/outputs/apk/release/*.apk; do
  name="$(basename "$apk")"
  abi="${name#app-}"
  abi="${abi%-release.apk}"
  cp "$apk" "release/${abi}.apk"
done
cd release
for apk in ./*.apk; do
  sha256sum "$apk" > "${apk#./}.sha256"
done
cat ./*.apk.sha256
