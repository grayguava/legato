#!/usr/bin/env bash
# Requires the release signing secrets, writes the key out to the runner's temp
# directory, and hands its path to the rest of the job.
set -euo pipefail

missing=0
for secret in LEGATO_KEYSTORE_BASE64 LEGATO_KEYSTORE_PASSWORD LEGATO_KEY_ALIAS LEGATO_KEY_PASSWORD; do
  if [ -z "${!secret:-}" ]; then
    echo "::error::the secret $secret is not set on this repository"
    missing=1
  fi
done
[ "$missing" -eq 0 ] || exit 1

printf '%s' "$LEGATO_KEYSTORE_BASE64" | base64 --decode > "$RUNNER_TEMP/legato-release.jks"
echo "LEGATO_KEYSTORE=$RUNNER_TEMP/legato-release.jks" >> "$GITHUB_ENV"
