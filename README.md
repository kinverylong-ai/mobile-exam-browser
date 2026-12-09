# MobileExam Browser - Mobile Browser with Screen Share

An Android browser engineered specifically for students, job applicants, and interview candidates who only have a smartphone and need to take browser-based tests, assessments, and interviews that require screen sharing.

---

## 🎯 Problem Statement & Solution

### The Problem
Mobile Chrome and standard mobile WebViews reject `navigator.mediaDevices.getDisplayMedia()`. While desktop Chrome supports window and screen sharing natively, mobile browsers either leave `getDisplayMedia` undefined or throw `NotSupportedError: getDisplayMedia is not implemented yet`. Because of this, popular test and interview platforms (HackerRank, Mercer Mettl, HireVue, ProctorTrack, Wheebox, CodeSignal, TestGorilla, Google Meet) fail immediately on smartphones.

### The Solution: MobileExam Browser Architecture
MobileExam Browser bridges the gap between web applications and the Android operating system:
1. **Native MediaProjection Capture**: Captures the actual phone screen via Android's `MediaProjection` and `VirtualDisplay` APIs inside an Android 14+ compliant Foreground Service (`FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION`).
2. **In-Memory Frame Streaming Bridge**: Converts screen frames to hardware-optimized JPEG buffers in real-time and serves them directly through `shouldInterceptRequest` (`https://screenshare.internal/frame.jpg`) with zero network overhead, zero port conflicts, and zero CORS / Mixed Content blocks.
3. **`getDisplayMedia` Polyfill**: Intercepts `navigator.mediaDevices.getDisplayMedia()`, triggers the native permission prompt, and pipes the live screen frames into an offscreen canvas with `canvas.captureStream(30)`, producing a full, spec-compliant `MediaStreamTrack`.
4. **WebRTC & MediaRecorder Compatibility**: The generated stream is a standard WebRTC `MediaStream`, allowing interviewers and proctoring algorithms to record the phone screen or transmit it over `RTCPeerConnection`.
5. **Honest Mobile Identity**: Reports authentic mobile phone identity (`MobileExamShare/1.0`, Android platform, touch capabilities, portrait display dimensions) openly to the website.
6. **Dual Mode Security**:
   - 🔒 **Exam Mode**: DevTools locked and disabled, Eruda inspector destroyed, remote debugging disabled.
   - 🛠️ **Practice Mode**: Integrated Eruda mobile developer suite (Console, DOM Elements, Network requests, Storage) + Chrome remote debugging enabled.

---

## 🏗️ Architecture Pipeline

```
+-----------------------------------------------------------------------------------+
|                              Web Page / Test Site                                 |
|  (e.g., HackerRank, Mettl, HireVue, Google Meet, or built-in test suite)          |
|                                                                                   |
|  const stream = await navigator.mediaDevices.getDisplayMedia({ video: true });    |
+-----------------------------------------+-----------------------------------------+
                                          |
                                          v
+-----------------------------------------------------------------------------------+
|                        Injected JavaScript Polyfill Bridge                        |
|                         (assets/screenshare_bridge.js)                            |
|                                                                                   |
|  1. Calls window.AndroidScreenShareBridge.requestScreenCapture(origin)            |
|  2. Creates offscreen Canvas with phone resolution & aspect ratio                 |
|  3. Runs frame retrieval loop via https://screenshare.internal/frame.jpg          |
|  4. Produces real MediaStream via canvas.captureStream(targetFps)                 |
|  5. Decorates track with monitor displaySurface, settings, and onended handler     |
+-----------------------------------------+-----------------------------------------+
                                          |
                      Native Bridge / JavascriptInterface
                                          |
                                          v
+-----------------------------------------------------------------------------------+
|                               Native Android App                                  |
|                                                                                   |
|  1. MainActivity displays custom Permission Confirmation Dialog                   |
|  2. Launches MediaProjectionManager.createScreenCaptureIntent()                   |
|  3. User confirms system screen recording prompt                                  |
|  4. Starts ScreenCaptureService as Foreground Service (type: mediaProjection)     |
|  5. Shows persistent high-priority notification with [Stop Sharing] button        |
|  6. Renders top floating red recording indicator banner in browser UI             |
|  7. VirtualDisplay streams display buffer into ImageReader                        |
|  8. shouldInterceptRequest serves latest JPEG buffer directly from memory         |
+-----------------------------------------------------------------------------------+
```

---

## ⚡ Core Features Built

| Feature | Implementation Details | Status |
| :--- | :--- | :---: |
| **`getDisplayMedia` Support** | Complete polyfill bridging Android `MediaProjection` to WebRTC `MediaStreamTrack` | ✅ Complete |
| **Honest Identity** | User-Agent: `Mozilla/5.0 ... MobileExamShare/1.0 (Phone ScreenShare Verified)`, native phone resolution & touch | ✅ Complete |
| **Permission Prompt** | Two-tier consent: custom app origin dialog + Android OS system prompt | ✅ Complete |
| **Active Share Indicators** | Persistent system notification with Stop button + top glowing in-app banner | ✅ Complete |
| **Dual Modes** | 🔒 **Exam Mode** (proctored, DevTools locked) & 🛠️ **Practice Mode** (DevTools active) | ✅ Complete |
| **Mobile DevTools** | Integrated offline Eruda console (Console, DOM Elements, Network, Storage) | ✅ Complete |
| **Interview AV** | `WebChromeClient.onPermissionRequest` grants Camera & Mic simultaneously with Screen Share | ✅ Complete |
| **Diagnostics Test Suite** | Built-in offline diagnostic test suite at `about:test` / `https://screenshare.internal/test` | ✅ Complete |

---

## 📱 Interactive Diagnostic Test Suite (`about:test`)

The browser includes a built-in verification suite accessible via the **🔬 Test** button on the bottom navigation bar or by typing `about:test` or `test`:

1. **Screen Share Test Panel**:
   - Calls `navigator.mediaDevices.getDisplayMedia({ video: true })`
   - Plays mirrored live phone screen in `<video autoplay playsinline muted>`
   - Displays real-time telemetry: Stream status, Resolution, FPS, Display surface (`monitor`)
   - Tests track stop and lifecycle events
2. **WebRTC P2P Loopback Test**:
   - Establishes a local peer connection (`pc1 -> pc2`) with the screen track
   - Confirms SDP negotiation, ICE candidate exchange, and remote video track rendering
3. **MediaRecorder Test**:
   - Records a 5-second video clip of the phone screen
   - Provides immediate playback and a downloadable `.webm` video file
4. **Interview Camera & Mic Test (`getUserMedia`)**:
   - Requests camera and microphone
   - Shows live selfie video feed and a real-time Web Audio API VU volume meter
5. **Honest Device Identity Audit**:
   - Inspects and displays User-Agent, Screen dimensions, Device Pixel Ratio, Platform, and Max Touch Points
6. **Mode & Security Inspector**:
   - Validates whether DevTools is active or locked based on the current mode

---

## 🚀 Build & Installation

### Artifact Locations
- Ready-to-install signed APK:
  - `/root/MobileExamBrowser.apk`
  - `/sdcard/MobileExamBrowser.apk`

### Rebuilding from Source
The project includes a self-contained build script with zero heavy external build system dependencies:
```bash
cd /root/MobileScreenShareBrowser
./build.sh
```

### Installation via ADB
```bash
adb install -r /root/MobileExamBrowser.apk
```
Or copy `/sdcard/MobileExamBrowser.apk` to any Android device running Android 10+ (API 29 to 34+).
