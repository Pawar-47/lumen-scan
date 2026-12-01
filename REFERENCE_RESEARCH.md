# Reference Research — CamScanner

**Method:** public documentation only (official site, official FAQ, App Store and Google Play listings).
No reference-app session was performed on a device, so anything about *screen behaviour* rather than
*documented capability* is marked **UNVERIFIED** and is never presented as an observation.

Sources:

- `https://www.camscanner.com/` (product overview)
- `https://www.camscanner.com/capabilities` (feature overview)
- `https://www.camscanner.com/faq` and `?category=download-purchase`, `?category=create-save`
- `https://www.camscanner.com/user/premium` (Basic vs Premium matrix)
- `https://apps.apple.com/us/app/camscanner-pdf-scanner-app/id388627783`
- `https://play.google.com/store/apps/details?id=com.intsig.camscanner`

## REF-001 … REF-006 · Product identity and documented capability

| Ref | Finding |
| --- | --- |
| REF-001 | Developer is INTSIG. iOS listing describes it as "all-in-one scanner", document scanner + PDF converter, 58 languages, 399.2 MB download |
| REF-002 | Android listing: "CamScanner- scanner, PDF maker", 500M+ downloads, contains ads, in-app purchases, 4.6/5 |
| REF-003 | Official site positions the product as *scan → edit PDF → convert → sync → AI tools*, plus a separate free web PDF-tool suite |
| REF-004 | App Store version history is public; for this project the relevant signal is that capabilities arrive incrementally (AI tools are recent additions) rather than in one release |
| REF-005 | Official screenshots: camera capture, document grid, PDF tools, account/paywall |
| REF-006 | Documented capability list below |

### Documented capabilities (paraphrased, not quoted copy)

- **Capture:** multiple pages, books, IDs; automatic edge detection, auto-crop, perspective straightening;
  AI cleanup of cluttered backgrounds, shadows, finger marks, screen moiré and show-through.
- **Post-capture editing:** manual crop re-adjustment (from the capture thumbnail, or Edit → Rotate & Crop,
  or batch image processing), enhancement modes, page reorder, delete.
- **OCR:** text extraction in 41 languages (incl. Chinese, English, Japanese, Korean); "standard" vs
  "advanced" extraction; export of recognised text.
- **PDF:** create, merge, split, compress, reorder, annotate, watermark, sign; extract/convert to Word,
  Excel, PPT, JPG; online PDF tools are offered free on the web.
- **Signatures:** premium; scan a handwritten signature or import JPG/PNG; up to 10 saved templates.
- **ID scanning:** a dedicated ID mode that produces a copy on one sheet; batch mode can capture both
  sides of an ID/bank card consecutively onto one A4 page.
- **Other modes:** Jigsaw (several document pages composited onto one A4), ID photo, Mega Scan,
  AI photo translation, old-photo restoration, tamper/Photoshop detection, CountCam.
- **Organisation:** folders, rename (duplicate names are rejected), multi-select, batch operations.
- **Cloud:** account-based sync across phone/tablet/web, trash retention, team folders and access
  management.

## REF-007 … REF-012 · Entitlements, accounts, offline behaviour

| Ref | Finding |
| --- | --- |
| REF-010 | Two account tiers. **Basic:** 1 GB cloud, 7-day trash, standard OCR unlimited on mobile, advanced OCR 3 free uses. **Premium:** 10 GB, 30-day trash, 1000 advanced OCR/month, image→Word/Excel, no ads, no PDF watermark, e-signature, ID photo quota |
| REF-011 | An account is required for sync, team folders and cross-device access; scanning itself works before sign-up |
| REF-012 | Scanning, local OCR (standard) and PDF creation are documented as available on the device; conversion/AI tools and sync depend on service |
| REF-013 | Web PDF tools and cross-platform sync are server-side |
| REF-008 | **Platform difference:** the iOS App Store lists a free app *and* a separate paid app (with no ads, no watermark, 100 OCR/month); the Android listing is a single app with ads plus in-app purchases |
| REF-009 | Recent additions are AI-oriented: AI enhancement, AI translation, Mega Scan, tamper detection |

## REF-014 … REF-016 · Workflows and uncertainty

| Ref | Finding |
| --- | --- |
| REF-014 | Documented multi-screen workflows: capture → thumbnail → crop/enhance → document → PDF tools → export; and library → document → edit → sign → export |
| REF-015 | Book/ID modes and batch capture are documented as mobile-specific |
| REF-016 | **Unverified:** exact screen layouts, navigation structure, gesture set, empty/error states, and whether every AI feature is on-device or server-side. None of these are asserted anywhere in this project's design documents |

## What this project takes, and what it deliberately does not

**Taken as benchmark:** the capability set (atomic requirements), the local-first workflow order, the
notion of scan modes, the importance of manual crop correction, and the entitlement boundary
(free scanning + premium extras) as a *product* pattern.

**Not taken:** any artwork, icon, font, wording, layout copy, or proprietary asset. Lumen Scan's visual
language is original (see [UI_DESIGN_SPECIFICATION.md](UI_DESIGN_SPECIFICATION.md)) and its interface copy
was written for this project.

**Deliberate divergence:** Lumen Scan has no account, no ads, no watermark and no network permission. Cloud
and AI-provider features are optional seams (CLD, AI groups) rather than prerequisites.

