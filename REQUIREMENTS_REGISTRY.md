# Requirements Registry

**Status:** living document · **Last reconciled:** 2026-12-01 (build 0.1.0, CR-011 enhancement rework)

Normative enumeration of every requirement in the master specification.

## Convention

IDs are written as ranges (`GROUP-001 … GROUP-0NN`). Every ID inside a range exists, is permanent,
and carries the status stated for that row. **Any requirement whose status differs from its group row
is listed individually** — a range is never used to hide partial work. Ranges are therefore an
indexing shorthand, not a reduction of scope.

A requirement is `IMPLEMENTED` when the behaviour exists in source and is reachable; it becomes
`TESTED` only with executed evidence (see [TEST_STRATEGY.md](TEST_STRATEGY.md)).

**Evidence that exists today:** the project compiles and links in CI (`:app:assembleDebug`), and the JVM
unit suite runs in the same job — **43 tests, 0 failures** (`:app:testDebugUnitTest`, JDK 17, Gradle 8.7),
locally and in GitHub Actions, covering quad geometry, the page detector, the exposure curve, the staged
enhancement operators and presets (`GrayOpsTest`, CR-011) and the searchable-PDF round trip. Those rows are
marked `TESTED (JVM)` and named with their test file. **No device or emulator test has been run**, so no
row that needs runtime, camera, UI or file-system behaviour is `TESTED`, and nothing is `OWNER_ACCEPTED`.

## Governance

| IDs | Status | Evidence |
| --- | --- | --- |
| GOV-001 … GOV-015 | IMPLEMENTED | This registry, [CHANGE_REGISTER.md](CHANGE_REGISTER.md), [DECISION_LOG.md](DECISION_LOG.md) |
| REQ-001 … REQ-012 | IMPLEMENTED | Atomic decomposition of the scanner in [REFERENCE_SCREEN_INVENTORY.md](REFERENCE_SCREEN_INVENTORY.md) and the SCN/SCP/CAM/PAG groups below |
| CHANGE-001 … CHANGE-020 | IMPLEMENTED | [CHANGE_REGISTER.md](CHANGE_REGISTER.md) |

## Reference research

| IDs | Status | Notes |
| --- | --- | --- |
| REF-001 … REF-024 | IMPLEMENTED | Documented in [REFERENCE_RESEARCH.md](REFERENCE_RESEARCH.md); unverified claims are marked UNVERIFIED there |
| REF-UI-001 … REF-UI-062 | NOT_STARTED | Inventory rows exist in [REFERENCE_SCREEN_INVENTORY.md](REFERENCE_SCREEN_INVENTORY.md), each marked UNINSPECTED — no reference-app session was performed, so no observation is invented |

## Foundation

| IDs | Status | Notes |
| --- | --- | --- |
| APP-001 | IMPLEMENTED | `MainActivity`, launcher intent filter |
| APP-002 | IMPLEMENTED | `minSdk 28` |
| APP-003 | IMPLEMENTED | `AppContainer` lazy graph in `LumenApplication` |
| APP-017 … APP-020 | IMPLEMENTED | No account, no network permission, local-first storage |
| APP-004 … APP-016 | IN_PROGRESS | Process-death, low-memory and storage-full paths are partly handled (`onTrimMemory`, transaction-wrapped writes); no recovery tests |
| ONB-001 … ONB-010 | IMPLEMENTED | `OnboardingScreen` |
| PER-001 … PER-004, PER-007 … PER-009 | IMPLEMENTED | Runtime camera request, SAF/photo pickers, no broad storage permission |
| PER-005, PER-006, PER-012, PER-013 | IN_PROGRESS | Denial copy exists; no route to system app settings yet |
| PER-010, PER-011 | NOT_STARTED | Notifications, biometrics |

## Home, documents, folders

