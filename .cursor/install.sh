#!/usr/bin/env bash
# Idempotent Cloud Agent setup for the Postoperative ePROM Recorder Android app.
# Installs the Android SDK (command-line tools, platform, build-tools) if missing
# and warms the Gradle dependency cache. Safe to run repeatedly.
set -euo pipefail

ANDROID_SDK_ROOT="${ANDROID_SDK_ROOT:-$HOME/android-sdk}"
CMDLINE_TOOLS_VERSION="13114758"
CMDLINE_TOOLS_ZIP_URL="https://dl.google.com/android/repository/commandlinetools-linux-${CMDLINE_TOOLS_VERSION}_latest.zip"

# Compile/target SDK and build-tools required by app/build.gradle.kts.
PLATFORM="platforms;android-35"
BUILD_TOOLS="build-tools;35.0.0"
PLATFORM_TOOLS="platform-tools"

log() { printf '\n[install] %s\n' "$*"; }

# The app is built for a Korean hospital (SNUBH) and derives all clock/quiet-hours
# logic from ZoneId.systemDefault(). Pin the VM timezone to Asia/Seoul so runtime,
# builds, and the JVM/Robolectric unit tests behave like production. Idempotent.
ensure_timezone() {
  local tz="Asia/Seoul"
  if [ "$(cat /etc/timezone 2>/dev/null)" = "$tz" ]; then
    log "Timezone already set to $tz"
    return 0
  fi
  if [ ! -e "/usr/share/zoneinfo/$tz" ]; then
    log "Zoneinfo for $tz not found; skipping timezone pin"
    return 0
  fi
  log "Setting VM timezone to $tz"
  sudo ln -sf "/usr/share/zoneinfo/$tz" /etc/localtime
  echo "$tz" | sudo tee /etc/timezone >/dev/null
}

install_cmdline_tools() {
  local latest_dir="$ANDROID_SDK_ROOT/cmdline-tools/latest"
  if [ -x "$latest_dir/bin/sdkmanager" ]; then
    log "Android command-line tools already present at $latest_dir"
    return 0
  fi

  log "Installing Android command-line tools into $ANDROID_SDK_ROOT"
  mkdir -p "$ANDROID_SDK_ROOT/cmdline-tools"
  local tmp_zip
  tmp_zip="$(mktemp --suffix=.zip)"
  curl -fsSL "$CMDLINE_TOOLS_ZIP_URL" -o "$tmp_zip"

  local tmp_extract
  tmp_extract="$(mktemp -d)"
  unzip -q "$tmp_zip" -d "$tmp_extract"
  # The zip extracts to a top-level "cmdline-tools" dir; place it as ".../latest".
  rm -rf "$latest_dir"
  mv "$tmp_extract/cmdline-tools" "$latest_dir"
  rm -rf "$tmp_zip" "$tmp_extract"
}

install_sdk_packages() {
  local sdkmanager="$ANDROID_SDK_ROOT/cmdline-tools/latest/bin/sdkmanager"

  # Accept licenses idempotently. `yes |` receives SIGPIPE when sdkmanager
  # closes stdin, so guard the pipeline from `set -o pipefail` aborting us.
  log "Accepting Android SDK licenses"
  yes | "$sdkmanager" --sdk_root="$ANDROID_SDK_ROOT" --licenses >/dev/null 2>&1 || true

  log "Ensuring SDK packages: $PLATFORM_TOOLS, $PLATFORM, $BUILD_TOOLS"
  "$sdkmanager" --sdk_root="$ANDROID_SDK_ROOT" \
    "$PLATFORM_TOOLS" "$PLATFORM" "$BUILD_TOOLS" >/dev/null
}

write_local_properties() {
  local props="$(dirname "$0")/../local.properties"
  # local.properties is git-ignored; point Gradle at the SDK for this checkout.
  echo "sdk.dir=$ANDROID_SDK_ROOT" > "$props"
  log "Wrote $(readlink -f "$props") -> sdk.dir=$ANDROID_SDK_ROOT"
}

warm_gradle() {
  local project_root
  project_root="$(cd "$(dirname "$0")/.." && pwd)"
  # A full assembleDebug warms every dependency and lets the Android Gradle
  # Plugin auto-provision any extra build-tools it needs, so later builds and
  # tests run from a warm cache. Tests are intentionally NOT run here (they
  # write sample export files into the tracked docs/ tree).
  log "Warming Gradle cache (assembleDebug)"
  ( cd "$project_root" && ANDROID_SDK_ROOT="$ANDROID_SDK_ROOT" ANDROID_HOME="$ANDROID_SDK_ROOT" \
      bash ./gradlew --no-daemon --console=plain assembleDebug >/dev/null )
}

ensure_timezone
install_cmdline_tools
install_sdk_packages
write_local_properties
warm_gradle

log "Setup complete. ANDROID_SDK_ROOT=$ANDROID_SDK_ROOT"
