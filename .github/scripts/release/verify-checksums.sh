#!/usr/bin/env bash
# Checks every apk in the given directory (the working one by default) against
# the checksum published for it. A directory with no checksum at all fails.
set -euo pipefail

cd "${1:-.}"
checked=0
for sum in ./*.apk.sha256; do
  [ -e "$sum" ] || continue
  sha256sum -c "$sum"
  checked=1
done
if [ "$checked" -eq 0 ]; then
  echo "::error::no apk checksum was published"
  exit 1
fi
