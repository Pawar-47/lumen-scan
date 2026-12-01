# Test Strategy

## Honest starting point

**The JVM unit suite runs; nothing else does.** `:app:testDebugUnitTest` executes **43 tests with 0
failures** locally (JDK 17, Gradle 8.7) and as a step of `android-ci.yml` in GitHub Actions, before the APK
is uploaded. That covers quad geometry, the page detector, the exposure curve, the staged enhancement
operators and presets (`TEST-034`, added by CR-011) and the searchable-PDF round trip (`TEST-031`,
`TEST-032`, `TEST-033`).

**One real device run exists, and it was not mine.** The owner installed a CI APK on a physical phone and
reported five defects (CR-010), all now fixed at source. That is manual evidence at L4 for
“installs and starts”, and it is the reason five behaviours changed — but it is not a recorded pass:
the five fixes, and the CR-011 enhancement rework, have not been re-tested on the phone yet. There is still
no instrumentation run, no screenshot and no emulator run, so every requirement that needs runtime
behaviour is at most `IMPLEMENTED`.

What exists as evidence today:

- Build log: GitHub Actions `android-ci.yml` — the workflow compiles and tests every push to `main`.
- Artifact: `lumen-scan-debug-apk`, uploaded by each green run.
- Local `aapt2 dump badging`: `com.lumenscan.app`, versionName `0.1.0`, minSdk 28, targetSdk 35.
- JVM report: 43 tests, 0 failures, uploaded as `lumen-scan-unit-tests`.

That evidence answers "does it compile, and do the pure functions behave?" and nothing else. This document
defines how each remaining level will be run and what evidence will be recorded, so the gap cannot be
quietly forgotten.

## Levels

| Level | Scope | Tooling | Where evidence lands |
| --- | --- | --- | --- |
| L0 Compile | `:app:assembleDebug` | Gradle + Android SDK 35, in CI | workflow run + APK artifact |
| L1 Unit (JVM) | Quad geometry, page detection, Otsu threshold, searchable-PDF text layer, exposure curve, enhancement operators and presets, filename/name validation, sort comparators | JUnit 4 (+ PDFBox `testImplementation` for PDF round trips) | `REQUIREMENT_TRACEABILITY.md` row + test path; CI artifact `lumen-scan-unit-tests` |
| L2 Instrumentation | Room DAOs, FileStore atomic writes, repository aggregates | `androidx.test` + Room in-memory / temp files | traceability row |
| L3 UI | Onboarding, scan happy path, library selection, settings persistence, PDF open | Compose UI test | traceability row |
| L4 Manual device matrix | Camera, permissions, SAF, share sheet, dark/light, RTL | physical devices API 28/31/33/35 | `TEST_EVIDENCE/` screenshots + table |
| L5 Performance | Capture latency, enhancement time per megapixel, PDF build for 50 pages, PDF first-page render | Macrobenchmark + manual timings | `PERF_EVIDENCE.md` |
| L6 Visual acceptance | Every screen in light and dark, all states | owner inspection | owner sign-off recorded in `ACCEPTANCE_CRITERIA.md` |

## Evidence record format

Every executed test adds one row:

```
Requirement ID | Test ID | Device / emulator | Android | Preconditions |
Steps | Expected | Actual | PASS/FAIL | Evidence path | Date | Limitations
```

Nothing is marked PASS without an evidence path. A screenshot of one state never proves a screen: the
required states are initial, loading, empty, populated, selected, editing, saving, success, error,
permission-denied and offline (`UI_DESIGN_SPECIFICATION.md` §5).

## The thirty-four verification tasks