| IDs | Status | Notes |
| --- | --- | --- |
| HOM-001 … HOM-017, HOM-019, HOM-020, HOM-022 | IMPLEMENTED | `HomeScreen` |
| HOM-018, HOM-021 | NOT_STARTED | Remove-from-recent, contextual menu |
| DOC-001 … DOC-017, DOC-019 … DOC-023, DOC-025 … DOC-031, DOC-033 … DOC-040 | IMPLEMENTED | `LibraryScreen`, `DocumentRepository` |
| DOC-018, DOC-032 | IMPLEMENTED | Move dialog commits through `DocumentRepository.moveTo`; folder filtering in the repository |
| DOC-024 | NOT_STARTED | No recoverable delete bin |
| FLD-001 … FLD-007 | IMPLEMENTED | Create/rename/delete, name validation, duplicate guard, SET_NULL on delete |
| FLD-008 … FLD-011, FLD-015 … FLD-018 | IN_PROGRESS | Move commits from the library; nesting/move-from-folder UI still partial |
| FLD-012 … FLD-014 | IMPLEMENTED | Folder list with counts |

## Capture

| IDs | Status | Notes |
| --- | --- | --- |
| CAM-001 … CAM-012, CAM-015, CAM-018 | IMPLEMENTED | `CameraPane` (CameraX), lens switch, EXIF orientation. CAM-011 flash is a real torch: the toggle drives `CameraControl.enableTorch`, is released on dispose and is re-applied when the camera is rebound. Owner-reported as dead in build 3 — the parameter was never used — fixed in CR-010 |
| CAM-013, CAM-014, CAM-019, CAM-020 | IN_PROGRESS | Orientation baked via `ImageOrient`; no interruption/performance measurement |
| CAM-016, CAM-017 | NOT_STARTED | Disconnection and competing-access handling |
| SCN-001 … SCN-003, SCN-012, SCN-016 … SCN-025 | IMPLEMENTED | `ScannerScreen`, `QuadDetector`, `CropEditor`, `PerspectiveCorrector` |
| SCN-006 … SCN-009 | TESTED (JVM) | Geometric detection: box blur → Otsu over a five-step threshold ladder → connected components → convex hull → Visvalingam quad → least-squares side refinement → validation (convex, ≥42° interior angle, aspect ≤ 4.5, 8–97 % area, solidity ≥ 0.72, ≥35 % edge support) with a `clipped` flag when the outline touches the frame border. Finds a tilted or half-shadowed page; rejects shadow, speck and edge-free bright patches. `imaging/DocumentDetector.kt`, proven by `DocumentDetectorTest` (11 tests) and `QuadGeometryTest` (8). Camera behaviour on a device is still unrun — this is what the owner's report changed |
| SCN-004, SCN-005, SCN-010, SCN-011, SCN-013, SCN-014, SCN-015 | IMPLEMENTED | `FrameScoring` + `AutoCaptureScorer` over a CameraX `ImageAnalysis` stream: sharpness, motion and page-fill gates (fill ≥ 50 %, page fully inside the frame), six-frame run, repeat guard, progress bar, live outline in the viewfinder. The clipped-page gate is the fix for “sometimes only half the page” (CR-010) |
| SCP-001 … SCP-004, SCP-010 … SCP-018, SCP-020 | IMPLEMENTED | Mode selector, page count, review, naming, cancel-without-corruption. SCP-018/020 wrote pages into the document's own directory from CR-010 onwards (`saveScan` copies original + processed before the rows are written) |
| SCP-005 … SCP-009 | IN_PROGRESS | Mode tiles navigate to the generic scanner |
| SCP-019 | IMPLEMENTED | `DocumentRepository.addPageFromImage` appends gallery picks to an existing document |
| PAG-001, PAG-002, PAG-004 … PAG-006, PAG-009 … PAG-013 | IMPLEMENTED | `DocumentScreen` page grid, rotate, delete, position, and a tap-to-open full-screen page viewer with previous/next (CR-010: before it, a saved page could not be viewed at all) |
| PAG-003, PAG-007 | IMPLEMENTED | Long-press drag reorder commits through `PageDao.reorder`; gallery picks append pages |
| PAG-008, PAG-014, PAG-015 | NOT_STARTED | No replace-page, no undo |

## Image and editing

