# Afflux

<p align="center">
  <strong>Universal Public Media Capture for Android — Video, Reels, Audio, Images &amp; Web Assets</strong>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Version-v1.0.0-10B981?style=for-the-badge" alt="Version v1.0.0" />
  <img src="https://img.shields.io/badge/Java-17%20(100%25)-ED8B00?style=for-the-badge&logo=openjdk&logoColor=white" alt="Java 17" />
  <img src="https://img.shields.io/badge/Min%20SDK-26%20(Android%208.0)-3DDC84?style=for-the-badge&logo=android&logoColor=white" alt="Min SDK 26" />
  <img src="https://img.shields.io/badge/UI-Pure%20OLED%20Dark-000000?style=for-the-badge" alt="Pure OLED Dark" />
  <img src="https://img.shields.io/badge/License-MIT-blue?style=for-the-badge" alt="MIT License" />
</p>

<p align="center">
  <a href="https://github.com/RayAashish/creativity-with-ai/releases/download/afflux-v1.0.0/Afflux.apk">
    <img src="https://img.shields.io/badge/Download-Afflux.apk%20(v1.0.0)-10B981?style=for-the-badge&logo=android&logoColor=white" alt="Download Afflux APK" />
  </a>
  <a href="https://github.com/RayAashish/creativity-with-ai/releases/tag/afflux-v1.0.0">
    <img src="https://img.shields.io/badge/GitHub-Release%20Notes-18181B?style=for-the-badge&logo=github&logoColor=white" alt="GitHub Release" />
  </a>
  <a href="ADDING_PLATFORMS.md">
    <img src="https://img.shields.io/badge/Docs-Plugin%20Guide-059669?style=for-the-badge" alt="Plugin Guide" />
  </a>
</p>

---

## Overview

**Afflux** (`com.raysi.afflux`) is a zero-bloat, Java 17 Android utility built for instantaneous capture of publicly accessible **videos, Reels, Shorts, music/audio tracks, high-resolution images, carousels, and direct files** from major social and web platforms.

Engineered without Jetpack Compose runtime initialization overhead, Afflux's translucent Share Sheet overlay (`ShareReceiverActivity`) cold-starts in sub-second time right on top of the active feed, resolves redirects, extracts media streams via an Open-Closed `PlatformExtractor` plugin registry, muxes split DASH/adaptive streams on-device when needed, and writes directly to Android `MediaStore` with SQLite WAL-backed byte-range pause/resume.

### Key Capabilities
- **Dual Capture Workflows**:
  - **Share-Sheet Overlay (`ShareReceiverActivity`)**: Translucent `BottomSheetDialogFragment` overlay with smooth `TransitionManager` expansion, platform badge, thumbnail preview, quality/format chips (`HD`, `SD`, `Audio`, `Original Image`), and an **Instant Auto-Download** toggle that queues best quality and auto-dismisses so you keep your feed scroll position.
  - **Main Workspace (`MainActivity`)**: Smart Android 12+ clipboard banner detection on focus, direct paste-and-fetch input bar, live multi-worker queue with real-time throughput (`MB/s` / `KB/s`), and an in-app Library with platform filter chips and embedded AndroidX Media3 playback.
- **Responsive OLED UI (`5"` Phones to `14.2"+` Tablets)**:
  - Pure OLED dark surfaces (`#000000` background, `#0D0D0F` elevated sheet/bars, `#141417` outlined cards, `#10B981` crisp Emerald accent).
  - Compact bottom navigation on phones switching automatically to a left `NavigationRailView` + adaptive multi-column `RecyclerView` grid via `ResponsiveGridHelper` on `sw600dp+` foldables and large tablets.
- **Public-Only Compliance Boundary**: Strictly extracts publicly available, non-DRM media via public endpoints and metadata tags—zero logins, zero session cookie harvesting, zero private-account or DRM bypassing.

---

## Supported Platforms & Extraction Matrix

