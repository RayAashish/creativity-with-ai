# PageLoft — Universal Bilingual PDF Reader & Precision Stylus Engine

<p align="center">
  <em>Universal Bilingual Technical PDF Reader & Sub-2ms Active Stylus Annotation Platform with Anchored Selection Controls, Clickable PDF Links, Offline + Live Hindi/Nepali Translation, and Spaced Repetition across all Android devices (5.0" to 14.6").</em>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Version-v3.1.0-emerald?style=for-the-badge" alt="Version" />
  <img src="https://img.shields.io/badge/Platform-Android%2013%2B%20(API%2033%E2%80%9336)-6366F1?style=for-the-badge&logo=android&logoColor=white" alt="Platform" />
  <img src="https://img.shields.io/badge/Kotlin-2.0-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white" alt="Kotlin" />
  <img src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white" alt="Jetpack Compose" />
  <img src="https://img.shields.io/badge/AndroidX%20Ink-Active%20Stylus-00C853?style=for-the-badge" alt="AndroidX Ink" />
  <img src="https://img.shields.io/badge/License-MIT-amber?style=for-the-badge" alt="License" />
</p>

<p align="center">
  <!-- PRIMARY ACTION BUTTONS -->
  <a href="https://github.com/RayAashish/creativity-with-ai/releases/download/pageloft-v3.1/PageLoft.apk">
    <img src="https://img.shields.io/badge/Download-PageLoft.apk%20(v3.1.0)-25D366?style=for-the-badge&logo=android&logoColor=white" alt="Download PageLoft.apk" />
  </a>
  &nbsp;&nbsp;
  <a href="https://github.com/RayAashish/creativity-with-ai/releases/tag/pageloft-v3.1">
    <img src="https://img.shields.io/badge/Release-pageloft--v3.1-1F2937?style=for-the-badge&logo=github&logoColor=white" alt="Release Notes" />
  </a>
  &nbsp;&nbsp;
  <a href="https://readm.vercel.app">
    <img src="https://img.shields.io/badge/Live-Web%20Demo-blue?style=for-the-badge&logo=googlechrome&logoColor=white" alt="Live Demo" />
  </a>
</p>

---

## Executive Summary

**PageLoft** is a precision bilingual study and PDF annotation application engineered with **Jetpack Compose**, **AndroidX Ink**, **Room DB**, **Google ML Kit Text Recognition**, and **Android Text-to-Speech**.

Designed to unify deep reading and active stylus note-taking from compact 5" smartphones up to 14.6" ultra tablets, PageLoft pairs sub-2ms vector ink authoring with realistic 3D book-curl page turns, clickable internal/external PDF hyperlinks, pinpoint word/line/sentence selection with an anchored floating action pill, atomic vector persistence, and live English -> Hindi / Nepali dictionary & sentence translation.

---

## Universal Device Matrix & Responsive Architecture

PageLoft adapts dynamically across Android Window Size Classes:

