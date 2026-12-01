# Data Model

Room v1, database file `lumen.db`, no destructive fallback (REL-005).

## Entities

### `folders`
| Column | Type | Notes |
| --- | --- | --- |
| `id` | TEXT PK | UUID |
| `name` | TEXT | unique per parent, enforced in the repository (case-insensitive) |
| `parentId` | TEXT NULL | self-referencing; enables nesting (FLD-011) |
| `createdAt`, `updatedAt` | INTEGER | epoch millis |

Index: `parentId`.

### `documents`
| Column | Type | Notes |
| --- | --- | --- |
| `id` | TEXT PK | UUID |
| `name` | TEXT | user-visible title |
| `type` | TEXT | `SCAN` / `PDF` / `IMAGE` / `IMPORTED` |
| `folderId` | TEXT NULL | FK → `folders.id`, `ON DELETE SET NULL` (FLD-007) |
| `isFavorite` | INTEGER | 0/1 |
| `createdAt`, `updatedAt` | INTEGER | sort keys |
| `pageCount` | INTEGER | denormalised aggregate |
| `sizeBytes` | INTEGER | recomputed after writes |
| `pdfPath` | TEXT NULL | generated PDF, may be absent |
| `isProtected` | INTEGER | reserved for SEC-009 |
| `ocrLanguage` | TEXT NULL | language used for recognition |

Indexes: `folderId`, `updatedAt`, `name`.

### `pages`
| Column | Type | Notes |
| --- | --- | --- |
| `id` | TEXT PK | also the filename stem |
| `documentId` | TEXT | FK → `documents.id`, `ON DELETE CASCADE` |
| `position` | INTEGER | unique per document |
| `originalPath` | TEXT | untouched capture (IMG-001) |
| `processedPath` | TEXT NULL | enhanced derivative |
| `enhancement` | TEXT | enum name |
| `brightness`, `contrast` | REAL | −0.5 … 0.5 |
| `rotationDegrees` | INTEGER | 0/90/180/270 |
| `cornersJson` | TEXT NULL | `x,y;x,y;x,y;x,y` normalised |
| `width`, `height` | INTEGER | intrinsic size at capture |

Indexes: `documentId`; unique `(documentId, position)`.

Reordering writes temporary negative positions first, then final positions, inside one transaction —
this avoids transient unique-index collisions (`PageDao.reorder`).

### `ocr_blocks`
| Column | Type | Notes |
| --- | --- | --- |
| `id` | TEXT PK | |
| `documentId` | TEXT | FK → `documents.id`, CASCADE |
| `pagePosition` | INTEGER | which page |
| `text` | TEXT | recognised line |
| `left`,`top`,`right`,`bottom` | INTEGER | pixel box in the recognised bitmap |
| `languageTag` | TEXT | |
| `createdAt` | INTEGER | |

Index: `documentId`. Search joins through this table (`DocumentDao.search`).

### `signatures`
| Column | Type | Notes |
| --- | --- | --- |
| `id` | TEXT PK | |
| `label` | TEXT | |
| `path` | TEXT | PNG in `files/exports/` |
| `createdAt` | INTEGER | |

## Not stored in SQL

Images, PDFs, thumbnails and scratch files never enter the database (E3). Only paths are stored, and a
missing file degrades to a placeholder rather than a broken row (REL-007).

## File layout

```
files/documents/original/<docId>/<pageId>.jpg    untouched capture
files/documents/processed/<docId>/<pageId>.jpg   enhanced derivative
files/documents/thumbs/<pageId>.jpg              thumbnail cache (rebuildable)
files/documents/pdf/<docId>.pdf                  generated PDF
files/exports/                                   share staging, signatures
cache/work/                                       disposable scratch
```

The document's identity is the directories, not the thumbnail: deleting `thumbs/` or `cache/` cannot
make a document unreadable (E4).

## Integrity rules

- `saveScan` inserts the document first, then pages, then recomputes aggregates — all awaited together.
- Deleting documents removes rows first (cascade cleans pages/OCR), then files.
- Deleting a folder only moves documents to the root.
- All image/PDF writes go through a temp sibling followed by rename; a crash cannot leave a truncated
  file where a valid one used to be (REL-003/REL-004).

## Migrations

`LumenDatabase.MIGRATIONS` is an empty typed array at v1 and every future change appends a `Migration`.
`fallbackToDestructiveMigration()` is deliberately *not* called: a failed migration must surface, not
silently wipe a user's library.