| Platform | Extractor Plugin | URLs & Shortlinks Handled | Extraction Strategy | Media Types Supported |
| :--- | :--- | :--- | :--- | :--- |
| **YouTube & YouTube Music** | [`YouTubeExtractor`](app/src/main/java/com/raysi/afflux/extractor/impl/YouTubeExtractor.java) | `youtube.com/watch`, `/shorts/`, `/live/`, `youtu.be`, `music.youtube.com` | Unauthenticated InnerTube `ANDROID` + `IOS` player endpoints; prioritizes M4A audio for Music links and pairs adaptive H.264 MP4 with companion M4A audio for HD video | Video (`1080p`–`360p` MP4), Audio (`M4A`) |
| **Instagram** | [`InstagramExtractor`](app/src/main/java/com/raysi/afflux/extractor/impl/InstagramExtractor.java) | `instagram.com/reel/`, `/reels/`, `/p/`, `/tv/`, `instagr.am` | Public logged-out `PolarisLoggedOutDesktopWWWPostRootContentQuery` GraphQL (ephemeral header token parsing), SSR `/embed/captioned/`, and OpenGraph fallback; refuses thumbnail image downgrade on restricted video/reel posts | Reels & Video (`MP4`), Photo & Carousel Sets |
| **Facebook** | [`FacebookExtractor`](app/src/main/java/com/raysi/afflux/extractor/impl/FacebookExtractor.java) | `fb.watch`, `/watch`, `/reel/`, `/videos/`, `/photo/`, `/share/r/`, `/share/v/` | Canonical redirect resolution + embedded `progressive_urls`, `browser_native_*`, `playable_url*`, and `<BaseURL>` DASH manifests; refuses poster JPEG downgrade on restricted videos | HD/SD Video (`MP4`), Audio, Photos |
| **X (Twitter)** | [`XTwitterExtractor`](app/src/main/java/com/raysi/afflux/extractor/impl/XTwitterExtractor.java) | `x.com`, `twitter.com`, `t.co` | Public `cdn.syndication.twimg.com` tweet metadata + OpenGraph fallback; selects highest-bitrate MP4 variants and `?name=orig` full-res images | Video, GIF (`MP4`), Original Images |
| **Reddit** | [`RedditExtractor`](app/src/main/java/com/raysi/afflux/extractor/impl/RedditExtractor.java) | `reddit.com`, `redd.it`, `i.redd.it` | Public `.json` post endpoint for `v.redd.it` fallback MP4 + companion audio track pairing + gallery/image extraction | Video (`MP4`), Standalone Audio (`M4A`), Galleries |
| **Web & Direct Assets** | [`GenericOpenGraphExtractor`](app/src/main/java/com/raysi/afflux/extractor/impl/GenericOpenGraphExtractor.java) & [`MediaMimeUtil`](app/src/main/java/com/raysi/afflux/extractor/util/MediaMimeUtil.java) | Any public HTTP(S) page or direct asset link (`.mp3`, `.mp4`, `.pdf`, `.zip`, etc.) | Direct MIME probe for downloadable binary/media URLs; OpenGraph (`og:video`, `og:audio`, `og:image`), JSON-LD, and HTML5 tags with video/audio fallback protection | Video, Audio, Image, Documents / Archives |

---

## System Architecture

```mermaid
flowchart TD
    Share["Share Intent / Clipboard / Direct URL"] --> Normalizer["UrlNormalizer & RedirectResolver<br/>Canonicalize URL + unwrap fb.watch, t.co, /share/*"]
    Normalizer --> Registry["ExtractorRegistry<br/>Open-Closed Plugin Router"]

    subgraph Plugins["PlatformExtractor Plugins"]
        FB["FacebookExtractor"]
        IG["InstagramExtractor"]
        XT["XTwitterExtractor"]
        RD["RedditExtractor"]
        YT["YouTubeExtractor"]
        OG["GenericOpenGraphExtractor (Fallback)"]
    end

    Registry --> Plugins
    Plugins --> Preview["ShareBottomSheetDialogFragment<br/>Quality / Format Selector + Auto-Save"]
    Preview --> Service["DownloadForegroundService (dataSync)<br/>Ongoing Silent Notification + Pause/Cancel"]
    Service --> Engine["DownloadEngine"]

    subgraph Pipeline["Download, Resume & Storage Pipeline"]
        DB[("Room SQLite WAL<br/>afflux.db / DownloadEntity")]
        Workers["4-Worker Range Pool (> 4 MB)<br/>ByteRangeMath + ETag If-Range + CDN Refresh"]
        Muxer["MediaMuxerHelper (API 26+)<br/>Lossless MP4 Video + M4A Audio Mux"]
        MS["MediaStoreStorage (IS_PENDING 1 → 0)<br/>Movies / Pictures / Music / Download / Afflux"]
    end

    Engine --> DB
    Engine --> Workers
    Workers --> Muxer
    Muxer --> MS
    Workers --> MS
    DB --> Library["MainActivity / LibraryFragment<br/>Media3 ExoPlayer Preview & Gallery Share"]
```

---

## Package & Module Structure

