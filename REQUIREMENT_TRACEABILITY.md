# Requirement Traceability

Links each requirement group to the code that satisfies it and the evidence that proves it. Evidence is
recorded, never assumed.

**Evidence state:** the build compiles and links in CI, and the JVM unit suite runs as a step of the same
job: 43 tests, 0 failures (`:app:testDebugUnitTest`, JDK 17, Gradle 8.7). Rows marked `TESTED (JVM)` point
at the executed test class. Every other row stays `NOT EXECUTED` until a device, instrumentation or UI run
produces a log, screenshot or result referenced here — that is not a formality, no device run exists for
this build.

| Requirement group | Implementation | Test level planned | Evidence |
| --- | --- | --- | --- |
| GOV-001 … GOV-015 | `MASTER_REQUIREMENTS.md`, this file, `CHANGE_REGISTER.md` | document review | NOT EXECUTED |
| APP-001 … APP-003, APP-017 … APP-020 | `LumenApplication.kt`, `MainActivity.kt`, `di/AppContainer.kt`, `AndroidManifest.xml` | instrumentation launch test | NOT EXECUTED |
| ONB-001 … ONB-010 | `ui/screens/OnboardingScreen.kt`, `data/prefs/SettingsRepository.kt` | UI test (compose) | NOT EXECUTED |
| PER-001 … PER-013 | `ui/scanner/ScannerScreen.kt` (runtime request), `AndroidManifest.xml`, `LumenApp.kt` (SAF pickers) | manual matrix on API 28/31/33/35 | NOT EXECUTED |
| HOM-001 … HOM-022 | `ui/screens/HomeScreen.kt`, `ui/components/DocumentCard.kt` | UI test | NOT EXECUTED |
| DOC-001 … DOC-040 | `ui/screens/LibraryScreen.kt`, `data/repo/DocumentRepository.kt`, `data/db/Daos.kt` | Room instrumentation + UI test | NOT EXECUTED |
| FLD-001 … FLD-018 | `data/repo/DocumentRepository.kt` (folders), `ui/screens/FoldersScreen.kt` | Room instrumented test | NOT EXECUTED |
| CAM-001 … CAM-020 | `ui/scanner/CameraPane.kt`, `imaging/ImageOrient.kt` | manual on 3 devices incl. API 28 | NOT EXECUTED |
| SCN-001 … SCN-025 | `ui/scanner/ScannerScreen.kt`, `imaging/QuadDetector.kt`, `imaging/PerspectiveCorrector.kt` | image fixtures + manual | NOT EXECUTED |
| SCN-006 … SCN-009 | `imaging/DocumentDetector.kt`, `imaging/geometry/QuadGeometry.kt`, `imaging/QuadDetector.kt` | JVM unit tests over synthetic luminance frames | **TESTED (JVM)** — `DocumentDetectorTest` (11), `QuadGeometryTest` (8), 0 failures |
| SCP-001 … SCP-020 | `ui/scanner/ScannerScreen.kt` | manual script per mode | NOT EXECUTED |
| PAG-001 … PAG-015 | `ui/screens/DocumentScreen.kt`, `data/db/Daos.kt::PageDao.reorder` | instrumented | NOT EXECUTED |
| IMG-001 … IMG-030 | `imaging/ImageEnhancer.kt` (facade), `imaging/enhance/EnhancementPipeline.kt` (presets, options), `imaging/enhance/GrayOps.kt` (operators), `imaging/PerspectiveCorrector.kt` | JVM tests over synthetic pixel planes | **PARTIAL — TESTED (JVM) for IMG-003, IMG-007, IMG-017**: `GrayOpsTest` (13), 0 failures. A real photograph is still NOT EXECUTED |
| EDT-001 … EDT-033 | `ui/screens/DocumentScreen.kt` | UI test | NOT EXECUTED |
| OCR-001 … OCR-032 | `ocr/OcrService.kt`, `ui/screens/DocumentScreen.kt` | instrumented with a known page | NOT EXECUTED |
| OCR-033 | `pdf/TextPdfWriter.kt` (`PdfTextItem` mapping, `Tz` fit, WinAnsi escape) | JVM unit test with PDFBox text extraction | **TESTED (JVM)** — `TextPdfWriterTest` (5), 0 failures |
| PDF-001 … PDF-026 | `pdf/PdfBuilder.kt`, `ui/screens/DocumentScreen.kt` | instrumented + PDF validity check | NOT EXECUTED |
| PDF-027, PDF-028 | `pdf/TextPdfWriter.kt`, `pdf/PdfBuilder.kt::buildSearchable`, `ui/screens/DocumentScreen.kt`, `data/prefs/SettingsRepository.kt` | JVM unit test re-opening the bytes with PDFBox | **TESTED (JVM)** — page count, extracted text, DCTDecode image, page box, escaping, 0 failures |
| PDF-V-001 … PDF-V-016 | `pdf/PdfPageRenderer.kt`, `ui/screens/PdfViewerScreen.kt` | instrumented | NOT EXECUTED |
| SIG-001 … SIG-007 | `ui/screens/SignatureScreen.kt`, `data/repo/DocumentRepository.kt` | UI test | NOT EXECUTED |
| IMP-001 … IMP-013 | `ui/LumenApp.kt` (pickers), `data/repo/DocumentRepository.kt` | manual | NOT EXECUTED |
| EXP-001 … EXP-016 | `ui/screens/DocumentScreen.kt`, `pdf/PdfBuilder.kt` | manual | NOT EXECUTED |
| SHR-001 … SHR-012 | `ui/screens/DocumentScreen.kt::shareFile`, `res/xml/file_paths.xml`, `AndroidManifest.xml` | manual on 3 targets | NOT EXECUTED |
| UI-001 … UI-021 | `ui/theme/*`, `ui/components/Glass.kt` | visual review (owner) | NOT EXECUTED |
| UI-COMP-001 … UI-COMP-030 | `ui/components/Glass.kt`, `DocumentCard.kt`, `SearchField.kt` | visual review (owner) | NOT EXECUTED |
| UI-NAV-001 … UI-NAV-014 | `ui/LumenApp.kt` | UI test | NOT EXECUTED |
| SET-001 … SET-019 | `ui/screens/SettingsScreen.kt`, `data/prefs/SettingsRepository.kt` | instrumented | NOT EXECUTED |
| AND-001 … AND-026 | `app/build.gradle.kts`, whole source | device matrix | NOT EXECUTED |
| ACC-001 … ACC-010 | composables (contentDescription, dp/sp tokens) | TalkBack pass | NOT EXECUTED |
| LOC-001 … LOC-010 | `res/values/strings.xml` | lint (`MissingTranslation`, `HardcodedText`) | NOT EXECUTED |
| PERF-001 … PERF-020 | dispatchers, sampling, LRU, PdfRenderer usage | macrobenchmark | NOT EXECUTED |
| REL-001 … REL-015 | repository transactions, atomic file writes, error surfaces | fault injection | NOT EXECUTED |
| TEST-001 … TEST-030 | — | — | NOT EXECUTED |
| TEST-031 … TEST-034 | `app/src/test/java/com/lumenscan/app/**` | JVM unit tests (CI step `Unit tests`) | **TESTED (JVM)** — 43 tests, 0 failures: `DocumentDetectorTest`, `QuadGeometryTest`, `ToneCurveTest`, `GrayOpsTest`, `TextPdfWriterTest` |
| REF-001 … REF-024, REF-UI-001 … REF-UI-062 | `REFERENCE_RESEARCH.md`, `REFERENCE_SCREEN_INVENTORY.md` | document review | NOT EXECUTED |

