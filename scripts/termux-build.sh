#!/data/data/com.termux/files/usr/bin/bash
# Termux bootstrap and build helper for the Android project.
set -euo pipefail

PROJECT_DIR="$(CDPATH= cd -- "$(dirname -- "$0")/.." && pwd)"
SDK_ROOT="${ANDROID_HOME:-${ANDROID_SDK_ROOT:-$HOME/Android/Sdk}}"
CMDLINE_TOOLS="$SDK_ROOT/cmdline-tools/latest"
SDK_MANAGER="$CMDLINE_TOOLS/bin/sdkmanager"
GRADLE_VERSION="8.11.1"

fail() {
    printf '%s\n' "error: $*" >&2
    exit 1
}

require_termux() {
    command -v pkg >/dev/null 2>&1 || fail "this helper must run in Termux"
}

configure_local_properties() {
    local props="$PROJECT_DIR/local.properties"
    # Java Properties uses the last value for a repeated key, so this preserves
    # optional local signing entries while overriding only the machine SDK path.
    printf '\nsdk.dir=%s\n' "$SDK_ROOT" >> "$props"
}

install_cmdline_tools() {
    [ -x "$SDK_MANAGER" ] && return
    mkdir -p "$SDK_ROOT/cmdline-tools"
    local archive="$PREFIX/tmp/commandlinetools-linux.zip"
    curl -fL --retry 3 -o "$archive" \
        "https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip"
    local staging="$SDK_ROOT/cmdline-tools/.download"
    rm -rf "$staging" "$CMDLINE_TOOLS"
    mkdir -p "$staging"
    unzip -q "$archive" -d "$staging"
    mv "$staging/cmdline-tools" "$CMDLINE_TOOLS"
    rm -rf "$staging" "$archive"
}

install_sdk() {
    install_cmdline_tools
    # sdkmanager exits after all prompts while yes receives SIGPIPE. Preserve
    # the sdkmanager status instead of letting pipefail treat that as failure.
    set +e
    yes | "$SDK_MANAGER" --sdk_root="$SDK_ROOT" --licenses >/dev/null
    local sdkmanager_status=${PIPESTATUS[1]}
    set -e
    [ "$sdkmanager_status" -eq 0 ] || fail "Android SDK license acceptance failed"
    "$SDK_MANAGER" --sdk_root="$SDK_ROOT" \
        "platform-tools" "platforms;android-36" "build-tools;36.0.0"
}

install_wrapper() {
    [ -f "$PROJECT_DIR/gradlew" ] && [ -f "$PROJECT_DIR/gradle/wrapper/gradle-wrapper.jar" ] && return
    local archive="$PREFIX/tmp/gradle-${GRADLE_VERSION}-bin.zip"
    local unpack="$PREFIX/tmp/gradle-${GRADLE_VERSION}"
    curl -fL --retry 3 -o "$archive" \
        "https://services.gradle.org/distributions/gradle-${GRADLE_VERSION}-bin.zip"
    rm -rf "$unpack"
    unzip -q "$archive" -d "$PREFIX/tmp"
    "$PREFIX/tmp/gradle-${GRADLE_VERSION}/bin/gradle" -p "$PROJECT_DIR" wrapper --gradle-version "$GRADLE_VERSION"
    rm -rf "$unpack" "$archive"
}

setup() {
    require_termux
    pkg install -y openjdk-17 aapt2 curl unzip
    export JAVA_HOME="$PREFIX/lib/jvm/java-17-openjdk"
    export PATH="$JAVA_HOME/bin:$PATH"
    install_sdk
    configure_local_properties
    install_wrapper
    printf '%s\n' "Termux Android build environment is ready."
}

gradle() {
    [ -f "$PROJECT_DIR/gradlew" ] || fail "Gradle wrapper is missing; run: $0 setup"
    command -v java >/dev/null 2>&1 || fail "JDK 17 is missing; run: $0 setup"
    command -v aapt2 >/dev/null 2>&1 || fail "aapt2 is missing; run: $0 setup"
    [ -d "$SDK_ROOT/platforms/android-36" ] || fail "Android Platform 36 is missing; run: $0 setup"
    export JAVA_HOME="${JAVA_HOME:-$PREFIX/lib/jvm/java-17-openjdk}"
    export ANDROID_HOME="$SDK_ROOT"
    export ANDROID_SDK_ROOT="$SDK_ROOT"
    # Keep wrapper distributions out of $PREFIX/tmp, which Termux may clean.
    export GRADLE_USER_HOME="$HOME/.gradle"
    sh "$PROJECT_DIR/gradlew" --no-daemon \
        -Pandroid.aapt2FromMavenOverride="$(command -v aapt2)" "$@"
}

case "${1:-help}" in
    setup) setup ;;
    debug) gradle assembleDebug ;;
    release) gradle assembleRelease ;;
    copy-debug) gradle copyDebugToDownloads ;;
    copy-release) gradle copyReleaseToDownloads ;;
    clean) gradle clean ;;
    *)
        printf '%s\n' "Usage: $0 {setup|debug|release|copy-debug|copy-release|clean}"
        ;;
esac
