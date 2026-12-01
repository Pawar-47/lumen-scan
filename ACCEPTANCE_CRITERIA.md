# Acceptance Criteria

Technical acceptance and visual acceptance are separate statuses. Neither can be granted by writing
documentation.

## Per-requirement definition of done

A requirement moves to `TESTED` only when all of these hold:

1. The behaviour exists and is reachable in the UI (or via the documented API).
2. Its stated acceptance criteria are measurable and were measured.
3. An evidence row exists with device, Android version, steps and a path to the artifact.
4. No regression opening was introduced in the same area.
5. The registry row and the traceability row agree.

## Gate status (build 0.1.0)

| Gate | Meaning | Status | Reason |
| --- | --- | --- | --- |
| 1. Scope completeness | Every ID accounted for | **PASS (documentation)** | `REQUIREMENTS_REGISTRY.md` enumerates every group; nothing deleted |
| 2. Functional completeness | All mandatory functionality | **FAIL** | Advanced PDF, annotations, redaction, specialised capture, security, printing, cloud are not implemented |
| 3. Integration | Modules work together | **PARTIAL** | The whole tree compiles and links in CI (`:app:assembleDebug`); no end-to-end run on a device |
| 4. Reliability | Integrity and error paths verified | **UNVERIFIED** | Atomic writes and transactions are in place; no fault-injection run |
| 5. Android compatibility | API 28 upward tested | **FAIL** | No device or emulator run |
| 6. Performance | Measured expectations | **FAIL** | Not measured |
| 7. Security | Sensitive handling reviewed | **PARTIAL** | No network permission, private storage, no logging of content; PIN/Keystore absent |
| 8. UI completeness | All screens and states | **FAIL** | Several screens exist in one state only |
| 9. Visual acceptance | Owner inspection | **NOT STARTED** | Needs a running build and screenshots |
| 10. Release readiness | Builds and installs | **PARTIAL** | `:app:assembleDebug` produces `app-debug.apk` locally and in CI; the current build has not been installed |

## Visual review milestones (owner)

1. Home and navigation — light and dark
2. Scanner, capture and corner adjustment
3. Document preview and page editor
4. Image enhancement before/after
5. PDF viewer
6. Tools directory
7. Advanced tool workflows (as they land)
8. Settings
9. Full light and dark sweep

For each, the owner records: acceptable / changes required (with requirement IDs). Requested changes
are logged in [CHANGE_REGISTER.md](CHANGE_REGISTER.md) and implemented before re-presentation.

## What may never be claimed

- "Done" for a screen with no empty/loading/error state.
- "Tested" for a requirement with no executed evidence.
- "Working" for a build that was never installed.
- "Supported" for an OCR language whose model is not present.
