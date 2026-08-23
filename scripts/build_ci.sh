#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# G Thang — CI Gradle Builder & Artifact Validator
# ==============================================================================

echo ">>> [G Thang] Starting Gradle Build Process..."

# Ensure debug.keystore exists for signing debug builds if needed
if [ ! -f "debug.keystore" ]; then
    echo ">>> [G Thang] Generating local/CI debug.keystore..."
    keytool -genkey -v -keystore debug.keystore -storepass android -alias androiddebugkey -keypass android -keyalg RSA -keysize 2048 -validity 10000 -dname "CN=Android Debug,O=Android,C=US" || true
fi

# Execute Gradle build using gradle CLI or wrapper if available
if command -v gradle &>/dev/null; then
    gradle clean :app:assembleDebug --stacktrace
elif [ -f "./gradlew" ] && [ -f "gradle/wrapper/gradle-wrapper.jar" ]; then
    chmod +x ./gradlew
    ./gradlew clean :app:assembleDebug --stacktrace
else
    echo "[ERROR] No valid gradle toolchain or gradlew wrapper found."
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

# Verify compiled classes integrity inside APK via python
python3 - << 'EOF'
import sys, zipfile, glob

apks = glob.glob('app/build/outputs/apk/debug/*.apk') + glob.glob('.build-outputs/*.apk')
if not apks:
    print("[ERROR] No APK found for verification!")
    sys.exit(1)

target_apk = apks[0]
print(f">>> [G Thang] Performing Bytecode & Asset Verification on: {target_apk}")

with zipfile.ZipFile(target_apk, 'r') as z:
    names = set(z.namelist())
    
    # 1. Verify xposed_init
    if 'assets/xposed_init' not in names:
        print("[ERROR] assets/xposed_init is missing from APK!")
        sys.exit(1)
        
    xposed_content = z.read('assets/xposed_init').decode('utf-8', errors='ignore').strip()
    if xposed_content != 'com.example.vcam.GThangXposedHook':
        print(f"[ERROR] assets/xposed_init has unexpected content: '{xposed_content}'")
        sys.exit(1)
    print(f" -> [OK] assets/xposed_init verified: {xposed_content}")

    # 2. Verify DEX archives and symbols
    dex_files = [n for n in names if n.startswith('classes') and n.endswith('.dex')]
    if not dex_files:
        print("[ERROR] No DEX files found in APK!")
        sys.exit(1)
    print(f" -> [OK] Found {len(dex_files)} DEX file(s): {dex_files}")

    all_dex_data = b"".join(z.read(dex) for dex in dex_files)
    required_symbols = [
        b"GThangXposedHook",
        b"GThangHookBridge",
        b"GThangVideoEngine",
        b"GThangConfig",
        b"GThangConfigManager",
        b"g_thang_config.json",
        b"RTSP_STREAM"
    ]
    
    for symbol in required_symbols:
        if symbol not in all_dex_data:
            print(f"[ERROR] Required symbol '{symbol.decode()}' not found in DEX bytecodes!")
            sys.exit(1)
        print(f" -> [OK] Verified DEX class/symbol: {symbol.decode()}")

print(">>> [G Thang] All Bytecode and Architecture Verifications PASSED!")
EOF

echo "======================================================================"


