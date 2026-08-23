#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# G Thang — CI Gradle Builder & Artifact Validator
# ==============================================================================

echo ">>> [G Thang] Starting Gradle Build Process..."

# Ensure debug.keystore exists for signing debug builds
if [ ! -f "debug.keystore" ]; then
    echo ">>> [G Thang] Generating local/CI debug.keystore..."
    keytool -genkey -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US" || true
fi

# Execute Gradle build
if command -v ./gradlew &>/dev/null; then
    ./gradlew clean :app:assembleDebug --stacktrace
elif command -v gradle &>/dev/null; then
    gradle clean :app:assembleDebug --stacktrace
else
    echo "[ERROR] No gradle or gradlew wrapper found."
    exit 1
fi

echo ">>> [G Thang] Verifying build output artifacts..."

APK_OUTPUT=$(find app/build/outputs/apk .build-outputs -name "*.apk" 2>/dev/null | sort -u || true)

if [ -z "$APK_OUTPUT" ]; then
    echo "======================================================================"
    echo " [FATAL ERROR] Expected APK output artifact was NOT found!"
    echo " Build failed to generate valid G Thang APK."
    echo "======================================================================"
    exit 1
fi

echo ">>> [SUCCESS] Generated G Thang APK(s):"
echo "$APK_OUTPUT"

# Verify compiled classes integrity inside APK
echo ">>> [G Thang] Verifying compilation of RTSP and Camera Hooking bytecode..."
for apk in $APK_OUTPUT; do
    echo "Checking APK: $apk"
    if unzip -l "$apk" | grep "assets/xposed_init" > /dev/null; then
        echo " -> [OK] assets/xposed_init found in $apk"
    else
        echo " -> [ERROR] assets/xposed_init missing from $apk!"
        exit 1
    fi
    if unzip -l "$apk" | grep "classes.*dex" > /dev/null; then
        echo " -> [OK] DEX bytecode archive(s) present in $apk"
    else
        echo " -> [ERROR] No DEX classes found in $apk!"
        exit 1
    fi
done

echo "======================================================================"