| IDs | Status | Notes |
| --- | --- | --- |
| IMG-001 … IMG-012, IMG-019 … IMG-029 | IMPLEMENTED | `ImageEnhancer` facade over `imaging/enhance/EnhancementPipeline`: a staged classical chain (`GrayOps`) — illumination estimate → flatten with a per-pixel gain guard → CLAHE in 8×8 tiles → edge-preserving denoise → unsharp mask → hue-safe white point — plus brightness/contrast and the Look/Crop comparison. CR-011 replaced the single curve, because one output curve cannot separate uneven lighting from local contrast, which is why compiled pages varied |
| IMG-003 | IMPLEMENTED + TESTED (JVM) | Enhancement output quality: paper is flattened to one white under a synthetic shadow (`flattenEqualisesAShadowAcrossThePage`), CLAHE expands a low-contrast ramp without breaking a uniform page, unsharp restores edge contrast, and a coloured stamp keeps its hue under `CLEAN_DOCUMENT`. `GrayOpsTest`, 0 failures. **A real photograph has not been run through it** — that stays a device test |
| IMG-007 | IMPLEMENTED + TESTED (JVM) | Uneven lighting / shadow removal: the illumination plane from a large box blur is divided out with a gain guard, so the shadowed and lit ends of a page read as the same white. `GrayOpsTest.flatten…`, 0 failures |
| IMG-017 | IMPLEMENTED + TESTED (JVM) | Black-and-white output uses Sauvola local thresholding (adaptive window) plus a despeckle pass, not a global threshold; the output is binary by construction and a stray speck is removed. `GrayOpsTest`, 0 failures |
| IMG-013 … IMG-016, IMG-018, IMG-020, IMG-030 | IN_PROGRESS | Noise and grain are handled by the pipeline's σ-gated denoise (`GrayOpsTest.denoiseRemovesAnIsolatedSpeckButKeepsTheEdge`); dedicated crease/glare/moiré repair and per-preset strength UI are still absent |
| IMG-AI / IMG-031 … IMG-044 | NOT_STARTED | Glare, crease, bleed-through, moiré repair |
| EDT-001 … EDT-009, EDT-027 … EDT-033 | IMPLEMENTED | Rotate, crop/perspective, filters, per-page settings, save |
| EDT-010 … EDT-026 | NOT_STARTED | Text, freehand, shapes, stamps, watermark, annotations, undo/redo |

## OCR, PDF, translation, AI

| IDs | Status | Notes |
| --- | --- | --- |
| OCR-001 … OCR-003, OCR-007 … OCR-014, OCR-016 … OCR-021, OCR-026 … OCR-032 | IMPLEMENTED | `OcrService` + ML Kit Latin recogniser; copy text; stored per page |
| OCR-004, OCR-005, OCR-022 … OCR-025 | NOT_STARTED (honest) | Arabic/Urdu/CJK models are not bundled and the UI says so instead of pretending |
| OCR-015 | IN_PROGRESS | Clipboard copy works; `.txt` file export not wired |
| PDF-001 … PDF-004, PDF-006, PDF-007, PDF-009, PDF-013, PDF-018 … PDF-026 | IMPLEMENTED | `PdfBuilder` (platform PdfDocument), atomic temp-then-rename |
| PDF-005, PDF-008, PDF-010 … PDF-012, PDF-014 … PDF-017 | IN_PROGRESS | Page size + Letter/A4/Legal/A5 supported; margins/quality not exposed in UI; metadata not written |
| PDF-027, PDF-028 | TESTED (JVM) | Searchable export: `pdf/TextPdfWriter.kt` writes PDF 1.4 with `DCTDecode` page images and invisible (`3 Tr`) Helvetica text positioned from OCR line boxes; `PdfBuilder.buildSearchable` streams one page at a time and falls back to the plain image PDF when no page yields text. Setting `searchable_pdf` (default on). `TextPdfWriterTest` re-opens the bytes with PDFBox and extracts the text (5 tests) |
| OCR-033 | TESTED (JVM) | OCR line boxes are mapped into the PDF text layer in page points, with a per-line `Tz` fit and WinAnsi escaping/transliteration. Covered by the text-extraction and escaping tests; the mapping from ML Kit boxes on a real photo is still device-unverified |
| PDF-V-001 … PDF-V-010, PDF-V-013 … PDF-V-016 | IMPLEMENTED | `PdfPageRenderer`, `PdfViewerScreen`, one page in memory at a time |
| PDF-V-011, PDF-V-012 | NOT_STARTED | Text selection, in-PDF search |
| PDF-E-001 … PDF-E-020 | NOT_STARTED | Merge/split/compress/extract not implemented |
| PDF-EDIT-001 … PDF-EDIT-012 | NOT_STARTED | Underlying-text editing deliberately absent rather than faked with overlays |
| TRN-001 … TRN-010 | NOT_STARTED | Needs a translation provider decision ([DECISION_LOG.md](DECISION_LOG.md)) |
| AI-001 … AI-011, AI-013 … AI-015 | NOT_STARTED | Provider abstraction is a documented seam, not code |
| AI-012 | IMPLEMENTED | Unavailable capability is labelled "Not in this build" in Tools |

