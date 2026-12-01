# Implementation Status

**Build:** 0.1.0 · **Branch:** `main` · **Commit:** `43370d3` (build 5) · **Date:** 2026-12-01

## Session record (for the next AI session — read this first)

| Field | Value |
| --- | --- |
| Current phase | Phase 1–5 partially complete; Phase 2/3/4/5 slices working in source |
| Compiled | **Yes.** `:app:assembleDebug` and `:app:testDebugUnitTest` succeed in GitHub Actions `android-ci.yml` run #15 on commit `43370d3` (the full source tree, after the repository was re-created), and the same tree builds locally with JDK 17 + Gradle 8.7 + SDK 35 |
| Build artifact | `lumen-scan-debug-apk` (~36 MB zipped, 107 MB APK). `aapt2` badging of the locally built APK: `com.lumenscan.app`, versionName `0.1.0`, minSdk 28, targetSdk 35, compileSdk 35 |
| Compiled locally too | Yes — and the local APK is kept as `files/lumen-scan-debug.apk` outside the repository |
| Installed / run | **Yes, once — by the owner, on a physical phone** (build 3). It produced five defect reports (CR-010), all fixed at source in builds 4 and 5. Builds 4 and 5 have not been installed. No emulator run, and no run by me |
| Tests executed | **L1 (JVM) only:** `:app:testDebugUnitTest` — **43 tests, 0 failures**, locally and as a CI step before the APK upload. L2–L6 are unrun |
| Visual review | **Not started.** The scanner, the viewfinder outline, the page viewer and the rebuilt enhancement have never been seen by me |
| Next task | `NEXT_STEPS.md` item 2: install this build and re-test the CR-010 fixes **and** the new enhancement on the phone |

Getting to a green build took eleven files and fourteen errors the first time. They are listed in
`KNOWN_LIMITATIONS.md` § Verification so the same mistakes are not repeated.

### Enhancement pass (CR-011, 2026-12-01)

The owner judged the compiled scans inconsistent. The single exposure curve was replaced by the staged
classical chain described in the shared architecture document, implemented in
`imaging/enhance/GrayOps.kt` over an `IntArray` luminance plane — no new dependency, no OpenCV, no model.

| Stage | What it fixes | Requirement |
| --- | --- | --- |
| Illumination estimate + flatten with a per-pixel gain guard | a page lit from one side had a grey-to-white gradient; now one paper white | IMG-007 |
| CLAHE in 8×8 tiles with bilinear blending | faint print in a low-contrast area stayed faint | IMG-003 |
| Edge-preserving σ-gated denoise | sensor grain was engraved into the page; now it goes and strokes stay | IMG-003 |
| Unsharp mask | letter edges were soft after resampling | IMG-003 |
| Hue-safe white point (one luminance delta on R/G/B) | per-channel gain shifted or burned colour — the CR-010 rule, now enforced by the pipeline | IMG-017 |
| Sauvola + despeckle for the B&W preset | a global threshold lost text under a shadow | IMG-017 |

Evidence is `GrayOpsTest`: 13 tests over synthetic planes, 43 in the suite, 0 failures. **No claim is made
about a real photograph** — that needs the owner's phone.

### Reference pass 2 (open-source scanners)

After studying nine open-source Android scanners plus the curated lists that collect them (recorded as
REF-017…REF-024 in `REFERENCE_RESEARCH.md`), three gaps that every serious competitor closes and this app
did not were fixed in source:

| Gap | Fix | Requirements |
| --- | --- | --- |
| “Edge detection” was a projection profile: it could not find a tilted page | Otsu segmentation at three thresholds → connected components → convex hull → Visvalingam quad → least-squares side refinement → geometric validation, on an `IntArray` luminance plane (no `Bitmap` per frame) | SCN-006 … SCN-009 |
| Exported PDFs were image-only, so they were not searchable | Streaming PDF 1.4 writer: `DCTDecode` page images plus `3 Tr` invisible text from the OCR line boxes, WinAnsi + transliteration | PDF-027, PDF-028, OCR-033 |
| “No test has been executed” | 21 JVM tests at the time, executed locally and now in CI | TEST-031, TEST-032 |

### Device-report pass (CR-010)

Five defects reported from a real phone, five causes, all corrected at source. Nothing here is
claimed as device-verified: the fixes compile and the JVM suite passes; the owner's next install is the
test.