| Task | Requirement | First check to write |
| --- | --- | --- |
| TEST-001 | Launch | Cold start to Home < 2 s on a mid-range device |
| TEST-002 | Onboarding | First run shows 4 pages; skip and finish both persist |
| TEST-003 | Permissions | Deny → rationale → allow; permanent denial path |
| TEST-004 | Camera init | Preview appears; front/rear switch; bind failure surfaces copy |
| TEST-005 | Scanning | Capture 3 pages, save, reopen |
| TEST-006 | Detection | Quad returned for a high-contrast page; null for a blank frame |
| TEST-007 | Perspective | Known 4-corner fixture produces a rectangle within 1 % |
| TEST-008 | Multi-page | 10-page session saves in order |
| TEST-009 | Enhancement | B&W output is binary; DOCUMENT lifts paper to ≥ 240 mean |
| TEST-010 | Edit persistence | Rotate page, leave, return, rotation retained |
| TEST-011 | OCR | Fixture page returns the expected string |
| TEST-012 | OCR language | Non-Latin tag reports `Unavailable`, never empty success |
| TEST-013 | PDF create | File opens in a third-party viewer, page count matches |
| TEST-014 | PDF render | 100-page PDF scrolls without holding more than one bitmap |
| TEST-015 | PDF manipulate | Blocked until PDF-E is implemented |
| TEST-016 | Organisation | Rename, favourite, duplicate, delete |
| TEST-017 | Folders | Create/rename/delete; documents survive folder deletion |
| TEST-018 | Signatures | Draw, save, list, delete |
| TEST-019 | Protection | Blocked until SEC-001 is implemented |
| TEST-020 | Import/export | Import JPEG/PNG/PDF; export PDF |
| TEST-021 | Sharing | Sharesheet opens with a readable URI; cancelled share is harmless |
| TEST-022 | Printing | Blocked until PRT-001 |
| TEST-023 | Interruption | Kill the app mid-save; library still opens |
| TEST-024 | Storage recovery | Delete a page file; document still opens with placeholder |
| TEST-025 | Offline | Airplane mode: full scan→PDF→share-local flow |
| TEST-026 | API 28 | Full flow on an API 28 emulator |
| TEST-027 | Newer APIs | Full flow on API 33 and 35 |
| TEST-028 | Dark | Every screen in dark appearance |
| TEST-029 | Large screen | Tablet/foldable layout, no stretched phone UI |
| TEST-030 | Accessibility | TalkBack pass, 200 % font scale, contrast audit |
| TEST-031 | Quad geometry + detection | **Executed (JVM).** Axis-aligned page, tilted quad, text bands, shadow, blank frame, speck, Otsu, coverage; hull/simplify/refine maths — `DocumentDetectorTest`, `QuadGeometryTest` |
| TEST-032 | Searchable PDF | **Executed (JVM).** Generated bytes re-opened with PDFBox: page count, extracted text, DCTDecode image stream, page box, empty text, WinAnsi escaping — `TextPdfWriterTest` |
| TEST-033 | Exposure curve | **Executed (JVM).** Monotonicity, highlight separation, clip count, document paper/ink, flat-plane identity, black point — `ToneCurveTest` |
| TEST-034 | Enhancement pipeline (CR-011) | **Executed (JVM).** Constant plane survives blur; a synthetic shadow is flattened to one paper white; zero strength is an identity; CLAHE keeps a uniform page uniform and expands a low-contrast ramp; denoise removes a speck but keeps the step edge; unsharp restores edge contrast; Sauvola separates shadowed paper from ink and emits only 0/255; despeckle removes a stray pixel; the B&W preset emits no grey; the grayscale preset emits no colour; `CLEAN_DOCUMENT` keeps a red stamp's hue; `ORIGINAL` is an identity — `GrayOpsTest` |

## CI policy

- One workflow (`android-ci.yml`) runs `:app:assembleDebug` **and** `:app:testDebugUnitTest` on every push
  touching more than docs, plus `workflow_dispatch`; the unit-test HTML report is uploaded even when the job
  fails, and artifacts are kept per run, not per phase, until instrumentation exists.
- It installs platform 35 + build-tools 35 with `sdkmanager` and accepts licences non-interactively.
- Instrumentation only on a device-enabled runner, at phase boundaries. L1 unit tests run in the same job,
  before the APK upload, so a red test never produces a green artifact.
- A documentation-only commit does not trigger a build (`paths-ignore`).
