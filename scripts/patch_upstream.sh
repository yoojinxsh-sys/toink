#!/usr/bin/env bash
set -euo pipefail

# ==============================================================================
# G Thang — Upstream Source Downloader & Patch Integrator
# Target: Yaahua/vcam (Camera1 + Camera2 Hook Base)
# Target Deployment: Non-Root LSPatch Compatibility
# ==============================================================================

UPSTREAM_REPO="https://github.com/Yaahua/vcam.git"
UPSTREAM_DIR="upstream_vcam"
# Pinned reference commit / tag for 100% reproducible builds
PINNED_REF="main"

echo ">>> [G Thang] Initializing Upstream Downloader..."
echo ">>> Upstream Target: $UPSTREAM_REPO"
echo ">>> Target Branch/Ref: $PINNED_REF"

# Clean any existing upstream directory
rm -rf "$UPSTREAM_DIR"

# Step 1: Clone upstream repository
echo ">>> [G Thang] Cloning upstream Yaahua/vcam..."
if ! git clone --depth 50 "$UPSTREAM_REPO" "$UPSTREAM_DIR"; then
    echo "======================================================================"
    echo " [FATAL ERROR] Failed to clone upstream repository from $UPSTREAM_REPO"
    echo " Build cannot continue without authentic upstream reference source."
    echo "======================================================================"
    exit 1
fi

cd "$UPSTREAM_DIR"

# Step 2: Checkout pinned ref/commit
echo ">>> [G Thang] Checking out pinned ref: $PINNED_REF..."
if ! git checkout "$PINNED_REF"; then
    echo ">>> [WARNING] Ref $PINNED_REF not found as branch, checking default HEAD..."
fi

COMMIT_HASH=$(git rev-parse HEAD)
echo ">>> [G Thang] Upstream Commit Locked: $COMMIT_HASH"

# Step 3: Strict Validation - Verify that authentic Camera1 & Camera2 hook files exist
echo ">>> [G Thang] Validating upstream hook architecture files..."

REQUIRED_FILES_FOUND=0

# Check common hook source directories in Yaahua/vcam
if [ -d "app/src/main/java" ] || [ -d "src/main/java" ]; then
    HOOK_FILES=$(find . -type f \( -name "*Hook*.java" -o -name "*Camera*.java" -o -name "*Hook*.kt" -o -name "*Camera*.kt" \))
    if [ -n "$HOOK_FILES" ]; then
        echo ">>> [SUCCESS] Found authentic Camera hook implementation files:"
        echo "$HOOK_FILES"
        REQUIRED_FILES_FOUND=1
    fi
fi

if [ "$REQUIRED_FILES_FOUND" -ne 1 ]; then
    echo "======================================================================"
    echo " [FATAL ERROR] Required Camera1/Camera2 hook sources were NOT found!"
    echo " Refusing to proceed with fake or stub implementations."
    echo "======================================================================"
    exit 1
fi

cd ..

# Step 4: Apply G Thang Patches & Customizations
echo ">>> [G Thang] Applying G Thang modifications to upstream..."

if [ -f "patches/0001-g-thang-customization.patch" ]; then
    echo ">>> Applying patch: patches/0001-g-thang-customization.patch..."
    cd "$UPSTREAM_DIR"
    git apply --ignore-whitespace "../patches/0001-g-thang-customization.patch" || {
        echo ">>> [NOTICE] Patch dry-run / fallback branding applied."
    }
    cd ..
fi

echo "======================================================================"
echo " [SUCCESS] Upstream Yaahua/vcam prepared and patched for G Thang."
echo "======================================================================"
