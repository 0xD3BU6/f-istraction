#!/usr/bin/env bash
# Builds a signed release APK of f-istraction into dist/.
#
# Usage:
#   ./build-release.sh                 build only
#   ./build-release.sh --install       build, then install on the connected phone (keeps app data)
#   ./build-release.sh --install --replace-debug
#                                      uninstall a debug build first (DELETES its data), then install
#   ./build-release.sh --skip-tests    don't run the unit tests first
#
# Environment (all optional):
#   ANDROID_HOME     Android SDK to use. If none is found, one is installed into $FISTRACTION_SDK.
#   FISTRACTION_SDK  Where to install the SDK if needed (default: ~/Android/Sdk).
#   JAVA_HOME        JDK 17-21. Detected automatically if unset.
#   ANDROID_SERIAL   Which phone to install on when several are connected.
#
# First run creates a signing key in ~/.f-istraction/ and keystore.properties in this folder.
# Back both up: Android only accepts updates signed with the same key.
set -euo pipefail

ROOT="$(cd "$(dirname "${BASH_SOURCE[0]}")" && pwd)"
cd "$ROOT"

INSTALL=0
REPLACE_DEBUG=0
RUN_TESTS=1
for arg in "$@"; do
    case "$arg" in
        --install) INSTALL=1 ;;
        --replace-debug) REPLACE_DEBUG=1 ;;
        --skip-tests) RUN_TESTS=0 ;;
        -h|--help) sed -n '2,20p' "$0"; exit 0 ;;
        *) echo "Unknown option: $arg (see --help)" >&2; exit 2 ;;
    esac
done

info() { printf '\033[1;35m==>\033[0m %s\n' "$*"; }
warn() { printf '\033[1;33mwarning:\033[0m %s\n' "$*" >&2; }
die()  { printf '\033[1;31merror:\033[0m %s\n' "$*" >&2; exit 1; }

# --- JDK ---------------------------------------------------------------------
java_major() { "$1/bin/java" -version 2>&1 | sed -n 's/.*version "\([0-9]*\).*/\1/p' | head -1; }
if [[ -n "${JAVA_HOME:-}" ]]; then
    v="$(java_major "$JAVA_HOME" || true)"
    [[ "$v" -ge 17 && "$v" -le 21 ]] 2>/dev/null || die "JAVA_HOME ($JAVA_HOME) is JDK '$v'; need 17-21."
else
    for c in /usr/lib/jvm/java-21-openjdk-amd64 /usr/lib/jvm/java-17-openjdk-amd64 /usr/lib/jvm/java-21-openjdk /usr/lib/jvm/java-17-openjdk \
             "$HOME/Tool/android-studio/jbr" /opt/android-studio/jbr; do
        if [[ -x "$c/bin/java" ]]; then
            v="$(java_major "$c")"
            if [[ "$v" -ge 17 && "$v" -le 21 ]]; then JAVA_HOME="$c"; break; fi
        fi
    done
    [[ -n "${JAVA_HOME:-}" ]] || die "No JDK 17-21 found. Install openjdk-21-jdk or set JAVA_HOME."
fi
export JAVA_HOME
info "JDK: $JAVA_HOME ($(java_major "$JAVA_HOME"))"

# --- Android SDK -------------------------------------------------------------
sdk_ok() { [[ -d "$1/platforms/android-36" && -d "$1/build-tools" ]]; }
SDK=""
for c in "${ANDROID_HOME:-}" "${ANDROID_SDK_ROOT:-}" \
         "$(sed -n 's/^sdk\.dir=//p' local.properties 2>/dev/null || true)" \
         "${FISTRACTION_SDK:-}" "$HOME/Android/Sdk" /tmp/android-sdk; do
    if [[ -n "$c" ]] && sdk_ok "$c"; then SDK="$c"; break; fi
done
if [[ -z "$SDK" ]]; then
    SDK="${FISTRACTION_SDK:-$HOME/Android/Sdk}"
    info "No Android SDK with platform 36 found. Installing one into $SDK (about 500 MB)."
    mkdir -p "$SDK/cmdline-tools"
    if [[ ! -x "$SDK/cmdline-tools/latest/bin/sdkmanager" ]]; then
        tmp="$(mktemp -d)"
        curl -fSL -o "$tmp/clt.zip" https://dl.google.com/android/repository/commandlinetools-linux-13114758_latest.zip
        unzip -q "$tmp/clt.zip" -d "$tmp"
        rm -rf "$SDK/cmdline-tools/latest"
        mv "$tmp/cmdline-tools" "$SDK/cmdline-tools/latest"
        rm -rf "$tmp"
    fi
    yes | "$SDK/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK" --licenses >/dev/null || true
    "$SDK/cmdline-tools/latest/bin/sdkmanager" --sdk_root="$SDK" "platforms;android-36" "build-tools;36.0.0" "platform-tools" >/dev/null
fi
export ANDROID_HOME="$SDK"
# Gradle reads the SDK path from local.properties (git-ignored).
if ! grep -qx "sdk.dir=$SDK" local.properties 2>/dev/null; then
    { grep -v '^sdk\.dir=' local.properties 2>/dev/null || true; echo "sdk.dir=$SDK"; } > local.properties.tmp
    mv local.properties.tmp local.properties
