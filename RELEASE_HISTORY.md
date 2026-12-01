# Release History

No release has been published. What matters so far: build 3 was installed on the owner's phone and
produced five defect reports (CR-010); build 4 carries the fixes for them; build 5 carries the CR-011
enhancement rework. This file records versions and the checklist each one must satisfy before it is
allowed to be called shippable.

## 0.1.0 — foundation (debug APK built, not released)

**Date:** 2026-11-29 · **versionCode 1** · **Channel:** none

Scope in source:

- Project skeleton, Gradle build, Lumen Glass design system
- Onboarding, navigation shell, Home, Library, Folders, Tools, Settings
- CameraX capture session with corner adjustment and perspective correction
- Enhancement pipeline (Original/Auto/Color/Grayscale/B&W/Document + brightness/contrast), rebuilt as a
  staged classical chain in build 5 (CR-011)
- Room persistence for documents, pages, folders, OCR blocks, signatures
- PDF creation and internal viewer; OCR (Latin) with copy and searchable blocks
- Import (image/PDF via SAF), PDF sharing via Sharesheet

### Build evidence

| Field | Value |
| --- | --- |
| Workflow | `android-ci.yml`, GitHub Actions run #6 (`46276601554`) |
| Commit | `38ad46f` |
| Result | success — `BUILD SUCCESSFUL`, 107 MB debug APK |
| Artifact | `lumen-scan-debug-apk` (36 MB zipped) |
| APK SHA-256 | `46acf8f9952b6056e2354748bb6df13dfe7d70b6120e538c0e0f6e4c0d732b2b` |
| Badging | `com.lumenscan.app`, 0.1.0, minSdk 28, targetSdk 35 |
| Second build | `android-ci.yml` run `46292983770` on commit `487638a` (folder move, page reorder, gallery pages, auto-capture) — success. Artifact not re-downloaded; the tree is byte-identical to the one that built locally |
| Third build | `android-ci.yml` run `46306482570` on commit `1f2fdc9b` (parent `dda8a16b`: geometric quad detection, searchable PDF, first unit tests) — success, and the first run that also executed `:app:testDebugUnitTest` (21 tests, 0 failures). Installed by the owner on a physical phone; it produced CR-010 |
| Fourth build | `android-ci.yml` run `46311504658` (#88) on commit `2f469b6`: the CR-010 fixes (torch control, 50 % fill and border-clip gate, five-step Otsu detection, luminance tone curve with a highlight shoulder, per-document storage with a page viewer). Success, and the first run with the full 30-test JVM suite (0 failures). Artifact `lumen-scan-debug-apk` uploaded from this run |
| Fifth build | 2026-12-01: the CR-011 enhancement rework (staged illumination flattening, CLAHE, edge-preserving denoise, unsharp mask, Sauvola for B&W) plus the repository being re-created, so this copy's history begins here. The JVM suite is 43 tests and passes; the build is verified locally with JDK 17, Gradle 8.7 and SDK 35, and CI builds and tests every push to `main`. **Not installed** |

The run numbers above refer to the earlier copy of this repository; the re-created copy starts its own
history at the current code.

**Not shippable.** Reasons: no visual review, unsigned, no automated on-device test (the owner's manual
installs are the only device runs), and Phases 6–8 are unbuilt. A debug APK that compiles is a milestone,
not a release.

### Checklist before 0.1.0 becomes an alpha APK

- [x] `./gradlew :app:assembleDebug` succeeds (CI run #6, commit `38ad46f`)
- [x] Installs and launches on a physical phone (owner, build 3, 2026-11-29)
- [ ] Installs and launches on API 28
- [ ] Scan → save → PDF → share works on a physical device
- [ ] No crash in the first ten minutes of use
- [ ] `TEST_STRATEGY.md` rows for TEST-001…005, 013, 020, 021 filled with evidence

## Versioning policy

`MAJOR.MINOR.PATCH`. Debug builds carry `-debug`. Unsigned artifacts are never published. Signing keys
stay in `keystore.properties` (git-ignored); `keystore.properties.example` documents the keys without
values. A release entry is added only when an artifact exists and its checklist is complete.
