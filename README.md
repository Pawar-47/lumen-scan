# Lumen Scan

An original Android document scanner and PDF productivity app: capture, straighten, enhance, OCR, sign and export — entirely on-device.

[![Android CI](https://github.com/Pawar-47/lumen-scan/actions/workflows/android-ci.yml/badge.svg)](https://github.com/Pawar-47/lumen-scan/actions/workflows/android-ci.yml)

- **Platform:** native Android, Kotlin + Jetpack Compose
- **Minimum OS:** Android 9 (API 28), target SDK 35
- **Design language:** Lumen Glass — an original iOS 27-inspired translucent, layered interface
- **Privacy:** local-first. No account, no upload, no telemetry, and no `INTERNET` permission at all

## Status — read this first

**It builds.** `.github/workflows/android-ci.yml` runs `:app:assembleDebug` and `:app:testDebugUnitTest`
on every push to `main`, and the same tree builds locally with JDK 17, Gradle 8.7 and SDK 35. The output is
`app-debug.apk`: `com.lumenscan.app`, versionName `0.1.0`, minSdk 28, targetSdk 35. Every green run attaches
it as the `lumen-scan-debug-apk` artifact.

**43 JVM unit tests run in that same job, before the artifact is uploaded** — page detection, quad
geometry, the exposure curve, the enhancement operators and presets, and a searchable-PDF round trip
through PDFBox. They pass locally and in CI, so a red test cannot produce a green APK.

It has **not run on a device or emulator in this pass**, and has had **no visual review**. The owner once
installed an earlier build on a physical phone and reported five defects (CR-010), all fixed at source;
the enhancement rework (CR-011) is verified by the JVM suite only. So nothing below is claimed as verified
behaviour — only as compiled, unit-tested source.

What exists in source today: onboarding, glass design system, home/library/folders/tools/settings, CameraX
capture with edge detection and draggable corner correction, perspective correction by homography, a staged
enhancement pipeline, local persistence, PDF creation, an internal PDF viewer, on-device OCR with copy and
searchable text, signatures, import and PDF sharing.

What does not exist yet: advanced PDF manipulation and text editing, page annotations, redaction, the
specialised capture modes (ID/receipt/card/book/whiteboard), printing, cloud, PIN/biometrics, and
localisation beyond English. Every one of those is still tracked as an open requirement.

See [IMPLEMENTATION_STATUS.md](IMPLEMENTATION_STATUS.md) for exactly what works, [NEXT_STEPS.md](NEXT_STEPS.md)
for the single next task, and [KNOWN_LIMITATIONS.md](KNOWN_LIMITATIONS.md) for the honest gaps.

The repository was re-created on 2026-12-01, so its commit history begins at the current code. Build and
run numbers quoted inside the governance documents refer to the earlier copy of this same project.

## Build

Requires **JDK 17** and the **Android SDK (platform 35)**. CI does this on every push; locally:

```bash
gradle wrapper --gradle-version 8.7   # once, if ./gradlew does not exist
./gradlew :app:assembleDebug
```

The wrapper JAR is not committed (it is a binary); Android Studio provisions it if you open the project.
The output lands in `app/build/outputs/apk/debug/app-debug.apk`.

Release builds are unsigned here by design. Copy `keystore.properties.example` to `keystore.properties`
and fill it locally; the file is git-ignored and must never be committed.

## Documentation map

| Document | Purpose |
| --- | --- |
| [MASTER_REQUIREMENTS.md](MASTER_REQUIREMENTS.md) | Governing specification |
| [REQUIREMENTS_REGISTRY.md](REQUIREMENTS_REGISTRY.md) | Every requirement group, status and code location |
| [REQUIREMENT_TRACEABILITY.md](REQUIREMENT_TRACEABILITY.md) | Requirement → implementation → evidence |
| [REFERENCE_RESEARCH.md](REFERENCE_RESEARCH.md) | Benchmark research (CamScanner), sourced |
| [REFERENCE_SCREEN_INVENTORY.md](REFERENCE_SCREEN_INVENTORY.md) | 62 reference screens with honest evidence status |
| [UI_DESIGN_SPECIFICATION.md](UI_DESIGN_SPECIFICATION.md) | The Lumen Glass design system |
| [ARCHITECTURE.md](ARCHITECTURE.md) | Packages, layering, pipeline, seams |
| [DATA_MODEL.md](DATA_MODEL.md) | Room schema and file layout |
| [ANDROID_COMPATIBILITY.md](ANDROID_COMPATIBILITY.md) | API 28 → 35 decisions |
| [TEST_STRATEGY.md](TEST_STRATEGY.md) | Test levels and evidence format |
| [ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md) | Gate status, honestly |
| [CHANGE_REGISTER.md](CHANGE_REGISTER.md) | Every instruction change, classified |
| [DECISION_LOG.md](DECISION_LOG.md) | Architecture decisions and rationale |
| [IMPLEMENTATION_STATUS.md](IMPLEMENTATION_STATUS.md) | Live status per phase |
| [NEXT_STEPS.md](NEXT_STEPS.md) | The exact next task |
| [KNOWN_LIMITATIONS.md](KNOWN_LIMITATIONS.md) | What does not work |
| [THIRD_PARTY_LICENSES.md](THIRD_PARTY_LICENSES.md) | Dependency licences |
| [RELEASE_HISTORY.md](RELEASE_HISTORY.md) | Versions and release checklists |

## Licence

MIT. See [LICENSE](LICENSE). The benchmark app's assets, artwork, icons, fonts and copy are not used;
its capability set informed the requirements, and this codebase is an independent implementation.
