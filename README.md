# G Thang — Non-Root VCAM Engine & LSPatch Module

**G Thang** is an Android virtual camera feed injector and companion manager designed exclusively for **unrooted (non-root)** Android devices via the **LSPatch** hooking framework.

---

## 1. Architecture Overview

G Thang replaces the hardware optical camera feed inside selected target applications without modifying `/system`, without flashing Magisk/APatch/KernelSU, and without requiring root permissions.

```
+-------------------------------------------------------------+
|                      G Thang Manager                        |
|   - Toggle Virtual Camera feed (On/Off)                     |
|   - Select Video Source (Local MP4 / RTSP Stream / RTMP)    |
|   - Geometry Controls (0°, 90°, 180°, 270° & Mirror Flip)   |
|   - Real-time diagnostics & hook status probe               |
+------------------------------+------------------------------+
                               | (IPC / SharedPreferences)
                               v
+-------------------------------------------------------------+
|                   Target Application                        |
|            (Patched via LSPatch with G Thang)               |
|                                                             |
|   [Camera1 / Camera2 API Hook Layer (Xposed Interface)]     |
|   - setPreviewTexture / setPreviewDisplay                   |
|   - CameraDevice.createCaptureSession                       |
|   - ImageReader & Surface Buffer Interception               |
|                                                             |
|   [MediaPlayer / Stream Decoder] -> Injected Virtual Feed   |
+-------------------------------------------------------------+
```

---

## 2. Why Non-Root? (LSPatch Deployment Concept)

Traditional virtual camera solutions require root privileges or modifying system priv-apps. **G Thang** operates on standard, factory unrooted Android devices by leveraging **LSPatch**:

1. **Sandboxed Xposed Loader**: LSPatch embeds an Xposed API runtime loader (`lspatch.so` / `dex`) directly into the target APK.
2. **Module Embedding**: G Thang's hook bytecode is packaged into the patched target app.
3. **User-Space Interception**: When the target app calls Android's camera APIs (`android.hardware.Camera` or `android.hardware.camera2`), G Thang intercepts the preview surface and supplies frames from your configured video or network stream.

---

## 3. Upstream Dependency & Reference Base

- **Technical Reference**: [Yaahua/vcam](https://github.com/Yaahua/vcam)
- **Authentic Hooking Core**: Camera1 preview callback buffers, SurfaceTexture redirection, and Camera2 `CaptureRequest.Builder` target interception.
- **Reproducibility Guarantee**: The CI workflow downloads the upstream repository dynamically during automated builds, verifies the presence of authentic Camera1/Camera2 hook sources, and applies G Thang enhancements.

---

## 4. GitHub Actions CI Build Workflow

All release binaries are produced automatically via GitHub Actions in `.github/workflows/build.yml`:

```
[Upstream Clone] (Yaahua/vcam)
       ↓
[Integrity Check] (Fails loudly if Camera hook files are missing)
       ↓
[Patch Application] (G Thang branding & parameters)
       ↓
[Gradle Build] (Compiles APK & Module artifacts)
       ↓
[Packaging] (Generates APKs + Distribution ZIP)
       ↓
[SHA-256 Generation] (Outputs SHA256SUMS.txt)
       ↓
[Artifact Upload] (Attached to GitHub Actions Run)
```

---

## 5. Artifact Locations & Verification

### Locating Build Artifacts:
1. Navigate to the **Actions** tab in your GitHub repository.
2. Click the latest workflow run: **"G Thang CI Build & Release Pipeline"**.
3. Scroll down to the **Artifacts** section to download:
   - `g-thang-release-artifacts.zip` containing:
     - `g-thang-vcam-release.apk` (or `g-thang-vcam-debug.apk`)
     - `g-thang-bundle.zip`
     - `SHA256SUMS.txt`

### How to Verify SHA-256 Checksums:
Before installing on your physical Android device, verify integrity using your local terminal:

```bash
# Linux / macOS:
sha256sum -c SHA256SUMS.txt

# Or manual hash calculation:
sha256sum g-thang-vcam-debug.apk

# Windows PowerShell:
Get-FileHash -Algorithm SHA256 .\g-thang-vcam-debug.apk
```

Compare the computed hash against the value published in the CI workflow logs.

---

## 6. How to Deploy to Unrooted Android Phone

1. **Install G Thang**: Sideload the generated `g-thang-vcam-debug.apk` onto your unrooted Android phone.
2. **Install LSPatch**: Install the official LSPatch APK on your device.
3. **Patch Your Target App**:
   - Open LSPatch -> Tap **Manage** -> Tap **+**.
   - Select your target application (e.g., meeting/camera app).
   - Choose **Portable Mode** or **Local Mode**.
   - Add **G Thang** as the active module.
   - Tap **Start Patching**.
4. **Install Patched App**: Uninstall the stock target app, then install the newly generated patched APK.
5. **Configure Feed**:
   - Open **G Thang**.
   - Enable the master virtual camera toggle.
   - Choose your video file path or RTSP stream URL.
   - Set desired rotation angle (0°, 90°, 180°, 270°) and front camera mirror mode.
6. **Launch Target App**: Open the patched target application; the virtual video feed will replace the camera preview automatically.

---

## 7. RTSP & Network Stream Pipeline Status Matrix

The full end-to-end pipeline is structured as follows:

```
[RTSP Stream URL] 
       ↓ (1)
[Network Socket Connection] 
       ↓ (2)
[Android Hardware/Software Video Decoder (MediaPlayer/MediaCodec)] 
       ↓ (3)
[Decoded Video Frame Buffer (Surface / SurfaceTexture)] 
       ↓ (4)
[G Thang Camera Hook Interception (Camera1 / Camera2)] 
       ↓ (5)
[Patched Target Application Preview/Capture Session]
```

### Component Status Breakdown:
| Pipeline Stage | Implementation Status | Verification Status |
| :--- | :--- | :--- |
| **RTSP URL Input & Storage** | Implemented (`GThangConfigManager`, `MainActivity`) | Tested in UI & Preferences |
| **Network Permissions & Transport** | Implemented (`INTERNET`, `ACCESS_NETWORK_STATE` in Manifest) | Verified in Build |
| **RTSP Stream Decoding Engine** | Implemented (`GThangVideoEngine.playToSurface`) | Ready for LAN / RTSP Server test |
| **Stream Reconnection & Error Recovery** | Implemented (auto-retry with 3s backoff up to 5 attempts) | Ready for Network test |
| **Camera1 Hook Frame Redirection** | Implemented (`GThangXposedHook` -> `setPreviewTexture` / `setPreviewDisplay`) | Ready for physical device test |
| **Camera2 Hook Surface Ingestion** | Implemented (`GThangXposedHook` -> `CaptureRequest.Builder.addTarget`) | Ready for physical device test |
| **Primary Baseline Test Source** | Implemented (Local MP4 `/sdcard/DCIM/Camera1/virtual.mp4`) | Baseline reference |

