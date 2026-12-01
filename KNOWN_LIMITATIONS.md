# Known Limitations

Written to be read by the next developer, not to be flattering.

## Verification

1. **It compiles, and it has now been installed once.** `:app:assembleDebug` succeeds locally (JDK 17,
   Gradle 8.7, SDK 35) and in GitHub Actions, together with the unit tests; the APK reports
   `com.lumenscan.app`, versionName `0.1.0`, minSdk 28, targetSdk 35. The owner installed one CI build on a
   physical phone, which is the only device run this project has had.
2. **The app has never been driven by me on a device or emulator.** I have no phone and no emulator in
   this environment, so there is no screenshot, no timing and no crash log from me. Anything below that
   says “fixed” means *compiles and passes its JVM test* — not *seen working*.
3. **Forty-three JVM tests exist, in five areas.** Quad geometry (8), page detection (11), the exposure
   curve (6), the searchable-PDF round trip (5) and the staged enhancement pipeline (13) run locally and
   in CI with 0 failures. Nothing here touches a camera, a database, a screen or the file system, so
   requirements outside those areas remain at most `IMPLEMENTED`.

### Defects the owner's phone found (2026-11-29)

Five reports, five separate causes, all fixed at source in CR-010. They are listed because they show
where compile-time confidence was misplaced:

| Report | Cause | Fix |
| --- | --- | --- |
| Detection is still not automatic | One Otsu threshold picked a blob; a shadowed page split, so the wrong region won | Box blur, five-step threshold ladder, edge-support and page-shape scoring (`DocumentDetector`) |
| Auto-capture takes half a page | Fill gate was 32 % of the frame and a page cut off by the border still counted | 50 % fill, border contact becomes `clipped` and blocks the shutter, live outline shows green/amber |
| Flash cannot be switched on | `flashEnabled` reached `CameraPane` and was never used — no torch call existed | `CameraControl.enableTorch`, released on dispose, re-applied on rebind |
| Auto correction over-exposes and burns colour | Percentile stretch to 255 plus a per-channel multiplier | `ToneCurve` highlight shoulder + one luminance delta applied to R/G/B, then the CR-011 pipeline |
| Saved documents cannot be opened | Pages were stored in `original/session-…/`, not `original/<docId>/`; no page viewer existed; an empty PDF spun forever | Canonical copy in `saveScan`, `normaliseStorage` repair on open, tap-to-open page viewer, explicit errors for empty PDFs |

### Defects the first real build found

Fourteen errors in eleven files, all fixed at the cause rather than by deleting code:

| Symptom | Cause | Files |
| --- | --- | --- |
| `Expecting a top level declaration` | a stray `the val` modifier | `SettingsRepository.kt` |
| `Closing bracket expected` | a doc comment the lexer rejected | `PerspectiveCorrector.kt` |
| `Return type mismatch: Boolean, actual Any` | `writeWith` returned `Unit` | `ImageOrient.kt` |
| `SuspendFunction6 … expected SuspendFunction1` | `combine` has typed overloads only up to five flows | `DocumentsViewModel.kt` |
| `State has no method getValue` | missing `androidx.compose.runtime.getValue` import | `DocumentCard.kt`, `DocumentScreen.kt` |
| `Unresolved reference 'clickable'` | an extension function called fully qualified | six UI files |
| `Unresolved reference 'InsertDriveFile'` | an icon needs its own import, not a qualified name | `Glass.kt` |
| `Unresolved reference 'formatBytes'` | the helper lives in `ui.components` | `PdfViewerScreen.kt` |
| `None of the following candidates is applicable` | `Image(rotationZ = …)` does not exist | `DocumentScreen.kt` |

## Functional gaps (by design in this pass)

4. **Corner detection is geometric, not learned.** A box blur feeds Otsu, which is tried at five
   thresholds; the largest bright component's boundary becomes a convex hull, is simplified to four
   corners, the sides are re-fitted by least squares, and the result must be convex, page-shaped, mostly
   solid, ≥42° at every corner and have at least 35 % of each side sitting on a real luminance edge. The
   best-scoring candidate wins instead of the first one that survives. It still fails where a learned
   model would not: a white page on a white desk, a dark or strongly coloured page, a patterned page that
   fills the frame, or heavy clutter touching all four edges. On failure the quad is `null` and the app
   falls back to the full frame; manual corner drag remains the reliable path, and SCN-020/021 stay
   IN_PROGRESS. **No real camera frame has ever been run through this detector by me** — the owner's next
   install is the first honest accuracy test.
5. **No curvature correction** (BOOK-003), no crease/glare/moiré repair (IMG-031…044).
6. **No annotations, stamps, watermarks, freehand or text on pages** (EDT-010…026). Documents can be
   transformed and enhanced, not marked up.
7. **No PDF manipulation** beyond create/view (PDF-E, PDF-EDIT). Nothing fakes text editing with overlays.
8. **No redaction.** The ERA group is unimplemented; the Tools tile says so. This matters: users must not
   believe a black rectangle here is stored in a redacted file.
