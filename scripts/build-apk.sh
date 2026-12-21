#!/usr/bin/env bash
# Build an APK and copy it to dist/.
# Usage: scripts/build-apk.sh [debug|release] [version]
#   type     debug (default) or release
#   version  X.Y.Z or vX.Y.Z, e.g. 1.2.0; default: latest git tag
# Release signing reads ANDROID_KEYSTORE_PATH, ANDROID_KEYSTORE_PASSWORD,
# ANDROID_KEY_ALIAS, ANDROID_KEY_PASSWORD from the environment. Without them,
# release is signed with the debug key (Flutter default): runs, but cannot
# update an installed CI-signed APK.
set -euo pipefail
cd "$(dirname "$0")/.."

TYPE=${1:-debug}
case "$TYPE" in
  debug) TASK=assembleDebug ;;
  release) TASK=assembleRelease ;;
  *) echo "Usage: $0 [debug|release] [version]" >&2; exit 1 ;;
esac

# Version: argument, else ANDROID_VERSION_NAME, else the latest vX.Y.Z or X.Y.Z tag.
# versionCode is derived from it in app/build.gradle.kts (1.2.0 -> 10200).
VERSION=${2:-}
if [ -z "$VERSION" ]; then
  TAG=$(git describe --tags --abbrev=0 --match 'v[0-9]*.*.*' --match '[0-9]*.*.*' 2>/dev/null || true)
  VERSION=${ANDROID_VERSION_NAME:-$TAG}
fi
VERSION=${VERSION#v}
if [ -n "$VERSION" ] && ! [[ "$VERSION" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]]; then
  echo "Version must look like 1.2.3 or v1.2.3, got: $VERSION" >&2
  exit 1
fi
export ANDROID_VERSION_NAME=$VERSION
[ -n "$ANDROID_VERSION_NAME" ] && echo "Version: $ANDROID_VERSION_NAME"

./gradlew testDebugUnitTest "$TASK"

mkdir -p dist
for apk in app/build/outputs/apk/"$TYPE"/*.apk; do
  cp "$apk" dist/
  echo "APK: dist/$(basename "$apk")"
done
