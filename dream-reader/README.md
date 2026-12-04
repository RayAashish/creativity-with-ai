# Akshar (अक्षर) — Tablet Edition & Hybrid Workspace

<p align="center">
  <em>Bilingual Technical PDF Reader & Sub-2ms Active Stylus Annotation Platform with Pinpoint Word/Line/Sentence Selection, Offline + Live Hindi/Nepali Translation, and Spaced Repetition.</em>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Version-v2.0.0-emerald?style=for-the-badge" alt="Version" />
  <img src="https://img.shields.io/badge/Platform-Android%2013%2B%20%7C%20Web%20PWA-6366F1?style=for-the-badge&logo=android&logoColor=white" alt="Platform" />
  <img src="https://img.shields.io/badge/Kotlin-2.0-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/AndroidX%20Ink-Active%20Stylus-00C853?style=for-the-badge" alt="AndroidX Ink" />
  <img src="https://img.shields.io/badge/React-18-61DAFB?style=for-the-badge&logo=react&logoColor=black" alt="React" />
  <img src="https://img.shields.io/badge/TypeScript-5.5-3178C6?style=for-the-badge&logo=typescript&logoColor=white" alt="TypeScript" />
  <img src="https://img.shields.io/badge/License-MIT-amber?style=for-the-badge" alt="License" />
</p>

<p align="center">
  <!-- PRIMARY ACTION BUTTONS -->
  <a href="https://github.com/RayAashish/creativity-with-ai/releases/download/akshar-v2.0/Akshar.apk">
    <img src="https://img.shields.io/badge/Download-Akshar.apk%20(v2.0.0)-25D366?style=for-the-badge&logo=android&logoColor=white" alt="Download Akshar.apk" />
  </a>
  &nbsp;&nbsp;
  <a href="https://github.com/RayAashish/creativity-with-ai/releases/tag/akshar-v2.0">
    <img src="https://img.shields.io/badge/Release-akshar--v2.0-1F2937?style=for-the-badge&logo=github&logoColor=white" alt="Release Notes" />
  </a>
  &nbsp;&nbsp;
  <a href="https://readm.vercel.app">
    <img src="https://img.shields.io/badge/Live-Web%20Demo-blue?style=for-the-badge&logo=googlechrome&logoColor=white" alt="Live Demo" />
  </a>
</p>

---

## Overview & Key Highlights

### Problem Statement
Engineers and students reading dense technical books and research PDFs on tablets need a unified workspace where reading, stylus handwriting, copying quotes, and translating entire sentences work without friction:
1. Over-padded OCR word bounding boxes pick the line *above* the tapped word in tightly typeset PDFs.
2. Immediate translation popups block simple line copying and multi-line sentence selection.
3. Unsaved annotations or high stylus lag break concentration across long study sessions.

### Core Value Proposition
- **Pinpoint Word, Line & Sentence Selection (`PdfTextGeometry.kt`):** Eliminates upward line-selection bias using zero vertical padding on strict hits plus weighted geometric distance matching. Select a single word, drag across multiple lines, drag Start/End teardrop handles, or tap **Line** / **Sentence** from the floating action pill without forcing an immediate dialog.
- **One-Tap Copy & Parallel Live Sentence Translation:** Copy selected lines/sentences straight to the clipboard or translate complete multi-line sentences into Hindi and Nepali concurrently (`TranslationService.kt`) with offline lexicon fallback.
- **Sub-2ms Active Stylus Inking & Solid Marker Ink:** Powered by `AndroidX Ink`, hardware `MotionEventPredictor`, uniform non-fading `StockBrushes.marker()` strokes, `MULTIPLY`-blended translucent highlighting, and simultaneous **Book + Highlight** mode.
- **Atomic Stroke Persistence (`INK1`):** Debounced and lifecycle-flushed binary serialization ensures handwritten notes and highlights survive force-stops and reboots.
- **144Hz 3D Page Curl & Hierarchical Folders:** Realistic corner curl physics alongside nested topic subfolders (`Java` -> `JDBC`, `Spring Boot` -> `Data JPA`) and a resume-page toggle.

### Feature Matrix

| Capability | Native Android Engine (`com.readmaster.app`) | Web Application (`Vite + React`) |
| :--- | :--- | :--- |
| **Ink Latency** | **< 2ms** (Hardware motion prediction + 144Hz sync) | ~12ms (`perfect-freehand` SVG rendering) |
| **Reading Modes** | Dual: Realistic 3D Book Flip + Continuous Vertical Scroll | Continuous Virtualized PDF & Markdown Viewer |
| **Text Selection** | Pinpoint Word/Line/Sentence Selection + Drag Handles + Copy Bar | PDF.js Character Bounds Selection |
| **Translation** | Parallel Live Online (EN -> HI / NE) + Embedded Offline Glossary | Popover Translator with Web Speech Audio API |
| **Annotation Tools** | Marker Pen, Multiply Highlighter, Book+Highlight Hybrid, Precision Eraser, Lasso | 5-Color Highlighter, Margin Notes, Freehand Ink |
| **Persistence** | Atomic `INK1` Binary Strokes + Room DB (`MIGRATION_2_3`) | IndexedDB / LocalStorage |

---

## System Architecture