```text
fb-video-downloader/
├── ADDING_PLATFORMS.md                         # 2-step guide for registering new PlatformExtractor plugins
├── README.md                                   # Architecture, build, and release documentation
├── gradle/libs.versions.toml                   # Centralized dependency catalog
└── app/
    ├── build.gradle.kts                        # Java 17 source/target, Room schema export, R8 minify + resource shrinking
    ├── proguard-rules.pro                      # R8 Full Mode keep rules (Room, Extractors, OkHttp, Glide, Media3)
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml             # LAUNCHER + SEND (text/plain) ShareReceiverActivity + dataSync service
        │   ├── res/
        │   │   ├── drawable/                   # Adaptive App Icon (A-Prism + Spear), monochrome notification mark, platform badges
        │   │   ├── layout/ & layout-sw600dp/   # Phone bottom nav + Foldable/Tablet NavigationRail layouts
        │   │   └── values/ & values-night/     # Pure OLED Black Material 3 theme tokens
        │   └── java/com/raysi/afflux/
        │       ├── AffluxApplication.java      # Forces dark mode, initializes notification channel, reconciles interrupted DB rows
        │       ├── data/
        │       │   ├── AffluxPreferences.java  # Instant Auto-Download preference persistence
        │       │   └── db/                     # AppDatabase (WAL), DownloadDao, DownloadEntity, DownloadStatus, DownloadConverters
        │       ├── downloader/
        │       │   ├── ByteRangeMath.java      # Pure-Java byte-range partitioning (4 workers above 4 MB) & resume math
        │       │   ├── DownloadEngine.java     # Persistent transfer queue, ETag resume, expired URL refresh, companion audio muxing
        │       │   ├── DownloadForegroundService.java # Foreground dataSync worker host & ongoing progress notifications
        │       │   ├── MediaMuxerHelper.java   # On-device MediaExtractor + MediaMuxer MP4/M4A track muxing
        │       │   ├── MediaStoreStorage.java  # Scoped Storage (Movies/Pictures/Music/Download / Afflux) w/ IS_PENDING safety
        │       │   └── TransferSpeedBus.java   # Live per-download byte-throughput bus for UI binding
        │       ├── extractor/
        │       │   ├── PlatformExtractor.java  # Core plugin interface
        │       │   ├── ExtractorRegistry.java  # Redirect unwrapping, plugin routing & fallback orchestration
        │       │   ├── impl/                   # Facebook, Instagram, X, Reddit, YouTube, GenericOpenGraph extractors
        │       │   ├── model/                  # ExtractionResult, MediaType, MediaVariant
        │       │   └── util/                   # MediaMimeUtil, OpenGraphParser, PayloadUnescaper, RedirectResolver, UrlNormalizer
        │       ├── network/NetworkModule.java  # Shared OkHttp 5 connection pool & header builders
        │       ├── ui/
        │       │   ├── main/                   # MainActivity, QueueFragment, LibraryFragment, MediaPreviewDialogFragment, adapters
        │       │   └── share/                  # Translucent ShareReceiverActivity, ShareBottomSheetDialogFragment, ShareViewModel
        │       └── util/                       # FormatUtils, PlatformIconHelper, ResponsiveGridHelper
        └── test/java/com/raysi/afflux/
            ├── downloader/                     # ByteRangeMathTest, AllMediaStorageAndDirectTest
            ├── extractor/                      # ExtractorRegistryRoutingTest, PayloadAndUrlTest, PlatformExtractorsTest
            └── util/                           # ResponsiveGridHelperTest
```

---

## Engineering Deep-Dive

### 1. Zero-Copy MediaStore & Storage Routing
Every completed download lands directly in the user's scoped public library under an **`Afflux/`** subfolder via [`MediaStoreStorage`](app/src/main/java/com/raysi/afflux/downloader/MediaStoreStorage.java):

| `MediaType` / MIME Prefix | Scoped MediaStore Destination | `IS_PENDING` Handling |
| :--- | :--- | :--- |
| `video/*` | `Movies/Afflux` | Created with `IS_PENDING = 1`; flipped to `0` strictly on 100% completion |
| `image/*` | `Pictures/Afflux` | Created with `IS_PENDING = 1`; flipped to `0` strictly on 100% completion |
| `audio/*` | `Music/Afflux` | Created with `IS_PENDING = 1`; flipped to `0` strictly on 100% completion |
| Other / Documents / Archives | `Download/Afflux` | Created with `IS_PENDING = 1`; flipped to `0` strictly on 100% completion |

On cancellation or unrecoverable failure, pending `MediaStore` entries are deleted cleanly so no partial corrupt files pollute the gallery.

