#!/usr/bin/env bash
# Checks a built APK: verify.sh <apk> <package id> [certificate SHA-256]
set -euo pipefail
tools=$ANDROID_HOME/build-tools/36.0.0
version=$(node -p "require('./package.json').version")

certs=$("$tools/apksigner" verify --print-certs "$1")
info=$("$tools/aapt2" dump badging "$1")
echo "$certs"; grep -E '^package|^uses-permission' <<< "$info"

fail() { echo "::error::$1"; exit 1; }
grep -q "certificate SHA-256 digest: ${3:-}" <<< "$certs" || fail 'Signed with the wrong key'
grep -q "^package: name='$2' .*versionName='$version'" <<< "$info" || fail "Expected $2 $version"
[ "$(grep '^uses-permission' <<< "$info")" = "uses-permission: name='android.permission.CAMERA'" ] || fail 'The camera must be the only permission'
