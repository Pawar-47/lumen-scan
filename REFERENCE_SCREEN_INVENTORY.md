# Reference Screen Inventory

Every screen family named by the master specification, with an honest evidence status.

**Status vocabulary for this document only:**

- `UNINSPECTED` — no session with the reference app was performed. Nothing is described.
- `DOCUMENTED` — the capability is described in public documentation (site, FAQ, store listing); noted
  as a *capability*, not as screen composition.

No header structure, control layout, gesture or state is invented for an `UNINSPECTED` screen. That rule
exists so this file cannot be mistaken for observation.

## Main application

| ID | Screen | Status | Public capability evidence |
| --- | --- | --- | --- |
| REF-UI-001 | First launch | UNINSPECTED | Store listings imply a first-run screen; composition not verified |
| REF-UI-002 | Onboarding | UNINSPECTED | — |
| REF-UI-003 | Permission request | UNINSPECTED | Camera permission is required to scan |
| REF-UI-004 | Home | UNINSPECTED | Documented library/entry surface exists |
| REF-UI-005 | Document library | DOCUMENTED (capability) | Folders, multi-select, rename (duplicate names rejected) |
| REF-UI-006 | Search | UNINSPECTED | Text search is implied by OCR; not documented as a screen |
| REF-UI-007 | Tools directory | DOCUMENTED (capability) | PDF tools, modes, AI tools exist as a set |
| REF-UI-008 | Profile | DOCUMENTED (capability) | Account, subscription status |
| REF-UI-009 | Settings | UNINSPECTED | — |
| REF-UI-010 | Upgrade presentation | DOCUMENTED (capability) | Basic vs Premium matrix; crown-marked features |

## Scanning

| ID | Screen | Status | Public capability evidence |
| --- | --- | --- | --- |
| REF-UI-011 | Camera initialisation | UNINSPECTED | — |
| REF-UI-012 | Live preview | UNINSPECTED | — |
| REF-UI-013 | Mode selector | DOCUMENTED (capability) | Standard/batch modes, ID, book, jigsaw, Mega Scan |
| REF-UI-014 | Automatic detection | DOCUMENTED (capability) | Auto edge detect + crop + straighten |
| REF-UI-015 | Manual capture | DOCUMENTED (capability) | Shutter capture |
| REF-UI-016 | Captured page preview | DOCUMENTED (capability) | Thumbnail strip after capture |
| REF-UI-017 | Corner adjustment | DOCUMENTED (capability) | Manual crop adjustment after shooting |
| REF-UI-018 | Crop editor | DOCUMENTED (capability) | Edit → Rotate & Crop; batch image processing |
| REF-UI-019 | Enhancement selector | DOCUMENTED (capability) | Enhancement modes incl. high-quality scanning (paid) |
| REF-UI-020 | Multi-page capture | DOCUMENTED (capability) | Multi-page and batch capture |
| REF-UI-021 | Page management | DOCUMENTED (capability) | Reorder, delete, annotate |
| REF-UI-022 | Final scan confirmation | UNINSPECTED | — |

## Document management

| ID | Screen | Status | Public capability evidence |
| --- | --- | --- | --- |
| REF-UI-023 | Document list | DOCUMENTED (capability) | Library exists |
| REF-UI-024 | Document grid | UNINSPECTED | Grid presentation implied by screenshots |
| REF-UI-025 | Document details | DOCUMENTED (capability) | Rename by tapping the document name |
| REF-UI-026 | Document rename | DOCUMENTED (capability) | Duplicate names cannot be saved |
| REF-UI-027 | Folder creation | DOCUMENTED (capability) | Folders and team folders |
| REF-UI-028 | Folder contents | UNINSPECTED | — |
| REF-UI-029 | Multi-selection | DOCUMENTED (capability) | Select images → More → Batch Process Images |
| REF-UI-030 | Sorting and filtering | UNINSPECTED | — |
| REF-UI-031 | Favorites | UNINSPECTED | Not documented |