## Security, signatures, special documents

| IDs | Status | Notes |
| --- | --- | --- |
| SEC-019, SEC-020, SEC-021 | IMPLEMENTED | Settings privacy section; no network permission at all |
| SEC-001 … SEC-018, SEC-022 … SEC-024 | NOT_STARTED | PIN, biometrics, Keystore, protected folders, PDF passwords |
| SIG-001 … SIG-007 | IMPLEMENTED | `SignatureScreen`, save/undo/delete, PNG written atomically |
| SIG-008 … SIG-016 | NOT_STARTED | Placement on pages, multi-page application, legal notice copy |
| ID-001 …, REC-001 …, BIZ-001 …, BOOK-001 …, WB-001 … | NOT_STARTED | Tiles exist and navigate to the generic scanner; dedicated pipelines absent |
| ERA-001 … ERA-015 | NOT_STARTED | Redaction absent; tile explicitly disabled |
| MEGA-001 … MEGA-010 | NOT_STARTED | Stitching absent |

## Import, export, sharing

| IDs | Status | Notes |
| --- | --- | --- |
| IMP-001 … IMP-008, IMP-011 … IMP-013 | IMPLEMENTED | SAF `OpenDocument` + `GetContent`, JPEG/PNG/PDF |
| IMP-009, IMP-010 | IN_PROGRESS | Size/type guards partial; corrupt files surface a message |
| EXP-001, EXP-006 … EXP-016 | IMPLEMENTED | PDF export, progress overlay, success navigation |
| EXP-002 … EXP-005 | NOT_STARTED | Image, text-file and DOCX export |
| SHR-001, SHR-006 … SHR-011 | IMPLEMENTED | FileProvider + Sharesheet, read-only URI grant |
| SHR-002 … SHR-005, SHR-012 | NOT_STARTED | Image/text/DOCX sharing |
| PRT-001 … PRT-008 | NOT_STARTED | Print framework adapter absent |
| CLD-001 … CLD-022 | NOT_STARTED (optional scope) | No provider connected; nothing claims synchronisation |

## Design, navigation, platform

