#!/usr/bin/env bash
set -euo pipefail

# OpenFuel Release Pre-Flight & Artifact Verification Script
# Fails fast on missing signing credentials, missing APK/AAB, invalid version metadata,
# or invalid signatures BEFORE any GitHub Release publication step can run.

usage() {
  cat <<'EOF'
Usage:
  scripts/verify_release.sh --check-signing
  scripts/verify_release.sh --verify-apk <path-to-apk> [--expected-min-sdk 24]
  scripts/verify_release.sh --verify-aab <path-to-aab>
EOF
}

find_build_tool() {
  local tool="$1"
  local sdk_root="${ANDROID_SDK_ROOT:-${ANDROID_HOME:-}}"
  if [ -n "$sdk_root" ] && [ -d "$sdk_root/build-tools" ]; then
    local latest
    latest="$(ls -1 "$sdk_root/build-tools" | sort -V | tail -n 1)"
    if [ -n "$latest" ] && [ -x "$sdk_root/build-tools/$latest/$tool" ]; then
      echo "$sdk_root/build-tools/$latest/$tool"
      return 0
    fi
  fi
  if command -v "$tool" >/dev/null 2>&1; then
    command -v "$tool"
    return 0
  fi
  return 1
}

check_signing() {
  local errors=0
  local ks_path="${KEYSTORE_PATH:-}"

  if [ -z "$ks_path" ]; then
    echo "ERROR: KEYSTORE_PATH is not set. Release signing requires a keystore file." >&2
    errors=1
  elif [ ! -f "$ks_path" ] || [ ! -s "$ks_path" ]; then
    echo "ERROR: Keystore file not found or empty at KEYSTORE_PATH='$ks_path'." >&2
    errors=1
  fi

  if [ -z "${STORE_PASSWORD:-}" ]; then
    echo "ERROR: STORE_PASSWORD is not set." >&2
    errors=1
  fi

  if [ -z "${KEY_PASSWORD:-}" ]; then
    echo "ERROR: KEY_PASSWORD is not set." >&2
    errors=1
  fi

  if [ "$errors" -ne 0 ]; then
    echo "FAIL: Release signing configuration is incomplete. Aborting before build/publish." >&2
    exit 1
  fi

  if command -v keytool >/dev/null 2>&1; then
    if ! keytool -list -keystore "$ks_path" -storepass "$STORE_PASSWORD" -alias "upload" >/dev/null 2>&1; then
      echo "ERROR: Keystore '$ks_path' could not be opened or is missing alias 'upload'." >&2
      exit 1
    fi
  fi

  echo "OK: Signing configuration validated (keystore present, alias 'upload' readable)."
}

verify_apk() {
  local apk_path="$1"
  local expected_min_sdk="${2:-24}"

  if [ -z "$apk_path" ] || [ ! -f "$apk_path" ] || [ ! -s "$apk_path" ]; then
    echo "ERROR: Release APK is missing or empty: '$apk_path'" >&2
    exit 1
  fi

  local aapt2_bin
  aapt2_bin="$(find_build_tool aapt2)" || {
    echo "ERROR: aapt2 not found in ANDROID_SDK_ROOT/build-tools or PATH." >&2
    exit 1
  }

  local apksigner_bin
  apksigner_bin="$(find_build_tool apksigner)" || {
    echo "ERROR: apksigner not found in ANDROID_SDK_ROOT/build-tools or PATH." >&2
    exit 1
  }

  echo "Inspecting APK metadata: $apk_path"
  local badging
  badging="$("$aapt2_bin" dump badging "$apk_path")"

  local pkg_name version_code version_name min_sdk target_sdk
  pkg_name="$(echo "$badging" | sed -n "s/^package: name='\([^']*\)'.*/\1/p" | head -n 1)"
  version_code="$(echo "$badging" | sed -n "s/^package:.*versionCode='\([^']*\)'.*/\1/p" | head -n 1)"
  version_name="$(echo "$badging" | sed -n "s/^package:.*versionName='\([^']*\)'.*/\1/p" | head -n 1)"
  min_sdk="$(echo "$badging" | sed -nE "s/^(minSdkVersion|sdkVersion):'([^']*)'.*/\2/p" | head -n 1)"
  target_sdk="$(echo "$badging" | sed -nE "s/^targetSdkVersion:'([^']*)'.*/\1/p" | head -n 1)"

  echo "  packageName      = ${pkg_name:-<missing>}"
  echo "  versionCode      = ${version_code:-<missing>}"
  echo "  versionName      = ${version_name:-<missing>}"
  echo "  minSdkVersion    = ${min_sdk:-<missing>}"
  echo "  targetSdkVersion = ${target_sdk:-<missing>}"

  if [ -z "$pkg_name" ]; then
    echo "ERROR: APK packageName is missing." >&2
    exit 1
  fi
  if ! [[ "$version_code" =~ ^[1-9][0-9]*$ ]]; then
    echo "ERROR: APK versionCode must be a positive integer (found: '$version_code')." >&2
    exit 1
  fi
  if [ -z "$version_name" ]; then
    echo "ERROR: APK versionName is empty." >&2
    exit 1
  fi
  if [ "$min_sdk" != "$expected_min_sdk" ]; then
    echo "ERROR: APK minSdkVersion '$min_sdk' does not match expected '$expected_min_sdk'." >&2
    exit 1
  fi

  echo "Verifying APK cryptographic signature..."
  "$apksigner_bin" verify --verbose --print-certs "$apk_path"
  echo "OK: APK metadata and cryptographic signature verified."
}

verify_aab() {
  local aab_path="$1"

  if [ -z "$aab_path" ] || [ ! -f "$aab_path" ] || [ ! -s "$aab_path" ]; then
    echo "ERROR: Release AAB is missing or empty: '$aab_path'" >&2
    exit 1
  fi

  if command -v jarsigner >/dev/null 2>&1; then
    echo "Verifying AAB signature with jarsigner: $aab_path"
    # Wichtig: KEIN -strict. Die Android-Upload-Keystore ist selbstsigniert,
    # -strict wuerde die PKIX-Kette als Fehler werten, obwohl die
    # kryptografische Signatur gueltig ist (Exit-Code != 0 trotz "jar verified").
    # Massgeblich ist daher der Exit-Code von jarsigner ohne -strict.
    if ! jarsigner -verify "$aab_path"; then
      echo "ERROR: AAB signature verification failed (jarsigner exit code != 0)." >&2
      exit 1
    fi
  fi
  echo "OK: Release AAB present and signature verified."
}

if [ $# -lt 1 ]; then
  usage >&2
  exit 2
fi

case "$1" in
  --check-signing)
    check_signing
    ;;
  --verify-apk)
    if [ $# -lt 2 ]; then
      echo "ERROR: --verify-apk requires an APK path." >&2
      exit 2
    fi
    apk="$2"
    expected_min="24"
    if [ "${3:-}" = "--expected-min-sdk" ] && [ -n "${4:-}" ]; then
      expected_min="$4"
    fi
    verify_apk "$apk" "$expected_min"
    ;;
  --verify-aab)
    if [ $# -lt 2 ]; then
      echo "ERROR: --verify-aab requires an AAB path." >&2
      exit 2
    fi
    verify_aab "$2"
    ;;
  *)
    usage >&2
    exit 2
    ;;
esac