## Pass 2 — open-source Android scanners (2026-11-29)

Second reference pass, this time over open-source Android scanners rather than the commercial benchmark.
Method: public READMEs, project sites and repository documentation only. No source code was copied; what
follows is a technique review, and every claim is tied to a public description rather than inferred.

Studied: MakeACopy (`egdels/makeacopy`), FairScan (`pynicolas/FairScan`), OSS Document Scanner
(`ossappscollective/OSS-DocumentScanner`), FOSScanner, OpenScan, ScanFromCam, Document Scanner PDF,
`ujjawal200` Document-Scanner, OnlyScans, plus the curated awesome-lists and the `document-scanner` GitHub
topic that collect them.

| Ref | Finding |
| --- | --- |
| REF-017 | **FairScan** (GPLv3): detection is a custom segmentation model run through LiteRT, not a classical edge heuristic; OpenCV handles perspective correction and enhancement, Tesseract does OCR, PDFBox-Android writes the PDF. Product stance is “automatic, no fine-grained manual control” |
| REF-018 | **MakeACopy**: a custom-trained model (DocQuadNet, ONNX) finds the page and *snaps* the outline onto the paper's edge so a printed border line is not mistaken for the page edge; PaddleOCR provides OCR; searchable PDFs are produced with a **glyphless text layer**. Distributed in Light (Latin) and Full (multi-script) editions because the models and fonts dominate APK size |
| REF-019 | **OSS Document Scanner**: OpenCV-based contour detection; auto-capture only once *all four edges* are detected and the frame is stable; batch scanning with a review step; naming rules and WebDAV backup as differentiators |
| REF-020 | The smaller apps in the list (OpenScan, ScanFromCam, Document Scanner PDF, OnlyScans) converge on the same core: crop-first single page, one enhance filter, bitmap-in-PDF export, optional ML Kit OCR. Searchable text is usually absent |
| REF-021 | **Every strong implementation detects a four-corner outline from image content**, either with a model or with contours. None of them ships an axis-aligned projection heuristic as its primary detector |
| REF-022 | **The searchable-PDF pattern is uniform:** one image per page plus invisible text positioned over the recognised words. MakeACopy's “glyphless text layer” is the same idea named precisely — text objects with no visible glyph shaping |
| REF-023 | **Shared gap:** the simple apps rarely re-validate the detected quad. A convexity/angle/aspect check is what stops a shadow or a table edge becoming a page outline, and it is cheap |
| REF-024 | **Licence landscape:** FairScan is GPLv3, MakeACopy and OSS Document Scanner are open source with their own terms, and bundled OCR/segmentation models carry their own licences. Copying code would put MIT at risk, so only techniques were adopted |

### What this pass adopted

1. **Geometric detection instead of a projection profile** (SCN-006 … SCN-009). Paper is segmented with
   Otsu thresholds at three levels, connected components are ranked, boundary points are reduced to a
   convex hull, simplified to four dominant corners (Visvalingam), refined by least-squares side fitting
   and then *validated* (convex, minimum interior angle, aspect ratio, area share, solidity). A tilted page
   is now found; a shadow or a speck is rejected. Pure Kotlin over an `IntArray` luminance plane, so no
   OpenCV, no model file, no new dependency, and no `Bitmap` allocation per analysed frame.
2. **A real text layer in the exported PDF** (PDF-027, PDF-028, OCR-033). A streaming PDF 1.4 writer
   (`TextPdfWriter`) writes each page as a `DCTDecode` JPEG plus `3 Tr` invisible text positioned from the
   ML Kit line boxes, with a `Tz` horizontal fit so selection tracks the ink. This is the MakeACopy/FairScan
   pattern implemented without their PDF libraries.
3. **Executed evidence** (TEST-031, TEST-032). The geometry, the detector and the PDF round trip are now
   covered by JVM unit tests; the PDF is re-opened by Apache PDFBox (test scope only) and its text
   extracted, which is the only way to prove “searchable” without a device.

### What was deliberately not adopted

- **Bundled segmentation models** (DocQuadNet, FairScan's model). They are more accurate on cluttered
  backgrounds, but they add tens of megabytes, a training-data provenance question and a licence review.
  Recorded as the next accuracy step in `NEXT_STEPS.md` if the geometric detector proves insufficient on a
  device.
- **OpenCV / Tesseract / PDFBox on the runtime classpath.** The same outcomes are reached with the Android
  platform, ML Kit and a few hundred lines of Kotlin; APK size and licence surface stay small.
- **GPL-licensed code.** No line from FairScan or any other GPL project is present in this repository.

## Pass 3 — the shared architecture document (2026-12-01)

A supplied `android_document_scanner_architecture.md` described the classical enhancement chain used by
professional scanner pipelines. Its sequence was adopted as the basis of CR-011 (illumination flattening →
CLAHE → edge-preserving denoise → unsharp mask → near-white point, with Sauvola thresholding for black and
white), implemented in `imaging/enhance/GrayOps.kt` without any new dependency. The reason it matters is
recorded in `CHANGE_REGISTER.md` CR-011: a single output curve cannot separate uneven lighting from local
contrast, which is why the compiled pages varied.