9. **OCR is Latin script only.** The bundled ML Kit model reads English/French/German/Spanish etc.
   Arabic, Urdu and CJK return `Unavailable` — no silent empty result, but also no support.
10. **Signatures are images, not digital signatures** (SIG-015). They can be drawn, saved and deleted, but
    not yet placed onto a page, because page overlay storage does not exist yet.
11. **No PIN, biometrics, protected folders or encrypted PDF output** (SEC group).
12. **No printing, no cloud, no backup** (PRT, CLD). The app requests no network permission at all, so
    cloud cannot be half-enabled by accident.
13. **Specialised capture pipelines are absent.** ID card, receipt, business card, book and whiteboard
    tiles navigate to the generic scanner; the mode-specific processing is not implemented.
14. **No undo/redo** anywhere yet (PAG-014, EDT-025/026).
15. **Auto-capture is still tuned blind.** Six consecutive frames must pass the sharpness (Laplacian
    variance), motion, ≥50 % fill and “page fully inside the frame” gates. The numbers and the 2.5 s repeat
    guard are analytic, not measured: on a very bright or very dark scene the fill gate may never be met,
    and on a phone held close the page may stay clipped. The frame loop analyses ≤160 px every third frame,
    with a five-candidate threshold sweep, so its CPU cost went up and has not been profiled on a device.
    The viewfinder outline is the affordance meant to make this tunable by the user, not only by me.
16. **Page reordering drags only within the visible grid.** The gesture maps the finger onto the grid
    rectangles captured at drag start; there is no auto-scroll while dragging, so a page cannot be
    dragged past the bottom of the screen in one motion. Long documents need several drags.
17. **Add-page-from-gallery copies the image as-is.** It appends a page and leaves the original pixels
    untouched — no perspective detection or enhancement is applied to imported pages, and the document
    type is not changed to reflect mixed content.
18. **The enhancement stages are tuned analytically, not measured.** The illumination radius, the CLAHE
    clip limit, the denoise window and the unsharp strength in `EnhancementPipeline` come from the
    architecture document and from reasoning about a 1600–2600 px page, not from a device sweep. They are
    deliberately conservative: flattening is gain-guarded so it cannot blow a dark corner up to white, and
    the white point can only lift, never clip a channel on its own. If a real page still looks flat or
    still shows a cast, the fix is to strengthen one stage at a time and look at the result — not to add a
    second global curve on top. It also has no measured cost: the pipeline processes the whole plane
    several times per page and nobody has timed it on a phone.

## Design/language

19. **No real backdrop blur.** Layered translucency approximates the Liquid Glass material; on API 31+ a
    true blur could be added, but the design must keep working on 28.
20. **Large screens get adaptive grids, not an adaptive navigation rail** (UI-NAV-014).
21. **Localisation:** only English strings exist. `strings.xml` covers navigation and primary copy, but some
    sentences are still inline in Kotlin, so LOC-002 is IN_PROGRESS, not done.
22. **Reduced-motion and screen-reader passes have not been run** (ACC, UI-ANIM-009).

## Data safety notes

23. Originals and processed copies are both kept per page, roughly doubling storage. This is deliberate
    (IMG-001) and must be surfaced in a future storage screen (SET-009).
24. Deleted documents are removed immediately; there is no recoverable bin (DOC-024). A confirmation
    dialog guards the destructive action.
25. **The PDF text layer is Latin-only (WinAnsi).** Characters outside it are omitted from the layer rather
    than corrupted, and Turkish/Azeri letters with no WinAnsi code point are folded (`şoğuk` is stored as
    `soguk`, `İstanbul` as `Istanbul`). Searching the PDF for the exact accented word can therefore miss;
    the visible page image is unaffected. A Unicode font with an embedded subset would fix this and is the
    next step if non-Latin exports matter.
26. **Searchable export runs one OCR pass per page at export time**, so it costs seconds per page and the
    export overlay shows no page counter. A 20-page document is noticeably slower than image-only export.
    OCR results already stored by “Run OCR” for a page are not reused by the export path yet.
27. **The searchable path is younger than the image path.** `PdfBuilder.buildSearchable` writes the file
    itself instead of going through the platform `PdfDocument`; if it throws mid-document the temp file is
    discarded and the export fails rather than falling back automatically (the fallback covers only the
    “no page produced text” case). Only the JVM test suite and a real PDF reader (PDFBox) have seen its
    output — no Android device has.
28. **Documents saved by builds before CR-010 are repaired lazily.** `normaliseStorage` runs when a
    document is opened, so an older scan that is never opened keeps its session-folder paths and still
    shows no cover in the library. Nothing is lost — the files are intact — but the repair is not a
    background migration.
29. **The page viewer shows a cached bitmap at up to 1400 px**, not the original resolution, and has no
    pinch-zoom. It is a reader, not an editor.
30. **The viewfinder outline assumes the preview and the analysis stream share a 4:3 crop.** Both are
    requested at 4:3, but a device that silently overrides the aspect ratio would draw the outline
    offset. If the outline looks wrong while the saved crop looks right, check this first.
