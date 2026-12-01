#!/usr/bin/env bash
# Names every release apk after its version and architecture, writes that apk's
# own sha256 beside it, and prints what was written.
set -euo pipefail

version="${1:?usage: assets.sh <version>}"

mkdir -p release
for apk in legato/app/build/outputs/apk/release/*.apk; do
  name="$(basename "$apk")"
  abi="${name#app-}"
  abi="${abi%-release.apk}"
  cp "$apk" "release/legato_${version}_${abi}.apk"
done
cd release
for apk in ./*.apk; do
  sha256sum "$apk" > "${apk#./}.sha256"
done
cat ./*.apk.sha256