## Editing and PDF

| ID | Screen | Status | Public capability evidence |
| --- | --- | --- | --- |
| REF-UI-032 | Document editor | DOCUMENTED (capability) | Edit menu with rotate, crop, sign, annotate |
| REF-UI-033 | PDF viewer | UNINSPECTED | — |
| REF-UI-034 | PDF editing | DOCUMENTED (capability) | Sign, watermark, annotate, reorder |
| REF-UI-035 | Page rotation | DOCUMENTED (capability) | Edit → Rotate & Crop |
| REF-UI-036 | Page reordering | DOCUMENTED (capability) | Reorder pages |
| REF-UI-037 | Merge | DOCUMENTED (capability) | Merge PDF |
| REF-UI-038 | Split | DOCUMENTED (capability) | Split / extract pages |
| REF-UI-039 | Compression | DOCUMENTED (capability) | Compress PDF |
| REF-UI-040 | Signature | DOCUMENTED (capability) | Premium; 10 templates; scan or import |
| REF-UI-041 | Annotation | DOCUMENTED (capability) | Annotate |
| REF-UI-042 | Watermark | DOCUMENTED (capability) | Add / remove watermark (paid) |
| REF-UI-043 | Password protection | UNINSPECTED | Not documented in the sources reviewed |
| REF-UI-044 | Redaction / mosaic | UNINSPECTED | Not documented in the sources reviewed |
| REF-UI-045 | Text extraction | DOCUMENTED (capability) | OCR, 41 languages, standard vs advanced |
| REF-UI-046 | Conversion | DOCUMENTED (capability) | PDF↔Word/Excel/PPT/JPG |

## Advanced tools

| ID | Screen | Status | Public capability evidence |
| --- | --- | --- | --- |
| REF-UI-047 | ID scanning | DOCUMENTED (capability) | ID mode → copy on one sheet; batch front/back onto A4 |
| REF-UI-048 | Receipt scanning | UNINSPECTED | Not separately documented |
| REF-UI-049 | Business card scanning | UNINSPECTED | Not separately documented |
| REF-UI-050 | Book scanning | DOCUMENTED (capability) | "Scan multiple pages, books, and IDs" |
| REF-UI-051 | Whiteboard scanning | UNINSPECTED | Not separately documented |
| REF-UI-052 | Translation | DOCUMENTED (capability) | AI photo translation |
| REF-UI-053 | Smart erase | DOCUMENTED (capability) | AI removes finger marks, shadows, moiré, show-through |
| REF-UI-054 | AI-assisted search | UNINSPECTED | Search exists in marketing copy only |
| REF-UI-055 | Mega Scan | DOCUMENTED (capability) | Named AI feature |
| REF-UI-056 | Backup and sync | DOCUMENTED (capability) | Account sync, 1 GB / 10 GB tiers, trash 7/30 days |

## Sharing

| ID | Screen | Status | Public capability evidence |
| --- | --- | --- | --- |
| REF-UI-057 | Export format selection | DOCUMENTED (capability) | PDF, JPG, Word, TXT |
| REF-UI-058 | PDF export settings | UNINSPECTED | — |
| REF-UI-059 | Image export settings | UNINSPECTED | — |
| REF-UI-060 | Share interface | DOCUMENTED (capability) | Share via email, WhatsApp and similar |
| REF-UI-061 | Print preview | UNINSPECTED | — |
| REF-UI-062 | Share link | UNINSPECTED | Not documented in the sources reviewed |

## Consequence for this project

Because 30 of 62 screens are `UNINSPECTED`, Lumen Scan's screens were designed from the *capability*
requirements and an original design language — not by imitating a reference layout. That is the honest
basis for every UI claim in this repository. If a closer study is wanted, the next step is a recorded
session with the reference app on a test device, filling the `UNINSPECTED` rows with real observations and
then reviewing our screens against them.
