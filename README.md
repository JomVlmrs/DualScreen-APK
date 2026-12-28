# DualScreen Studio

**OBS-Inspired Mobile Screen Recorder & Broadcast Studio for Android**

[![Android](https://img.shields.io/badge/Android-API%2024%E2%80%9337-3DDC84?logo=android&logoColor=white)](https://developer.android.com)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.4.21-7F52FF?logo=kotlin&logoColor=white)](https://kotlinlang.org)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Gradle](https://img.shields.io/badge/Gradle-9.3.1-02303A?logo=gradle&logoColor=white)](https://gradle.org)
[![OBS Compatible](https://img.shields.io/badge/OBS%20Studio-WebSocket%20v5%20%7C%20JSON%20%7C%20.zip-302E31?logo=obsstudio&logoColor=white)](https://obsproject.com)

DualScreen brings real **OBS Studio** production mechanics—Scenes, Layered Sources, Studio Mode (Preview/Program), Multi-Bus Audio Mixing, Hardware Hotkeys, OpenGL Color Shaders, and `.zip` Plugin Management—into a responsive Jetpack Compose Android recorder built for **YouTube storytelling creators, mobile gamers, and tutorial producers**.

---

## Key Features

### 1. OBS Studio Stage, Scenes & Layered Sources
- **Zero-Friction Start**: Automatically seeds a default **Mobile Screen** scene (`Display Capture`) on first launch and renders a **Direct Mobile Capture** stage preview even if all scenes are cleared.
- **Single & Studio Mode**: Toggle between a single live stage or side-by-side **Preview / Program** monitors with `Cut`, `Fade`, `Slide`, and `Zoom` scene transitions.
- **Interactive Canvas Compositor**: Layer `Display Capture`, `CameraX Facecam PIP`, `Image Overlays`, `Text Banners`, `Clock`, `Color Backdrop`, and `Live Audio Bars`—with drag-and-drop positioning, corner resize handles, scroll-wheel scaling, magnetic center/edge snapping, lock toggles, and z-order stacking.
- **Hardware-Accelerated OpenGL ES 2.0 Pipeline** (`GlSceneCompositor`): Real-time surface composition with per-source opacity, chroma-key attenuation, brightness/contrast, and global shader LUT + vignette grading rendered straight into the MP4 encoder.

### 2. Storytelling Audio Engine & Cutscene Mic Control
- **True Live Mic Mute**: Hardware-enforced microphone muting across both recording and idle preview meters—accessible from the one-tap **Transport Deck**, the draggable **Floating Cutscene Pill**, paired **Mouse/Keyboard Hotkeys**, or synced **OBS WebSocket**.
- **Multi-Bus Audio Mixer**: Independent **Microphone**, **Internal Game Audio**, and **Master** buses with live peak/dB VU meters, Noise Gate, Compressor, Limiter, Mono Downmix, and Sync Offset controls.
- **External Microphone Auto-Detection**: Automatically detects and prioritizes wired headsets, USB-C mics, and Bluetooth audio inputs (`AudioMeterManager`).
- **Built-In Broadcast DSP Plugins**:
  - **80Hz High-Pass Filter** — eliminates handling thumps and low-frequency rumble.
  - **Voice Clarity EQ** — adds vocal presence clarity for commentary and narration.
  - **Storytelling Auto-Duck (-8 dB)** — smoothly ducks internal game audio while you speak and restores it between lines.

### 3. OBS Plugin Ecosystem & Automatic `.zip` Installer
Open the **Plugins** dock or top-bar manager to install portable OBS assets or link directly with desktop OBS Studio:
- **Automatic `.zip` Plugin Manager**: Upload any `.zip` archive via Android's system file picker (no storage permissions required). DualScreen automatically validates paths, parses `manifest.json` / `plugin.json`, imports OBS `.json` scene collections, extracts `.cube` 3D LUT color grades and `PNG`/`JPG`/`WebP` overlay graphics, and skips desktop binaries (`.dll`, `.so`, `.dylib`, `.exe`, `.dex`, `.jar`) for Google Play security compliance.
- **OpenGL Shader LUTs & Vignette**: Switch live between `Natural`, `YouTube Pop`, `Cinematic Warm`, `Story Noir`, and `Crisp Daylight`, plus adjustable radial cinema vignette (`0%–75%`).
- **Portable OBS Scene Collections (`.json`)**: Import and export OBS-compatible `.json` scene/source layouts between desktop OBS Studio and mobile.
- **OBS WebSocket v5 Bridge**: Pair with desktop OBS Studio over Wi-Fi/LAN (`ws://<host>:4455` with SHA-256 challenge/salt authentication) to sync recording triggers, live scene switches, replay buffer saves, and cutscene mic muting.

### 4. Mouse & Keyboard Peripheral Support
Connect wired or Bluetooth keyboards and mice for full desktop-style operation:
- **Custom Key & Mouse Button Binding**: Rebind any action (including side mouse buttons `Back`/`Forward`, middle click, and modifier combos like `Ctrl`/`Alt`/`Shift`).
- **Pointer Ergonomics**: Hover highlights, secondary-click context menus on stage sources/scenes, and mouse-wheel layer scaling.
- **Typing-Safe Interception**: Hotkeys pause automatically while text inputs are focused.

### 5. In-App Video Player, Dynamic Boot & Guided Exit
- **Recordings Library & In-App Player**: Browse saved MP4s in `Recordings`, preview in-app with seek scrubbing, `-5s` / `+5s` jump, mute, `0.5x–2.0x` playback speed, adaptive portrait/landscape framing, rename, delete, or share.
- **Floating Control Pill**: Draggable overlay bubble with `Auto-Hide`, `Ghost Cutscene Mic Pill`, and `Visible` modes, plus Instant **Replay Buffer** clipping and **Snapshot** capture.
- **Dynamic Boot & Exit Flows**: Interactive startup diagnostic & permission checklist, followed by a guided **Exit Permissions** prompt and graceful teardown sequence before leaving the app.

---

## Default Keyboard & Mouse Hotkeys

| Action | Default Binding | Category |
| :--- | :--- | :--- |
| Start / Stop Recording | `F9` | Recording |
| Pause / Resume Recording | `F10` | Recording |
| Replay Buffer / Save Clip | `F11` | Recording |
| Take PNG Snapshot | `F12` | Capture |
| Mute / Unmute Microphone | `Ctrl + M` | Audio |
| Toggle Floating Widget | `Ctrl + W` | Workspace |
| Toggle Dual View (Studio Mode) | `Ctrl + D` | Workspace |
| Transition Preview -> Live | `Ctrl + Space` | Scenes |
| Next / Previous Scene | `Ctrl + Right` / `Ctrl + Left` | Scenes |
| Quick Scene 1 / 2 / 3 | `F1` / `F2` / `F3` | Scenes |

---

## Packaging a `.zip` Plugin for DualScreen

Drop any combination of portable assets into a `.zip` file and upload it via **Plugins -> Upload Plugin (.zip)**:

```text
my-storytelling-pack.zip
├── manifest.json             # Optional metadata + audio DSP & shader defaults
├── scenes.json               # Optional OBS Studio / DualScreen scene collection
├── grades/
│   └── cinematic_warm.cube   # Optional 3D LUT file (auto-analyzed & registered)
└── overlays/
    ├── facecam_frame.png     # Optional transparent overlay images (PNG/JPG/WebP)
    └── lower_third.webp
```

Example `manifest.json`:

```json
{
  "name": "Storyteller Broadcast Pack",
  "version": "1.2.0",
  "author": "Creator Studio",
  "category": "OBS Bundle",
  "audio": {
    "voiceHighPassEnabled": true,
    "voiceClarityEqEnabled": true,
    "storytellingAutoDuckEnabled": true
  },
  "video": {
    "lutPreset": "CINEMATIC_WARM",
    "vignetteStrength": 0.25
  }
}
```

---

## Architecture & Project Structure

DualScreen follows an **MVVM + Repository** architecture using Kotlin Coroutines, StateFlow, Room, DataStore, and Jetpack Compose:

```text
app/src/main/java/com/example/
├── capture/
│   ├── CaptureStateHolder.kt        # Shared live recording, audio meter & shader state
│   ├── DeviceCapabilities.kt        # Hardware codec inspection & Redmi Note 12 safe preset
│   ├── DualScreenCaptureService.kt  # Foreground MediaProjection + Microphone service
│   ├── FloatingWidgetService.kt     # Draggable overlay pill & cutscene mic controller
│   ├── GlSceneCompositor.kt         # OpenGL ES 2.0 multi-layer + LUT/vignette renderer
│   ├── MediaCodecRecorderEngine.kt  # Hardware H.264/AAC encoder + Audio DSP & Auto-Duck
│   └── AudioMeterManager.kt         # Pre-record mic metering & USB/BT device detection
├── plugins/
│   ├── ObsPluginModels.kt           # LUT presets, DSP/shader config & WebSocket runtime state
│   ├── ObsPluginBridge.kt           # obs-websocket v5 OkHttp client & OBS JSON codec
│   └── ObsZipPluginManager.kt       # SAF .zip extractor, .cube LUT parser & registry manager
├── input/
│   ├── HotkeyModels.kt              # Key/mouse binding serialization & focus-safe capture bridge
│   └── InputPeripheralManager.kt    # Hot-plug detection for external keyboards & mice
├── data/
│   ├── DualScreenDatabase.kt        # Room DB (Scenes, Sources, AudioChannels, Recordings)
│   ├── StudioPreferencesRepository.kt # DataStore settings, hotkeys & plugin configuration
│   └── StudioRepository.kt          # Scene/source CRUD, MediaStore sync & OBS JSON import
└── ui/
    ├── StudioViewModel.kt           # Unified state holder & service/plugin orchestrator
    ├── screens/                     # StudioScreen, RecorderToolsPanels, RecordingsScreen, SettingsScreen
    ├── components/                  # MonitorCanvas, ObsPluginsPanel, VideoPreviewDialog, Boot & Exit UI
    └── theme/                       # Material 3 dark broadcast studio theme & typography
```

---

## Building & Releasing

### Prerequisites
- **JDK**: 17 or 21 (`JAVA_HOME` configured)
- **Android SDK**: `compileSdk` / `targetSdk` **37**, `minSdk` **24**
- **Gradle**: `9.3.1` (via `./gradlew`)

### Local / CLI Build

```bash
chmod +x gradlew
./gradlew :app:assembleDebug
```

The debug APK is generated at `app/build/outputs/apk/debug/app-debug.apk`.

### GitHub Codespaces One-Command Build & Release

Run the included helper script to install OpenJDK 21 / Android SDK 37 (if missing), build `DualScreen-latest.apk`, and optionally publish it to GitHub Releases via `gh`:

```bash
chmod +x build-and-release-apk.sh
./build-and-release-apk.sh
```

### Automated CI/CD

Pushes and `v*` tags automatically trigger [`.github/workflows/release-apk.yml`](.github/workflows/release-apk.yml), which builds `DualScreen-latest.apk`, uploads a workflow artifact, and updates the GitHub Release asset.

---

## Permissions & Privacy

| Permission | Purpose |
| :--- | :--- |
| `FOREGROUND_SERVICE` / `FOREGROUND_SERVICE_MEDIA_PROJECTION` / `FOREGROUND_SERVICE_MICROPHONE` | Reliable background screen & microphone capture on Android 10–15+ |
| `RECORD_AUDIO` | Voice narration recording, live VU meters, and Audio DSP filtering |
| `CAMERA` | Optional live Facecam picture-in-picture overlay |
| `SYSTEM_ALERT_WINDOW` | Optional floating Quick Control / Cutscene Mic Pill over games |
| `POST_NOTIFICATIONS` | Foreground recording status notification with Pause/Stop actions |
| `INTERNET` | LAN/Wi-Fi `obs-websocket v5` connection to desktop OBS Studio |
| `VIBRATE` | Subtle tactile feedback on recording/exit transitions |

> **Zero Broad Storage Permissions**: Media, `.zip` plugins, and `.json` scene collections use Android's **Photo Picker** (`PickVisualMedia`), **Storage Access Framework** (`OpenDocument` / `CreateDocument`), and scoped **MediaStore** APIs—never requesting `READ_EXTERNAL_STORAGE` or `MANAGE_EXTERNAL_STORAGE`.
