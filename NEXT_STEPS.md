# Next Steps

Exact, ordered, resumable. The first open item is the only one that may be started before the previous
finishes.

## 1. Prove it builds — DONE

`:app:assembleDebug` succeeds locally (JDK 17 + Gradle 8.7 + SDK 35) and in GitHub Actions, together with
`:app:testDebugUnitTest`, on every push to `main`. The workflow's steps — Compile, Unit tests, Upload unit
test report, Upload APK — all pass on the full source tree, and the resulting `app-debug.apk` reports
`com.lumenscan.app`, versionName `0.1.0`, minSdk 28, targetSdk 35.

The defects that had to be fixed to get there were, in the order they surfaced:

1. A stray `the val` modifier in `SettingsRepository.kt`.
2. A doc comment in `PerspectiveCorrector.kt` the lexer rejected — rewritten as `//` lines.
3. `ImageOrient.writeWith` returned `Unit`, so `runCatching { … }.getOrDefault(false)` produced `Any`.
4. `combine` was called with six flows; the typed overloads stop at five, so the sources are now folded
   in stages.
5. Missing `androidx.compose.runtime.getValue` import for `by produceState` (two files).
6. Fully-qualified `androidx.compose.foundation.clickable(…)` calls — an extension function cannot be
   called that way; imported and called on `Modifier` (six files).
7. `Icons.Rounded.InsertDriveFile` needs its own import, not a fully-qualified name.
8. `formatBytes` lives in `ui.components` and needed importing in `PdfViewerScreen`.
9. `Image(rotationZ = …)` does not exist; rotation now goes through `Modifier.graphicsLayer`.

Do not "fix" a compile error by deleting the feature. Fix the cause.

## 1b. Learn from the open-source scanners — DONE (2026-11-29)

Nine open-source Android scanners plus their curated lists were reviewed (REF-017…REF-024 in
`REFERENCE_RESEARCH.md`; techniques only, no code copied, nothing GPL). Three gaps were closed:

- **Real quad detection.** The projection-profile heuristic was replaced by Otsu segmentation → connected
  component → convex hull → Visvalingam simplification → least-squares side refinement → geometric
  validation, running on a luminance `IntArray` with no per-frame `Bitmap`. Tilted pages are now found.
- **Searchable PDF.** `TextPdfWriter` + `PdfBuilder.buildSearchable` write `DCTDecode` page images with an
  invisible (`3 Tr`) text layer built from the ML Kit line boxes; the setting `searchable_pdf` is on by
  default and the export falls back to an image-only PDF when no page yields text.
- **First executed tests.** JVM tests (geometry, detector, PDF round trip through PDFBox) run locally and
  in CI as a step of `android-ci.yml`.

Still open from this pass: detection accuracy on real clutter (a learned segmentation model is the honest
next lever, deliberately deferred for APK size and licence reasons), and reusing stored OCR instead of
re-running it at export time.

## 1c. Rebuild enhancement around the architecture document — DONE (2026-12-01)

The owner reported that compiled scans varied poorly. CR-011 replaced the single exposure curve with the
staged classical chain from the shared architecture document, in `imaging/enhance/GrayOps.kt`:
illumination flattening with a gain guard → CLAHE → edge-preserving denoise → unsharp mask → hue-safe white
point, with Sauvola thresholding and despeckle for the black-and-white preset. No dependency was added.

Evidence is JVM-only: `GrayOpsTest` (13 tests) proves each stage does what the document says on synthetic
planes; the suite is 43 tests, 0 failures. What it cannot prove is how a real photograph looks — that is
item 2.

Nothing is left open in this item except measurement: the stage strengths are analytic, and the cost of
the pipeline per page has not been timed on a device.

## 2. Device run — STARTED 2026-11-29 (owner installed a CI APK on a physical phone)

The first real run produced the first real defect report, recorded as CR-010. Five reports, five causes,
all fixed at source:

| Report | Cause | Fix |
| --- | --- | --- |
| Document not detected automatically | a single threshold chose one blob, so a shadowed page split in two | blur + five-step threshold ladder + edge-support/shape scoring |
| Auto-capture takes half a page | 32 % fill gate, border-clipped page accepted | 50 % fill, `clipped` blocks the shutter, live outline |
| Flash dead | the toggle never reached the camera | `CameraControl.enableTorch` |
| Auto correction over-exposes and burns colour | hard percentile stretch + per-channel multiplication | `ToneCurve` shoulder + luminance-delta transfer, and now the CR-011 pipeline on top |
| Saved documents cannot be opened | pages written to a session folder; no page viewer; empty PDF spun | canonical storage, `normaliseStorage` repair, tap-to-open viewer, explicit errors |

Still to do on this item — the next install tests the five fixes and the rebuilt enhancement:

- Install the current `lumen-scan-debug-apk`, cold start, scan a page at an angle in a dim room.
- Confirm the outline appears and turns green only when the whole page is inside the frame.
- Confirm the flash button lights the LED, and that auto-capture never fires on a cut-off page.
- **Scan the same page twice and compare**: the two compiled pages should now look like the same sheet
  under the same white, not one grey and one white — this is the point of CR-011.
- Scan a page half in shadow and a printed page with a coloured stamp; check that the shadow is gone and
  the stamp keeps its colour.
- Try the black-and-white preset on faint print under a shadow; it must stay readable rather than
  dissolving into one tone.
- Open an old saved document and a new one; both must show pages and open full-screen.
- Then: rotate, export PDF, open the viewer, run OCR and copy the text.
- Record the result in `TEST_STRATEGY.md`'s evidence format. Nothing here is `TESTED` until that line
  exists with a device, a build and an observed outcome.

If the pages are still not clean after this pass, tune from measurements rather than guesses: the stages
are independent functions in `GrayOps`, so each can be strengthened alone, and the pipeline options in
`EnhancementPipeline` are the single place a strength lives.

## 3. Close the obvious Phase 1–2 gaps

Done in an earlier pass:

- **Move-to-folder commits.** Every row of the dialog — including “Library root” — calls
  `DocumentRepository.moveTo` and clears the selection (DOC-032, FLD-008).
- **Drag-to-reorder pages.** Long-press a page tile and drag; the move is applied through
  `PageDao.reorder` on drop and cancelled drags restore the previous order (PAG-003).
- **Add page from gallery.** `GetMultipleContents` picks images into the open document, appended in
  pick order through `DocumentRepository.addPageFromImage` (PAG-007, SCP-019).
- **Auto-capture.** A CameraX `ImageAnalysis` stream scores every frame — Laplacian-variance
  sharpness, frame-to-frame motion and detected page coverage — and fires the shutter after six
  consecutive good frames, with a repeat guard and a progress bar on the shutter (SCN-004/005/
  010/011/013/014/015).

Still open in this item:

- Permanent permission denial → app settings route (PER-005/006).
- Thresholds and the auto-capture cadence need a real camera; they are compile-verified only.

## 4. Phase 4 remainder: PDF manipulation

Merge, split, extract, rotate, insert, duplicate, compress with quality control, encrypted-PDF open with
password prompt. This unlocks PDF-E-001…020 and TEST-015.

## 5. Phase 6 selection

Only after 1–4 are green: annotations (EDT-010…026), redaction (ERA-011…014 with true content removal),
then ID/receipt/card/book/whiteboard pipelines.

## Rules for this list

- Never reorder to pick something easier while a blocking item is open.
- Never mark an item done without evidence.
- When a new instruction arrives, log it in `CHANGE_REGISTER.md` first, then insert it here in the right
  place rather than at the end.