| IDs | Status | Notes |
| --- | --- | --- |
| UI-001 … UI-021 | IMPLEMENTED | `theme/Color.kt`, `Type.kt`, `Theme.kt`, `components/Glass.kt`; blur is replaced by layered translucency (UI-005 partial) |
| UI-COMP-001 … UI-COMP-024, UI-COMP-026 … UI-COMP-028, UI-COMP-030 | IMPLEMENTED | `Glass.kt`, `DocumentCard.kt`, `SearchField.kt` |
| UI-COMP-025, UI-COMP-029 | NOT_STARTED | Page-selection sheet, annotation toolbar |
| UI-NAV-001 … UI-NAV-011, UI-NAV-013 | IMPLEMENTED | `LumenApp` NavHost + glass tab bar |
| UI-NAV-012, UI-NAV-014 | IN_PROGRESS | Edge-to-edge enabled; large-screen rail not implemented |
| UI-ANIM-001, UI-ANIM-004, UI-ANIM-005, UI-ANIM-009 | IN_PROGRESS | Tab tint, press scale, modal transitions; reduced motion not read |
| UI-ANIM-002, UI-ANIM-003, UI-ANIM-006 … UI-ANIM-008, UI-ANIM-010 | NOT_STARTED | |
| SET-001 … SET-018 | IMPLEMENTED | DataStore-backed settings screen |
| SET-019 | NOT_STARTED | Reset-all with confirmation |
| AND-001, AND-005 … AND-009, AND-011, AND-013, AND-016, AND-018, AND-024, AND-025 | IMPLEMENTED | minSdk 28, no post-28 API without guard, edge-to-edge, adaptive grids |
| AND-002 … AND-004, AND-010, AND-012, AND-014, AND-015, AND-017, AND-019 … AND-023, AND-026 | IN_PROGRESS / unverified | Not device-tested; foldable/tablet adaptation is layout-only |
| ACC-001 … ACC-010 | IN_PROGRESS | Content descriptions, 44 dp+ targets, scalable sp, contrast-checked tokens; screen-reader and TalkBack passes not run |
| LOC-001 … LOC-003, LOC-007 … LOC-010 | IN_PROGRESS | `strings.xml` covers navigation and the main screens; some copy is still inline |
| LOC-004 … LOC-006 | NOT_STARTED | Urdu/Arabic resources and RTL verification |

## Performance and reliability

| IDs | Status | Notes |
| --- | --- | --- |
| PERF-002 … PERF-008, PERF-010, PERF-012 … PERF-016 | IMPLEMENTED | IO/Default dispatchers, `inSampleSize` decoding, 1/8-heap LRU, one-page PDF rendering, progress overlays |
| PERF-001, PERF-009, PERF-011, PERF-017 … PERF-020 | IN_PROGRESS / unmeasured | No profiling, no frame timing, no benchmark. The CR-011 pipeline adds per-page maths over the whole plane and its cost has been reasoned about, not timed on a device |
| REL-001 … REL-004, REL-006, REL-007, REL-013, REL-015 | IMPLEMENTED | Room transactions, temp-then-rename writes, graceful missing-file fallbacks |
| REL-005, REL-008 … REL-012, REL-014 | IN_PROGRESS | Migration array exists and is empty; destructive fallback disabled |
| TEST-031 | TESTED (JVM) | Quad geometry and page detection suite: 19 tests, 0 failures, `:app:testDebugUnitTest` (includes clipped-page, edge-free-patch and shadow cases added in CR-010) |
| TEST-032 | TESTED (JVM) | Searchable-PDF suite: 5 tests, 0 failures, PDFBox text extraction; `:app:testDebugUnitTest` |
| TEST-033 | TESTED (JVM) | Exposure/colour suite: 6 `ToneCurve` tests — monotonicity, highlight separation, ≤6 of 256 tones clip to white, document-mode paper/ink, flat-plane identity, black point; 0 failures |
| TEST-034 | TESTED (JVM) | Enhancement-pipeline suite (CR-011): 13 `GrayOpsTest` tests, 0 failures — constant plane survives blur, a shadow is flattened, zero strength is an identity, CLAHE keeps a uniform page uniform and expands a ramp, denoise removes a speck but keeps the edge, unsharp restores edge contrast, Sauvola splits shadowed paper from ink and emits only 0/255, despeckle removes a stray pixel, B&W preset emits no grey, grayscale preset emits no colour, `CLEAN_DOCUMENT` keeps a stamp's hue, `ORIGINAL` is an identity. **43 tests total** |
| TEST-001 … TEST-030 | NOT_STARTED | No device, instrumentation or UI test has been executed; see [TEST_STRATEGY.md](TEST_STRATEGY.md) |

## Known-not-done summary

The number of `NOT_STARTED` rows above is large and deliberate. The honest position of build 0.1.0 is:

- **Working product slice:** onboarding → scan → corner adjust → enhance → save → organise → PDF → view → OCR → copy → share.
- **Not started:** advanced PDF manipulation and text editing, annotations, redaction, specialised capture pipelines, printing, cloud, security features, localisation, on-device automated tests.

No row above may be deleted. Progress moves by changing a status and attaching evidence.
