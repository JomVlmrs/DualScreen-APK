#!/usr/bin/env bash
set -euo pipefail

echo "=== DualScreen Codespace APK Builder & Release Publisher ==="

ROOT_DIR="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT_DIR"

# 1. Ensure Java 17+ is available (required for Gradle 9 / AGP 9)
JAVA_MAJOR=0
if command -v java >/dev/null 2>&1; then
  JAVA_MAJOR="$(java -version 2>&1 | awk -F'[\".]' '/version/ {print ($2=="1"?$3:$2); exit}' || echo 0)"
fi
if [ "${JAVA_MAJOR:-0}" -lt 17 ]; then
  echo "Installing OpenJDK 21..."
  sudo apt-get update -y && sudo apt-get install -y openjdk-21-jdk unzip curl
  export JAVA_HOME="$(dirname "$(dirname "$(readlink -f "$(command -v javac)")")")"
  export PATH="$JAVA_HOME/bin:$PATH"
fi

# 2. Ensure Android SDK + accepted licenses exist (Codespaces doesn't preinstall Android SDK)
SDK_DIR="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/android-sdk}}"
mkdir -p "$SDK_DIR/cmdline-tools" "$SDK_DIR/licenses"

if [ ! -x "$SDK_DIR/cmdline-tools/latest/bin/sdkmanager" ]; then
  echo "Installing Android SDK Command-Line Tools into $SDK_DIR..."
  TMP_ZIP="$(mktemp /tmp/cmdline-tools-XXXXXX.zip)"
  curl -fsSL "https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip" -o "$TMP_ZIP"
  TMP_DIR="$(mktemp -d /tmp/cmdline-unpack-XXXXXX)"
  unzip -q "$TMP_ZIP" -d "$TMP_DIR"
  rm -rf "$SDK_DIR/cmdline-tools/latest"
  mv "$TMP_DIR/cmdline-tools" "$SDK_DIR/cmdline-tools/latest"
  rm -rf "$TMP_ZIP" "$TMP_DIR"
fi

export ANDROID_HOME="$SDK_DIR"
export ANDROID_SDK_ROOT="$SDK_DIR"
export PATH="$SDK_DIR/cmdline-tools/latest/bin:$SDK_DIR/platform-tools:$PATH"

printf "\n24333f8a63b6825ea9c5514f83c2829b004d1fee\n8933bad161af4178b1185d1a37fbf41ea5269c55\nd56f5187479451eabf01fb78af6dfcb131a6481e\n" > "$SDK_DIR/licenses/android-sdk-license"
printf "\n84831b9409646a918e30573bab4c9c91346d8abd\n" > "$SDK_DIR/licenses/android-sdk-preview-license"
yes | sdkmanager --sdk_root="$SDK_DIR" --licenses >/dev/null 2>&1 || true
sdkmanager --sdk_root="$SDK_DIR" "platform-tools" "platforms;android-37" || true

# 3. Ensure debug.keystore exists
if [ -f debug.keystore.base64 ] && [ ! -s debug.keystore ]; then
  tr -d '\r\n' < debug.keystore.base64 | base64 -d > debug.keystore || rm -f debug.keystore
fi
if [ ! -s debug.keystore ]; then
  echo "Generating debug.keystore..."
  keytool -genkeypair -v \
    -keystore debug.keystore \
    -storepass android \
    -alias androiddebugkey \
    -keypass android \
    -keyalg RSA -keysize 2048 -validity 10000 \
    -dname "CN=Android Debug,O=Android,C=US"
fi

# 4. Build APK (retry until success, tuned for Codespace RAM)
chmod +x gradlew
APK_PATH="app/build/outputs/apk/debug/app-debug.apk"
for attempt in 1 2 3; do
  echo "Building APK (attempt $attempt/3)..."
  if ./gradlew :app:assembleDebug --no-daemon --stacktrace \
      -Dorg.gradle.jvmargs="-Xmx2g -XX:MaxMetaspaceSize=768m -Dfile.encoding=UTF-8" \
      -Dorg.gradle.workers.max=2; then
    break
  fi
  if [ "$attempt" -eq 3 ]; then
    echo "ERROR: APK build failed after 3 attempts."
    exit 1
  fi
  sleep 4
done

if [ ! -s "$APK_PATH" ]; then
  echo "ERROR: Built APK not found at $APK_PATH"
  exit 1
fi

cp "$APK_PATH" DualScreen-latest.apk
echo "SUCCESS: Built DualScreen-latest.apk ($(du -h DualScreen-latest.apk | cut -f1))"

# 5. Force-publish APK to GitHub Releases
if ! command -v gh >/dev/null 2>&1; then
  echo "GitHub CLI (gh) not found. DualScreen-latest.apk is ready in $ROOT_DIR/DualScreen-latest.apk"
  exit 0
fi

TAG="latest"
echo "Publishing DualScreen-latest.apk to GitHub Release '$TAG'..."
if gh release view "$TAG" >/dev/null 2>&1; then
  gh release upload "$TAG" DualScreen-latest.apk --clobber
else
  gh release create "$TAG" DualScreen-latest.apk \
    --title "DualScreen Latest APK" \
    --notes "Built from Codespace."
fi

echo "Done! Download DualScreen-latest.apk from your repository's Releases page."