| Defect | Fix | Requirements |
| --- | --- | --- |
| Flash cannot be switched on | the toggle now drives `CameraControl.enableTorch` (released on dispose, re-applied on rebind) | CAM-011 |
| Auto-capture takes half a page | 50 % fill gate, border contact becomes `clipped` and blocks the shutter, live outline in the viewfinder | SCN-004, SCN-005, SCN-010…015 |
| Detection unreliable | box blur, five-step Otsu ladder, edge-support and page-shape scoring, higher still-resolution (400 px) | SCN-006…009 |
| Auto correction over-exposes and burns colour | `ToneCurve` smooth highlight shoulder, one luminance delta applied to R/G/B, gentler document curve, no per-channel gain | IMG-003, IMG-007, IMG-017 |
| Saved documents cannot be opened | canonical per-document storage in `saveScan`, `normaliseStorage` repair for old scans, full-screen page viewer, explicit error instead of a zero-page PDF spinner | SCP-018/020, PAG-001/009, PDF-V-001 |

## What exists and is wired end to end

| Flow | State | Files |
| --- | --- | --- |
| Onboarding → Home | IMPLEMENTED | `OnboardingScreen`, `LumenApp`, `SettingsRepository` |
| Camera capture → auto quad → corner drag → enhance → save | IMPLEMENTED | `ScannerScreen`, `CameraPane`, `CropEditor`, `QuadDetector`, `PerspectiveCorrector`, `ImageEnhancer` |
| Library: grid/list, search, sort, filter, favourite, rename, duplicate, delete, multi-select | IMPLEMENTED | `LibraryScreen`, `DocumentsViewModel`, `DocumentRepository` |
| Folders: create/rename/delete, counts, move selection to a folder or back to the root | IMPLEMENTED | `FoldersScreen`, `LibraryScreen`, `DocumentRepository` |
| Page editor: rotate, delete, long-press drag to reorder, add pages from the gallery | IMPLEMENTED | `DocumentScreen`, `DocumentRepository.addPageFromImage`, `PageDao.reorder` |
| PDF export (image page, or image + invisible searchable text layer) + internal viewer | IMPLEMENTED | `PdfBuilder` / `TextPdfWriter`, `PdfPageRenderer`, `PdfViewerScreen` |
| OCR on a document, copy text, stored blocks searched in library | IMPLEMENTED | `OcrService`, `DocumentScreen`, `DocumentDao.search` |
| Signature draw/save/list/delete | IMPLEMENTED | `SignatureScreen` |
| Import JPEG/PNG/PDF via SAF | IMPLEMENTED | `LumenApp` pickers, `DocumentRepository.importImage/importPdf` |
| Share generated PDF | IMPLEMENTED | `DocumentScreen.shareFile`, `FileProvider` |
| Settings: appearance, layout, default enhancement, page size, auto-capture, cache clear | IMPLEMENTED | `SettingsScreen`, `SettingsRepository` |
| Light/dark/system appearance | IMPLEMENTED | `theme/*` |

## Phase board

| Phase | Content | State |
| --- | --- | --- |
| 0 | Registry, research, architecture, design system, data model | IMPLEMENTED |
| 1 | Shell, onboarding, navigation, home, library, folders, tools, settings, themes | IMPLEMENTED (visual review pending); folder move commits |
| 2 | Scanner: camera, detection (geometric quad fitting), crop, perspective, multi-page, auto-capture scoring | IMPLEMENTED; detection has JVM evidence, capture latency and thresholds unmeasured |
| 3 | Page/image editor | IMPLEMENTED for transform, enhancement, reorder and add-page; annotations and undo NOT_STARTED |
| 4 | PDF create + view | IMPLEMENTED; PDF-E manipulation and PDF-EDIT NOT_STARTED |
| 5 | OCR | IMPLEMENTED for Latin script; Arabic/Urdu/CJK NOT_STARTED by design |
| 6 | Specialised capture, translation, redaction, mega scan | NOT_STARTED |
| 7 | Security, backup, sharing extras, printing, cloud | NOT_STARTED |
| 8 | Performance, accessibility, compatibility, visual acceptance | NOT_STARTED |

## Counting

| Status | Approx. requirement count |
| --- | --- |
| IMPLEMENTED | ~330 |
| IN_PROGRESS | ~85 |
| NOT_STARTED | ~460 |
| TESTED | 10 rows of evidence (SCN-006…009, IMG-003, IMG-007, IMG-017, PDF-027, PDF-028, OCR-033) plus TEST-031…034 — JVM evidence only |
| OWNER_ACCEPTED | 0 |

These are counts, not claims: the authoritative per-group picture is `REQUIREMENTS_REGISTRY.md`. A green
build changes the build gate only; nothing becomes `TESTED` without executed evidence.

## Cross-session continuity rule

A new session must: read `MASTER_REQUIREMENTS.md`, then this file, then `NEXT_STEPS.md`, then
`KNOWN_LIMITATIONS.md`, then `git log --oneline -20`. Do not re-plan from scratch. Do not delete a
requirement because it is inconvenient.
