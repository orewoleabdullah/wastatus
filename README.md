# Wa Status - WhatsApp Status Saver Native Android App

**Wa Status** is a high-performance, modern native Android application built in Kotlin with Jetpack Compose, Material 3, AndroidX DataStore, MediaStore APIs, and Android Storage Access Framework (SAF).

It allows users to seamlessly view, save, share, and repost WhatsApp and WhatsApp Business status photos and videos across Android 7.0 through Android 15+ (API 24 to 35+).

---

## 🌟 Key Features & Highlights

- **Dual App Support:** Instant switcher between **WhatsApp** and **WhatsApp Business**.
- **Android 11–15+ SAF Scoped Storage Compliant:** Native support for `ActivityResultContracts.OpenDocumentTree` with SAF Tree URI persistence (`takePersistableUriPermission`) and automatic revoked-grant recovery.
- **Android 7–10 Legacy Storage Fallback:** Automatic fallback for reading legacy directory structures without `FileUriExposedException` issues.
- **3-Tab Dashboard:** Categorized grid view for **Images**, **Videos**, and **Saved** items with pull-to-refresh (`PullToRefreshBox`).
- **Rich Media Grid:** High-resolution thumbnails via Coil, video frame decoding (`VideoFrameDecoder`), formatted video duration badges, and checkmark overlays for saved items.
- **Full-Screen Media Viewer:** Multi-touch pinch-to-zoom image viewer and lifecycle-aware ExoPlayer video player (auto-pauses on backgrounding/swipe to prevent audio leaks).
- **Multi-Select & Batch Save:** Long-press grid items to enter multi-select mode and batch save selected items directly to gallery.
- **Gallery MediaStore Engine:** Atomically saves images to `Pictures/StatusSaver` and videos to `Movies/StatusSaver` using `IS_PENDING` flags on Android 10+ (API 29+) to ensure gallery apps never display incomplete files.
- **Direct Repost & Share:** Private cache staging via `FileProvider` (`content://com.abdullah.wastatus.fileprovider/`) for sharing media to WhatsApp or any external app.

---

## 🛠 Tech Stack & Architecture

- **Language:** Kotlin 2.1.0
- **UI Toolkit:** Jetpack Compose + Material 3 (Material You dynamic color scheme)
- **Build System:** Android Gradle Plugin (AGP) 9.5.3 with AGP 9 **Built-in Kotlin**
- **Architecture:** Clean Architecture (UI -> ViewModel -> Repository -> DataSource / DataStore)
- **Asynchronous Execution:** Kotlin Coroutines (`Dispatchers.IO`) & `StateFlow`
- **Image Loading:** Coil Compose 2.7.0 + `coil-video` frame decoder
- **Video Playback:** AndroidX Media3 ExoPlayer 1.5.1
- **Storage & State Persistence:** AndroidX DataStore Preferences 1.1.2 + AndroidX DocumentFile 1.0.1

---

## 📁 Project Architecture

```text
app/src/main/java/com/abdullah/wastatus/
├── MainActivity.kt                  # Activity setup, SAF picker launcher, system bar insets
├── WaStatusApplication.kt           # Custom Application class configuring Coil VideoDecoder
├── data/
│   ├── datasource/
│   │   ├── AndroidStatusDataSource.kt  # SAF tree traversal, MediaStore saving, Metadata
│   │   └── StatusDataSource.kt         # Abstract storage data source interface
│   ├── model/
│   │   ├── StatusModel.kt              # Core StatusModel and MediaType enum
│   │   └── WhatsAppAccount.kt          # Enum for WhatsApp vs WhatsApp Business paths & URIs
│   ├── preferences/
│   │   └── PreferencesRepository.kt    # DataStore persistence for selected account and SAF URIs
│   └── repository/
│       └── StatusRepository.kt         # Repository pattern coordinating storage & prefs
└── ui/
    ├── screens/
    │   ├── PermissionScreen.kt        # SAF onboarding screen with step-by-step guidance
    │   ├── StatusDashboardScreen.kt   # Grid layout, pull-to-refresh, multi-select action bar
    │   ├── StatusSaverApp.kt          # Main scaffold, TopAppBar, account switcher, tabs
    │   └── StatusViewerScreen.kt      # Pager viewer, pinch-zoom images & ExoPlayer videos
    ├── theme/
    │   └── Theme.kt                   # Material 3 color schemes and dynamic styling
    └── viewmodel/
        ├── StatusUiState.kt           # Immutable UI states and one-off event channels
        └── StatusViewModel.kt         # StateFlow ViewModel managing state & business logic
```

---

## 🚀 Building & Running

### Requirements
- **Android Studio:** 2024.1+ (Ladybug / Meerkat / 2026.x+)
- **JDK:** 17+ (Bundled Android Studio JetBrains Runtime recommended)
- **Compile & Target SDK:** 35 (Android 15)
- **Min SDK:** 24 (Android 7.0)

### Build Commands (PowerShell / Terminal)

```powershell
# Compile Debug APK
.\gradlew.bat :app:assembleDebug

# Compile Minified Release APK
.\gradlew.bat :app:assembleRelease
```

The compiled APKs will be located in:
- Debug: `app/build/outputs/apk/debug/app-debug.apk`
- Release: `app/build/outputs/apk/release/app-release-unsigned.apk`

---

## 🔒 Permissions & Security

1. **Android 11+ (API 30+):** No broad storage permission is needed. Folder access is granted specifically to the `.Statuses` directory via SAF tree URI and persisted securely with `takePersistableUriPermission`.
2. **Android 10 & below (API 24-29):** Restricted `READ_EXTERNAL_STORAGE` (maxSdkVersion="32") and `WRITE_EXTERNAL_STORAGE` (maxSdkVersion="29").
3. **Package Visibility:** `<queries>` declarations for `com.whatsapp` and `com.whatsapp.w4b` allow intent queries and direct reposting on Android 11+.
4. **File Sharing Security:** Media sharing is performed using `FileProvider` with temporary read-only content URIs (`grantUriPermissions="true"`). `Internet` permission is not requested—all status processing is 100% local on device.

---

## 📄 License

This project is licensed under the MIT License.