## Requirement → file index for the implemented slice

| Behaviour | File |
| --- | --- |
| Capture session state machine | `ui/scanner/ScannerScreen.kt` |
| CameraX binding and still capture, torch, frame analysis | `ui/scanner/CameraPane.kt` |
| Corner dragging | `ui/scanner/CropEditor.kt` |
| Page detection (Otsu segmentation, hull, quad fit, validation) | `imaging/DocumentDetector.kt`, `imaging/geometry/QuadGeometry.kt`, `imaging/QuadDetector.kt` |
| Homography solve + mesh warp | `imaging/PerspectiveCorrector.kt` |
| Enhancement operators (blur, illumination, flatten, CLAHE, denoise, unsharp, Sauvola, despeckle) | `imaging/enhance/GrayOps.kt` |
| Enhancement presets and options | `imaging/enhance/EnhancementPipeline.kt` |
| Enhancement facade used by the UI | `imaging/ImageEnhancer.kt` |
| Exposure curve (CR-010) | `imaging/ToneCurve.kt` |
| EXIF-correct decoding, atomic JPEG/PNG writes | `imaging/ImageOrient.kt` |
| Thumbnail decode + LRU | `imaging/Thumbnails.kt` |
| PDF creation (image-only, and image + invisible text layer) | `pdf/PdfBuilder.kt`, `pdf/TextPdfWriter.kt` |
| PDF rendering | `pdf/PdfPageRenderer.kt` |
| OCR abstraction + ML Kit engine | `ocr/OcrService.kt` |
| Document/page/folder/signature persistence | `data/repo/DocumentRepository.kt`, `data/db/*` |
| File layout and atomic writes | `data/storage/FileStore.kt` |
| Preferences | `data/prefs/SettingsRepository.kt` |
| Design tokens and components | `ui/theme/*`, `ui/components/*` |
| Navigation and import entry points | `ui/LumenApp.kt` |