### 2. True Pause, Byte-Range Resume & Expired CDN Recovery
- **Multi-Segment Acceleration**: Single downloads larger than `4 MB` (`ByteRangeMath.MULTI_SEGMENT_THRESHOLD_BYTES`) with server `Accept-Ranges: bytes` support are split across `4` concurrent HTTP range workers writing directly into their assigned byte offsets via `ParcelFileDescriptor` (`"rw"`).
- **Resilient Resume Across App Restarts**: Pausing persists `downloadedBytes`, `totalBytes`, `eTag`, segment cursor JSON, and the pending `MediaStore` URI inside Room (`afflux.db`, WAL mode). On resume, [`DownloadEngine`](app/src/main/java/com/raysi/afflux/downloader/DownloadEngine.java) sends a `HEAD` probe:
  - If the CDN URL is still valid, it resumes from exact `downloadedBytes` using `Range: bytes=<offset>-` and `If-Range: <eTag>`.
  - If the signed CDN link expired (`HTTP 403/410`), it automatically invokes `ExtractorRegistry.resolveAndExtract(sourceUrl)` to refresh the CDN URL (and any companion audio URL) and seamlessly resumes writing from the saved offset.

### 3. Lossless On-Device Muxing (`MediaMuxerHelper`)
Platforms like YouTube (1080p/720p/480p H.264) and Reddit (`v.redd.it`) serve high-definition video and audio on separate URLs. Rather than sacrificing video quality or falling back to low-bitrate 360p streams, `DownloadEngine` downloads both tracks cleanly and muxes them losslessly via Android's hardware-friendly `MediaExtractor` + `MediaMuxer` directly into the pending `MediaStore` MP4 file descriptor.

---

## Tech Stack

| Layer | Technology | Version |
| :--- | :--- | :--- |
| **Language & JVM** | Java 17 source/target (`Compile` via JDK 21) | Java 17 / JDK 21 |
| **Build & Shrinking** | Android Gradle Plugin + R8 Full Mode + Resource Shrinking | AGP `8.13.0` |
| **UI & Navigation** | Material Components 3 XML Layouts, ViewBinding, ViewPager2, RecyclerView | Material `1.14.0` |
| **Networking** | OkHttp 5 (HTTP/2 multiplexing, connection pooling) | `5.3.2` |
| **Persistence** | AndroidX Room SQLite (WAL Mode, Schema Export) | `2.8.5` |
| **Media & Images** | AndroidX Media3 ExoPlayer (`1.11.1`) & Glide (`5.0.5`) | `1.11.1` / `5.0.5` |
| **Testing** | JUnit 4 (`4.13.2`), Robolectric (`4.18.1`), OkHttp MockWebServer (`5.3.2`) | JUnit 4 |

---

## Build, Test & CI/CD

### Prerequisites
- **JDK 21** (required by AGP `8.13.0` while compiling Java 17 bytecode)
- **Android SDK** (`compileSdk = 36`, `minSdk = 26`)

### Local Commands
```bash
cd fb-video-downloader

# Run all JUnit & Robolectric unit tests
./gradlew testDebugUnitTest --console=plain

# Build debug APK and R8-minified release APK (v1.0.0)
./gradlew assembleDebug assembleRelease --console=plain

# Optional: Install directly on an attached ADB device & test Share Sheet launch
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell pm grant com.raysi.afflux android.permission.POST_NOTIFICATIONS
adb shell am start -a android.intent.action.SEND -t text/plain \
  --es android.intent.extra.TEXT "https://x.com/example/status/123456" \
  com.raysi.afflux/.ui.share.ShareReceiverActivity
```

### Automated CI/CD Pipeline
The workflow [`.github/workflows/afflux-android-ci-cd.yml`](../.github/workflows/afflux-android-ci-cd.yml) automates verification and distribution:
1. **CI Gate (`test-and-lint`)**: Triggers on pushes/PRs touching `fb-video-downloader/**` or the workflow file; runs `./gradlew testDebugUnitTest lintDebug` and uploads unit test HTML/XML reports.
2. **Release Build & Publish (`build-and-release`)**: Runs on pushes to `main`, `afflux-v*` tags, or manual `workflow_dispatch`; builds R8-minified `Afflux.apk`, uploads APK artifacts, and publishes a direct-download GitHub Release (`softprops/action-gh-release`) when triggered by an `afflux-v*` tag or release dispatch input.

---

## Extending Afflux

Want to add support for another public platform? See [ADDING_PLATFORMS.md](ADDING_PLATFORMS.md) for the exact 2-step `PlatformExtractor` plugin template.
