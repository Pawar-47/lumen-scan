# Master Requirements

**Document class:** MASTER PROJECT AUTHORITY
**Product:** Lumen Scan — original Android document scanner & PDF productivity platform
**Benchmark:** CamScanner feature set (reference only; no asset, artwork or copy is reused)
**Design direction:** Lumen Glass, an original iOS 27-inspired material language
**Minimum OS:** Android 9 / API 28 · **Target:** API 35

This document is a permanent development contract. It governs what may be built, what may not be
quietly dropped, and how completion is proven.

---

## 1. Mission

A complete, original, professional-grade document workflow app: capture → correct → enhance →
organise → recognise text → sign/redact → PDF → share/export. It must be local-first, offline-capable
and free of account walls.

## 2. Authority hierarchy

1. This Master Requirements document
2. [REQUIREMENTS_REGISTRY.md](REQUIREMENTS_REGISTRY.md) — normative enumeration of every ID
3. [REQUIREMENT_TRACEABILITY.md](REQUIREMENT_TRACEABILITY.md)
4. [CHANGE_REGISTER.md](CHANGE_REGISTER.md)
5. [ARCHITECTURE.md](ARCHITECTURE.md)
6. [UI_DESIGN_SPECIFICATION.md](UI_DESIGN_SPECIFICATION.md)
7. Phase plans inside [IMPLEMENTATION_STATUS.md](IMPLEMENTATION_STATUS.md)
8. [NEXT_STEPS.md](NEXT_STEPS.md), [KNOWN_LIMITATIONS.md](KNOWN_LIMITATIONS.md)

A lower document may never silently contradict a higher one. Conflicts are recorded in the change
register with both requirement IDs and a decision.

## 3. Scope-preservation rules (GOV-001 … GOV-015)

- **GOV-001** Every requirement carries a permanent unique ID (group prefix + zero-padded number).
- **GOV-002** Requirements remain in the registry until OWNER_ACCEPTED or RETIRED_APPROVED.
- **GOV-003/004** Completing or starting a phase never deletes another phase's requirements.
- **GOV-005/006** Architecture or library changes never remove a capability.
- **GOV-007** Implementation simplifications never simplify the specification.
- **GOV-008** A screen existing is not completion.
- **GOV-009** Compiling is not testing.
- **GOV-010** Completion requires the acceptance criteria, with evidence.
- **GOV-011/012** Incomplete and deferred requirements stay visible, with reason, dependency and
  planned phase.
- **GOV-013** No requirement may be removed without the owner's explicit approval.
- **GOV-014/015** Implementation reconciles continuously against this document, and continuity lives
  in the repository (not in any chat history).

## 4. Requirement groups

The normative list — every ID, its status, its code location and its test ID — is
[REQUIREMENTS_REGISTRY.md](REQUIREMENTS_REGISTRY.md). Groups:

| Prefix | Area |
| --- | --- |
| `GOV`, `REQ`, `CHANGE` | Governance, atomicity, change handling |
| `REF`, `REF-UI` | Benchmark research and reference screen inventory |
| `APP`, `ONB`, `PER` | Lifecycle, onboarding, permissions |
| `HOM`, `DOC`, `FLD` | Home, documents, folders |
| `CAM`, `SCN`, `SCP`, `PAG` | Camera, scanning, capture workflows, pages |
| `IMG`, `IMG-AI` | Image enhancement and cleanup |
| `EDT`, `SIG` | Page editor, annotations, signatures |
| `OCR`, `TRN`, `AI` | Recognition, translation, assistive intelligence |
| `PDF`, `PDF-V`, `PDF-E`, `PDF-EDIT` | PDF creation, viewing, manipulation, text editing |
| `SEC`, `ERA` | Security, protection, redaction |
| `ID`, `REC`, `BIZ`, `BOOK`, `WB`, `MEGA` | Specialised document types |
| `IMP`, `EXP`, `SHR`, `PRT` | Import, export, sharing, printing |
| `CLD` | Optional cloud and backup |
| `UI`, `UI-COMP`, `UI-NAV`, `UI-ANIM` | Design system, components, navigation, motion |
| `SET`, `AND`, `ACC`, `LOC` | Settings, platform compatibility, accessibility, localisation |
| `PERF`, `REL` | Performance and reliability |
| `TEST` | Verification tasks |

## 5. Status vocabulary (only these)

`NOT_STARTED` · `IN_PROGRESS` · `IMPLEMENTED` · `TESTED` · `VISUAL_REVIEW_PENDING` ·
`OWNER_ACCEPTED` · `DEFERRED_APPROVED` · `BLOCKED` · `RETIRED_APPROVED`

Definitions:

- **IMPLEMENTED** — functionality exists in source and is reachable in the UI.
- **TESTED** — it has passed its applicable verification, with recorded evidence.
- **VISUAL_REVIEW_PENDING** — technically ready; owner visual sign-off outstanding.
- **OWNER_ACCEPTED** — the owner accepted the deliverable.
- **DEFERRED_APPROVED** — postponement approved, with reason and target phase.
- **BLOCKED** — a recorded dependency prevents progress.

No status may be inflated. Implementation without tests is IMPLEMENTED, never TESTED.

## 6. Development phases

| Phase | Content |
| --- | --- |
| 0 | Requirements, registry, research, architecture, design system, data model |
| 1 | Shell: lifecycle, onboarding, permissions, navigation, home, library, folders, tools, settings, theme |
| 2 | Scanner: camera, detection, capture, crop, perspective, multi-page |
| 3 | Page and image editor |
| 4 | PDF: create, view, manipulate |
| 5 | OCR: recognition, languages, searchable text |
| 6 | Productivity: ID, receipt, card, book, whiteboard, translation, redaction, mega scan |
| 7 | Security, backup, sharing, printing, cloud |
| 8 | Completion: performance, accessibility, compatibility, visual acceptance |

A phase is complete only when its requirements are implemented, dependencies resolved, verification
recorded, documentation updated, and no earlier requirement has been abandoned.

## 7. Rules for instructions received during development (CHANGE-001 … CHANGE-020)

New instructions are **additions** to this contract, never replacements of it. Each one is read
fully, classified (ADDITION / MODIFICATION / CLARIFICATION / CORRECTION / PRIORITY CHANGE /
ARCHITECTURAL CHANGE / VISUAL CHANGE / DEFERRAL / RETIREMENT), mapped to affected requirement IDs,
recorded in [CHANGE_REGISTER.md](CHANGE_REGISTER.md), and only then implemented. Priority may be
reordered; scope may not shrink silently. Conflicting instructions are surfaced with both requirement
IDs before a decision.

## 8. Acceptance gates

1. Scope completeness — every ID accounted for.
2. Functional completeness — mandatory behaviour implemented.
3. Integration — modules work together.
4. Reliability — data integrity and error paths verified.
5. Android compatibility — API 28 upward.
6. Performance — camera, image, OCR and PDF timings measured.
7. Security — sensitive handling reviewed.
8. UI completeness — every screen state implemented.
9. Visual acceptance — owner inspection.
10. Release readiness — builds, installs, produces APKs.

A gate is never passed by writing that it passed. Current gate state lives in
[ACCEPTANCE_CRITERIA.md](ACCEPTANCE_CRITERIA.md) and [IMPLEMENTATION_STATUS.md](IMPLEMENTATION_STATUS.md).