```mermaid
graph TD
    subgraph "Input & Gesture Layer (InkCanvasView)"
        TouchInput["MotionEvent (Stylus / Finger)"] --> ModeRouter{"activeTool?"}
        ModeRouter -->|"TRANSLATE (Select)"| SelectFlow["Pinpoint Hit-Test & Drag Handles"]
        ModeRouter -->|"BOOK"| BookFlow["3D Curl / Scroll / Long-Press Select"]
        ModeRouter -->|"BOOK_HIGHLIGHT"| Hybrid{"Tool Type?"}
        Hybrid -->|"Stylus"| InkPipeline["InProgressStrokesView (<2ms)"]
        Hybrid -->|"Finger"| BookFlow
        ModeRouter -->|"PEN / HIGHLIGHT / ERASER / LASSO"| PalmFilter["PalmRejectionFilter"]
        PalmFilter --> InkPipeline
    end

    subgraph "Selection & Bilingual Translation"
        SelectFlow --> Geo["PdfTextGeometry<br/>(Word / Line / Sentence Spans)"]
        BookFlow -->|"450ms Long-Press"| Geo
        Geo --> Bar["Floating Selection Pill<br/>Copy · Line · Sentence · Translate · Speak"]
        Bar -->|"Translate"| Trans["TranslationService (Parallel HI/NE)<br/>+ BilingualDictionary Fallback"]
    end

    subgraph "Rendering & Persistence"
        PdfEngine["PdfPageEngine<br/>(PdfRenderer + ML Kit OCR)"] --> DryInk["DryInkCanvasView<br/>(MULTIPLY Highlights + Vector Strokes)"]
        InkPipeline -->|"Commit"| DryInk
        DryInk -->|"Atomic Swap"| StrokeStore["StrokeStorage (INK1 Binary Files)"]
        DryInk --> RoomDB["Room SQLite Database"]
    end
```

### Android Source Tree

```
dream-reader/android/app/src/main/java/com/readmaster/app/
├── MainActivity.kt                        # 144Hz refresh sync, edge-to-edge, last-screen/page restore
├── data/
│   ├── db/                                # ReadMasterDatabase (MIGRATION_2_3), DocumentDao, FolderDao, VocabularyDao
│   ├── dictionary/BilingualDictionary.kt  # Embedded EN -> HI / NE technical dictionary & offline gloss
│   ├── model/                             # Entities & 100+ topic FolderIconsCatalog
│   ├── storage/StrokeStorage.kt           # Atomic INK1 binary vector serializer
│   └── translation/TranslationService.kt  # Parallel online translation (HI/NE) & Free Dictionary lookup
├── engine/
│   ├── canvas/                            # InkCanvasView, DryInkCanvasView, CanvasTransform
│   ├── eraser/                            # PrecisionEraser & SpatialStrokeIndex
│   ├── lasso/                             # LassoTool freehand selection & transform
│   ├── palm/                              # PalmRejectionFilter & PalmRejectionConfig
│   └── pdf/                               # PdfPageEngine, PdfTextGeometry & PdfTiler
├── speech/TtsManager.kt                   # Android TTS pronunciation engine
└── ui/
    ├── library/LibraryScreen.kt           # Akshar tablet library, nested folders, resume toggle
    ├── reader/ReaderScreen.kt             # Reader UI, floating Copy/Line/Sentence bar, Zen mode
    └── dialogs/                           # WordLookupDialog, FlashcardReviewDialog, Folder & Color studios
```

---

## Building & Running

### Prerequisites
- **Android Studio Ladybug** or newer
- **Android SDK**: `compileSdk = 36`, `targetSdk = 36`, `minSdk = 33`
- **JDK**: OpenJDK 21
- **Web (optional)**: Node.js 18+

### Build Release & Debug APKs (Android)
```bash
cd dream-reader/android

# Run JVM unit tests
./gradlew testDebugUnitTest

# Build R8-minified signed Release APK
./gradlew assembleRelease

# Install Release APK
adb install -r app/build/outputs/apk/release/app-release.apk
```

> **Note:** For universal multi-device phone + ultra-tablet support (5.0" to 14.6") and the official **`Akshar.apk`** release build, use [`dream-reader-for-all-devices`](file:///Users/aashishkumarray/Desktop/creativity-with-ai/dream-reader-for-all-devices/README.md).

---

## Privacy, Permissions & Data Safety
- **Local-First Workspace:** Documents, `INK1` vector stroke files, topic folders, and SM-2 vocabulary flashcards stay strictly on-device (`filesDir` / Room SQLite).
- **On-Demand Translation Network Call:** `android.permission.INTERNET` is used only when fetching live translations and dictionary definitions in `TranslationService`.
- **Upgrades Preserved:** Package ID `com.readmaster.app` and local storage paths remain unchanged from v1.0.0 (*Lipi*) so upgrading to **Akshar v2.0.0** retains all existing PDFs and handwritten annotations.

---

## License & Attribution

Distributed under the **MIT License**. See [`LICENSE`](file:///Users/aashishkumarray/Desktop/creativity-with-ai/dream-reader/LICENSE) for details.

Copyright © 2026 **Aashish Kumar Ray**. Developed as part of the **Creativity With AI** suite.