| Form Factor | Screen Width (`dp`) | Representative Devices | Layout Behavior |
| :--- | :--- | :--- | :--- |
| **Compact Phones** | `< 600 dp` | Xiaomi 14 (400dp), Pixel 9 (411dp), Galaxy S24 (360–412dp) | Clean single-brand TopAppBar; horizontal quick action pill strip (*Notebook*, *Cards*, *Resume*, *Open PDF*); 2-column folder grid (`1.18:1`); single-column document cards; viewport-clamped anchored selection bar. |
| **Medium Tablets & Foldables** | `600 dp – 839 dp` | Galaxy Z Fold (unfolded), iPad Mini, 7–9" tablets | Inline TopAppBar actions; 3–4 column adaptive folder grid; 2-column document cards; expanded secondary toolbar. |
| **Expanded & Ultra Tablets** | `≥ 840 dp` | Moto Pad 70 Pro 144Hz, Galaxy Tab S9/S10 Ultra (14.6"), Pixel Tablet | Full desktop-class action bars; 5–7 column folder grid; 3-column document cards; extended stylus palm rest clearance. |

---

## System Architecture

```mermaid
graph TD
    subgraph Input["Input & Gesture Arbitration (InkCanvasView)"]
        EV["MotionEvent"] -->|"Select Tool / Long-Press"| HIT["PdfTextGeometry<br/>Pinpoint Hit-Test & Handles"]
        EV -->|"Book + Highlight"| HYBRID{"toolType?"}
        HYBRID -->|"STYLUS"| INK["AndroidX Ink + Marker/Highlighter"]
        HYBRID -->|"FINGER"| BOOK["3D Page Curl / Pinch Zoom / Tap Links"]
        EV -->|"Pen / Highlighter / Eraser / Lasso"| PALM["PalmRejectionFilter"]
        PALM --> INK
    end

    subgraph NavigationAndSelection["PDF Links, Anchored Selection & Translation"]
        BOOK -->|"Tap Link Rect"| LINKS["PdfLinkExtractor + API 35 PdfRenderer<br/>/GoTo Page Jump & /URI Intent"]
        HIT --> SPAN["TextSelectionSpan + Screen RectF"]
        SPAN --> POPUP["Anchored Floating Bar (Above Word)<br/>Copy · Line · Sentence · Translate · Speak"]
        POPUP -->|"Translate"| TRANS["TranslationService (Parallel HI / NE)<br/>+ Offline BilingualDictionary"]
        TRANS --> DIALOG["WordLookupDialog + SM-2 Notebook"]
    end

    subgraph Render["Rendering & Atomic Persistence"]
        PDF["PdfPageEngine (PdfRenderer + ML Kit OCR)"] --> CANVAS["DryInkCanvasView<br/>(MULTIPLY Highlighter Layer + 3D Curl)"]
        INK -->|"onStrokesFinished"| CANVAS
        CANVAS -->|"Debounced + Lifecycle Flush"| STORAGE["StrokeStorage (INK1 Binary Files)"]
    end
```

### Package Layout

```
com.readmaster.app (applicationId preserved for seamless upgrades)
├── MainActivity.kt                        # 144Hz display sync, edge-to-edge, session state restoration
├── data/
│   ├── db/
│   │   ├── ReadMasterDatabase.kt          # Room DB (v3) with MIGRATION_2_3
│   │   └── Daos.kt                        # Flow DAOs for documents, folders, vocabulary
│   ├── model/
│   │   ├── Entities.kt                    # DocumentEntity, FolderEntity, VocabularyEntity
│   │   └── FolderIcons.kt                 # 100+ categorized subject/subtopic icons
│   ├── dictionary/
│   │   └── BilingualDictionary.kt         # Embedded EN -> HI / NE technical lexicon & offline sentence glossary
│   ├── translation/
│   │   └── TranslationService.kt          # Parallel online Google Translate (HI/NE) + Free Dictionary API + cache
│   └── storage/
│       └── StrokeStorage.kt               # Atomic INK1 binary serializer for per-page pen & highlight strokes
├── engine/
│   ├── canvas/
│   │   ├── InkCanvasView.kt               # Gesture arbitrator, Select handle dragging, 3D curl swipes, link taps
│   │   ├── DryInkCanvasView.kt            # Vector stroke renderer, MULTIPLY highlighter layer, selection handles
│   │   └── CanvasTransform.kt             # Viewport zoom/pan matrices
│   ├── pdf/
│   │   ├── PdfPageEngine.kt               # Async PdfRenderer bitmap cache, background ML Kit OCR & link dispatch
│   │   ├── PdfTextGeometry.kt             # Pure JVM pinpoint hit-testing, visual line grouping & sentence boundary detection
│   │   ├── PdfLinkExtractor.kt            # Pure-Kotlin PDF /Annots, /ObjStm (FlateDecode), /GoTo & /URI parser
│   │   └── PdfTiler.kt                    # Dynamic tile rasterizer for deep zoom
│   ├── palm/
│   │   ├── PalmRejectionFilter.kt         # Stylus vs finger arbitration & edge rejection
│   │   └── PalmRejectionConfig.kt         # Sensitivity and grace-window tuning
│   ├── lasso/
│   │   └── LassoTool.kt                   # Freehand marquee selection, duplicate, recolor & move
│   └── eraser/
│       ├── PrecisionEraser.kt             # Segment cutting & stroke eraser
│       └── SpatialStrokeIndex.kt          # R-tree spatial collision index
├── speech/
│   └── TtsManager.kt                      # Android Text-To-Speech audio pronunciation
└── ui/
    ├── library/
    │   └── LibraryScreen.kt               # PageLoft adaptive library, nested topic subfolders, resume-page toggle
    ├── reader/
    │   └── ReaderScreen.kt                # Unified reader, anchored selection pill, link back-jump pill, Zen mode
    └── dialogs/
        ├── WordLookupDialog.kt            # Redesigned translation dialog: balanced header, pill tabs & deduped examples
        ├── CreateOrEditFolderDialog.kt    # Nested folder creator with 100+ topic icons
        ├── MoveDocumentFolderDialog.kt    # Hierarchical folder reassignment
        ├── VocabNotebookDialog.kt         # Saved vocabulary bank
        ├── FlashcardReviewDialog.kt       # SM-2 spaced repetition review cards
        └── ColorPickerDialog.kt           # Spectrum & swatch color studio
```

---

## Key Capabilities & Engineering Highlights (v3.1.0)

### 1. Anchored Text Selection & Liquid-Glass Lookup Window
* **Anchored Action Pill (`ReaderScreen.kt`):** Selecting any word, visual line, or multi-line sentence anchors the floating **`Copy · Line · Sentence · Translate · Speak`** pill directly **above** the selected region (flipping cleanly below if near the top bar, and clamping horizontally/vertically inside safe viewport margins across zoom and scroll transforms).
* **Synchronized Selection State:** Start/End teardrop handle drags and word taps immediately sync both the canvas selection highlight and the action bar—preventing stale word labels.
* **Squarish Liquid-Glass Lookup Dialog (`WordLookupDialog.kt` & `TranslationService.kt`):** Restored compact squarish window proportions with ~11% liquid-glass translucency over a soft scrim and high-contrast inner cards, non-colliding `34dp` circular Listen/Copy header buttons, classic `English 📖 · Hindi 🇮🇳 · Nepali 🇳🇵 · Combined 🌐` tabs, and rich Synonyms/Antonyms/Examples enriched across Google `ss`/`md`/`ex`, FreeDictionaryAPI (all meanings + stemmed root lemma), and Datamuse.

### 2. Clickable PDF Links & Accidental-Tap Protection
* **Dual Link Engine (`PdfPageEngine.kt` + `PdfLinkExtractor.kt`):** Combines native Android 15+ PDFium link APIs (`getGotoLinks()` / `getLinkContents()`) with a pure-Kotlin `/Annots` + `/ObjStm` parser supporting `/GoTo` page arrays, `/Names -> /Dests` trees, page `/Rotate` / `/CropBox` coordinate transforms, and `/URI` external web links across Android 13–16. Includes a floating **`Return to Page X`** pill after following internal Table of Contents jumps.
* **Swipe-Only Page Turns:** Removed accidental single-tap margin flips so resting or tapping near left/right screen edges never skips pages unexpectedly; page changes require intentional page-curl swipes, toolbar `< >` navigation, or PDF hyperlink taps.

### 3. Ultra-Low Latency Ink, Solid Pen & Persistence
* **Solid Marker Ink (`StockBrushes.marker()`):** Retains uniform intensity after stylus lift.
* **Translucent `MULTIPLY` Highlighter + Hybrid `Book+Highlight` Mode:** Stylus draws crisp highlights over text while finger swipes curl pages cleanly.
* **Atomic `INK1` Stroke Persistence (`StrokeStorage.kt`):** Debounced background saves and lifecycle flushes keep handwritten notes intact across restarts.

---

## Building & Running

### Prerequisites
* **Android Studio Ladybug** or newer
* **Android SDK**: `compileSdk = 36`, `targetSdk = 36`, `minSdk = 33`
* **JDK**: OpenJDK 21
* **Gradle**: 8.13 (wrapper included)

### Command-Line Build & Verification
```bash
# Clone repository
git clone https://github.com/RayAashish/creativity-with-ai.git
cd creativity-with-ai/dream-reader-for-all-devices/android

# Run JVM unit tests (PdfTextGeometryTest, PdfLinkExtractorTest, AppUnitTest)
./gradlew testDebugUnitTest

# Build R8-minified, resource-shrunk, signed Release APK (packaged as PageLoft.apk)
./gradlew assembleRelease

# Install Release APK on connected device
adb install -r app/build/outputs/apk/release/app-release.apk

# Launch PageLoft
adb shell am start -n com.readmaster.app/.MainActivity
```

---

## Privacy, Upgrades & Data Compatibility
* **Local-First Document & Annotation Storage:** Imported PDFs, vector strokes (`filesDir/strokes/*.ink`), topic folders, and flashcards reside exclusively inside local app storage (`readmaster_database`, `lipi_reading_prefs`).
* **Seamless Upgrade Path:** `applicationId = "com.readmaster.app"` and storage schemas are preserved across releases, allowing direct upgrades to **PageLoft v3.1.0** without losing saved books or handwritten annotations.
* **Network Usage:** `android.permission.INTERNET` is used solely on demand when fetching live translations and dictionary definitions in `TranslationService`.

---

## License & Attribution

Distributed under the **MIT License**. See [`LICENSE`](file:///Users/aashishkumarray/Desktop/creativity-with-ai/dream-reader-for-all-devices/LICENSE) for details.

Copyright © 2026 **Aashish Kumar Ray**. Developed as part of the **Creativity With AI** suite.
