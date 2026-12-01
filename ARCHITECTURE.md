# Architecture

## Shape

A single Gradle module (`:app`) with strict package-level separation, not a multi-module build.

**Why consolidated (permitted by the master spec):** a multi-module split buys parallel build time
and enforced API boundaries, both of which matter once there are several contributors and a CI cache.
At build 0.1.0 they would cost extra Gradle configuration and slow down the very first compile without
changing any behaviour. Every capability keeps its own package so a later split is mechanical:

| Package | Role | Future module |
| --- | --- | --- |
| `com.lumenscan.app.data.db` | Room schema, DAOs | `core-database` |
| `com.lumenscan.app.data.repo` | Repository, the only write path | `core-data` |
| `com.lumenscan.app.data.storage` | File layout, atomic writes | `core-storage` |
| `com.lumenscan.app.data.prefs` | DataStore settings | `core-preferences` |
| `com.lumenscan.app.imaging` | Enhancement, detection, correction, thumbnails | `core-imaging` |
| `com.lumenscan.app.pdf` | Create and render | `core-pdf` |
| `com.lumenscan.app.ocr` | Engine abstraction + ML Kit implementation | `core-ocr` |
| `com.lumenscan.app.ui.theme` | Design tokens | `core-design-system` |
| `com.lumenscan.app.ui.components` | Shared components | `core-ui` |
| `com.lumenscan.app.ui.screens` | Feature screens | `feature-*` |
| `com.lumenscan.app.di` | Composition root | `app` |

## Layering rules

1. Composables never touch a DAO. They call `DocumentRepository` through a ViewModel or a
   `rememberCoroutineScope` for one-shot actions.
2. `imaging`, `pdf` and `ocr` packages have no Compose or Room dependency; they take a `File` or a
   `Bitmap` and return one. That keeps them unit-testable and reusable by a future WorkManager job.
3. Every IO call is explicitly dispatched: `Dispatchers.IO` for disk, `Dispatchers.Default` for pixel
   maths. No blocking work on the main thread.
4. Failures are values (`Result`, sealed `OcrOutcome`), surfaced to the user as copy, never swallowed.
5. One write path for files (`FileStore`) and one for state (`DocumentRepository`).

## Dependency injection

Manual container (`AppContainer`) held by `LumenApplication`. No Hilt, no KAPT beyond Room's KSP.
Reasoning in [DECISION_LOG.md](DECISION_LOG.md#d-002).

## Threading model

| Work | Dispatcher |
| --- | --- |
| Room queries | Room's own executor, awaited from `Dispatchers.IO` |
| Enhancement / homography | `Dispatchers.Default` via `produceState` |
| File reads/writes, PDF build, OCR input decoding | `Dispatchers.IO` |
| Camera binding | main thread via `ProcessCameraProvider` future |
| Frame analysis (auto-capture) | one CameraX `ImageAnalysis` executor thread |

Structured concurrency only: every coroutine is launched from a ViewModel or a composition scope, so
leaving the screen cancels the work (no leaked page bitmaps).

## Image pipeline

```
CameraX JPEG (EXIF orientation)
  → ImageOrient.decodeUpright(maxEdge)      // orientation applied once
  → QuadDetector.detect()                   // Otsu → component → hull → quad → refine, or Quad.FULL
  → [user drags corners in CropEditor]
  → PerspectiveCorrector.correct(quad)      // homography + drawBitmapMesh
  → ImageEnhancer.enhance(mode, brightness, contrast)
  → ImageOrient.writeJpeg(processed)        // temp file then rename
```

There are two quality tiers: `PREVIEW_MAX = 720` for on-screen work and `EXPORT_MAX = 2600` for the
saved page. Originals are never modified or deleted (IMG-001, IMG-024).

### Enhancement stages (CR-011)

`ImageEnhancer` is a facade; the work happens in `imaging/enhance/EnhancementPipeline` over an `IntArray`
luminance plane held by `GrayOps`. Every operator is pure Kotlin, so the whole pipeline is JVM-testable
and adds no dependency.

```
luminance plane
  → boxBlur (large radius)          illumination estimate
  → flatten(strength)               divide by illumination, gain guarded per pixel
  → clahe(tiles, clipLimit)         8×8 tiles, bilinear blend, histogram clip
  → denoise(strength)               edge-preserving: only pixels within a noise band are averaged
  → unsharp(strength)               edge crispness
  → white point                     one luminance delta applied to R/G/B (hue preserved)
```

The black-and-white preset replaces the tail with `sauvola(window)` → `despeckle`, a local threshold
that survives a shadow where a global one cannot. `ORIGINAL` returns the input untouched. Presets and
slider ranges live in `EnhancementOptions` / `EnhancementPipeline` so the UI never carries image maths.

## PDF

Creation uses the platform `android.graphics.pdf.PdfDocument` — no licence, no native library, safe on
API 28. Pages are decoded one at a time and recycled immediately, so a 200-page document peaks at one
bitmap. The searchable path (`TextPdfWriter` via `PdfBuilder.buildSearchable`) streams `DCTDecode` page
images with an invisible `3 Tr` text layer built from the ML Kit line boxes. Rendering uses `PdfRenderer`
with the same one-page discipline.

## Extensibility seams

- `OcrEngine` interface: swap in Tesseract or an on-device model without touching UI.
- `FileStore` layout: a cloud provider would read the same tree rather than duplicating it.
- `DocumentRepository`: a sync engine observes the same entities and outlives this build.
- `AppSettings`: new preferences are additive keys, no migration.

## Deliberate non-choices

- **No OpenCV.** A 20–40 MB native dependency for four geometric operations this app already solves in
  ~150 lines of Kotlin, and for enhancement operators that `GrayOps` implements in the same way.
  Reassess if curvature correction (BOOK-003) is implemented.
- **No Tesseract.** Its language packs would genuinely enable Arabic/Urdu (OCR-004/005), but the APK
  grows by tens of MB per script and the model must be shipped or downloaded. Recorded as a decision,
  not a silent omission.
- **No Compose blur.** `Modifier.blur` is a no-op below API 31, which would make the design language
  inconsistent across the supported range. Layered translucency gives a stable result on API 28+.
