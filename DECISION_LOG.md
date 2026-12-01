# Decision Log

Architectural decisions with rationale, alternatives and the trigger to revisit.

## D-001 · Native Kotlin + Jetpack Compose
**Date:** 2026-11-29 · **Status:** accepted
Compose is the only way to build one design language across API 28–35 without maintaining two view
systems. `minSdk 28` is comfortably inside Compose's supported range.
**Revisit if:** startup time on low-end API 28 devices fails the 2 s target.

## D-002 · Manual DI over Hilt
**Date:** 2026-11-29 · **Status:** accepted
One container, plain constructors, zero build-time cost. Hilt would add an annotation processor next to
Room's KSP for a graph with eight nodes.
**Revisit if:** the graph exceeds ~30 nodes or WorkManager/BroadcastReceiver injection is needed.

## D-003 · Platform `PdfDocument` / `PdfRenderer`
**Date:** 2026-11-29 · **Status:** accepted
Zero licence, zero native code, available since API 19/21, sufficient for image-backed scans. It cannot
edit existing PDF text (PDF-EDIT) — that remains a genuine gap rather than being faked with overlays.
**Revisit when:** PDF-E/PDF-EDIT work starts; evaluate a maintained renderer/writer then.

## D-004 · No OpenCV for geometry
**Date:** 2026-11-29 · **Status:** accepted
Perspective correction needs an 8×8 solve plus a mesh warp; both are ~150 lines here. OpenCV would add
20–40 MB and a native ABI matrix for operations already solved.
**Consequence:** edge detection is a geometric quad fit (Otsu → connected component → convex hull →
quad simplification → least-squares refinement), not contour finding. It is accurate on lit, high-contrast
pages and falls back to the full frame otherwise.
**Revisit if:** book curvature (BOOK-003), crease repair (IMG-035) or mega-scan stitching (MEGA-004) land.

## D-010 · Classical, staged enhancement instead of a single curve
**Date:** 2026-12-01 · **Status:** accepted (CR-011)
One exposure curve cannot undo uneven lighting and sharpening at the same time, which is why compiled
scans varied from page to page. The pipeline follows the shared architecture: illumination flattening,
CLAHE, edge-preserving denoise, unsharp mask, a hue-safe white point, and Sauvola for B&W. Every stage is
pure Kotlin over an `IntArray`, so it is JVM-testable, deterministic and adds no dependency.
**Cost:** more per-page maths than a lookup curve; measured only by unit assertions, not yet by a device
timing.
**Revisit if:** a device timing shows enhancement dominating save latency, or if a learned dehazing model
is ever bundled deliberately.

## D-005 · Layered translucency instead of real blur
**Date:** 2026-11-29 · **Status:** accepted
`Modifier.blur` silently does nothing below API 31. Two visual languages across the supported range is
worse than one deliberate, consistent material.
**Revisit if:** minSdk rises to 31, or a RenderScript/AGSL fallback is worth the complexity.

## D-006 · One-shot enhancement, no destructive accumulation
**Date:** 2026-11-29 · **Status:** accepted
Enhancement always starts from the original capture and writes a new processed file. Re-editing never
compounds compression (IMG-024), and originals stay intact for comparison (IMG-043) or a future undo.
**Cost:** two files per page (~2× storage). Accepted for data safety.

## D-007 · Repository as the single write path
**Date:** 2026-11-29 · **Status:** accepted
Every mutation of documents, pages, folders, OCR and signatures goes through `DocumentRepository`, which
owns the transaction boundaries and the file cleanup. This is what makes REL-001/REL-012 testable.

## D-008 · No account, no network permission
**Date:** 2026-11-29 · **Status:** accepted
The manifest requests no `INTERNET` permission. Cloud features (CLD) therefore cannot be silently
half-enabled: adding them is a visible, reviewable change.

## D-009 · Honest capability reporting over feature theatre
**Date:** 2026-11-29 · **Status:** accepted
Tools that are not implemented are labelled "Not in this build" and disabled. OCR languages without a
model return `Unavailable`. This costs apparent completeness and protects the user from silent failure.