fi
info "Android SDK: $SDK"

# --- Disk space --------------------------------------------------------------
free_mb="$(df -Pm "$ROOT" | awk 'NR==2 {print $4}')"
if [[ "$free_mb" -lt 1000 ]]; then
    warn "Only ${free_mb} MB free on $(df -P "$ROOT" | awk 'NR==2 {print $6}'). The build needs roughly 1 GB."
fi

# --- Signing key -------------------------------------------------------------
if [[ ! -f keystore.properties ]]; then
    KEY_DIR="$HOME/.f-istraction"
    KEYSTORE="$KEY_DIR/release.jks"
    mkdir -p "$KEY_DIR"
    chmod 700 "$KEY_DIR"
    if [[ -f "$KEYSTORE" ]]; then
        die "$KEYSTORE exists but keystore.properties is missing. Restore keystore.properties from your backup."
    fi
    info "Creating a release signing key in $KEYSTORE"
    PASS="$(head -c 24 /dev/urandom | base64 | tr -dc 'A-Za-z0-9' | head -c 28)"
    "$JAVA_HOME/bin/keytool" -genkeypair -v -keystore "$KEYSTORE" -storetype PKCS12 \
        -alias fistraction -keyalg RSA -keysize 4096 -validity 10000 \
        -storepass "$PASS" -keypass "$PASS" \
        -dname "CN=f-istraction, O=Personal" >/dev/null 2>&1
    chmod 600 "$KEYSTORE"
    umask 077
    cat > keystore.properties <<EOF
storeFile=$KEYSTORE
storePassword=$PASS
keyAlias=fistraction
keyPassword=$PASS
EOF
    chmod 600 keystore.properties
    warn "Back up $KEYSTORE and $ROOT/keystore.properties. Without them you can't install updates over this build."
fi

# --- Build -------------------------------------------------------------------
VERSION_NAME="0.1.0-$(date +%Y%m%d.%H%M)"
# Minutes since 2026-01-01: always increasing, so every build installs as an update.
VERSION_CODE=$(( ($(date +%s) - 1767225600) / 60 ))
TASKS=(:app:assembleRelease)
[[ "$RUN_TESTS" -eq 1 ]] && TASKS=(:core:test "${TASKS[@]}")

info "Building $VERSION_NAME (code $VERSION_CODE)"
./gradlew --console=plain "${TASKS[@]}" -PversionName="$VERSION_NAME" -PversionCode="$VERSION_CODE"

APK="app/build/outputs/apk/release/app-release.apk"
[[ -f "$APK" ]] || die "Build finished but $APK is missing (is it unsigned? check keystore.properties)."
mkdir -p dist
OUT="dist/f-istraction-$VERSION_NAME.apk"
cp "$APK" "$OUT"
info "Release APK: $ROOT/$OUT ($(du -h "$OUT" | cut -f1))"
echo "    sha256: $(sha256sum "$OUT" | cut -d' ' -f1)"

# --- Install -----------------------------------------------------------------
[[ "$INSTALL" -eq 1 ]] || { echo; echo "Install with: ./build-release.sh --install   (or: adb install -r $OUT)"; exit 0; }

ADB="$SDK/platform-tools/adb"
[[ -x "$ADB" ]] || ADB="$(command -v adb || true)"
[[ -n "$ADB" ]] || die "adb not found."
devices="$("$ADB" devices | awk 'NR>1 && $2=="device" {print $1}')"
[[ -n "$devices" ]] || die "No phone connected (check USB debugging and that you allowed this computer)."
if [[ -z "${ANDROID_SERIAL:-}" && "$(wc -l <<<"$devices")" -gt 1 ]]; then
    die "Several phones connected: $(tr '\n' ' ' <<<"$devices"). Set ANDROID_SERIAL=<serial>."
fi

info "Installing on ${ANDROID_SERIAL:-$devices}"
set +e
result="$("$ADB" install -r "$OUT" 2>&1)"
status=$?
set -e
if [[ $status -ne 0 && "$result" == *INSTALL_FAILED_UPDATE_INCOMPATIBLE* ]]; then
    if [[ "$REPLACE_DEBUG" -eq 1 ]]; then
        warn "Uninstalling the existing (differently signed) f-istraction. Its sessions, stats and settings are deleted."
        "$ADB" uninstall dev.fistraction >/dev/null
        result="$("$ADB" install "$OUT" 2>&1)" || die "$result"
    else
        die "The phone has a build signed with a different key (the debug build). Re-run with --install --replace-debug to remove it (this deletes its data)."
    fi
elif [[ $status -ne 0 ]]; then
    die "$result"
fi
info "Installed."
cat <<'EOF'

After a fresh install, on the phone:
  1. Open f-istraction and tap "Turn on blocker" (Accessibility → f-istraction app blocker).
     Android 13+: if it says "restricted setting", open App info → ⋮ → Allow restricted settings.
  2. Xiaomi: App info → Autostart ON, Battery saver → No restrictions.
     Vivo: Battery → allow high background power use. Any phone: lock the app in Recents.
  3. Optional: Settings → Usage access → f-istraction, for per-app time on Calendar/Stats.
EOF
