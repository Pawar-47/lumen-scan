# UI Design Specification — Lumen Glass

An original design language. It takes its *direction* (translucency, layered depth, floating controls,
restrained motion) from current iOS-era design and its *constraints* from Android 9. No Apple or
CamScanner asset, font, icon or artwork is copied.

## 1. Principles

1. **Content is the material.** The document is the brightest thing on screen; chrome recedes.
2. **Glass, not plastic.** Surfaces are translucent layers over a soft gradient wash, separated by a
   1 dp top-lit hairline rather than by heavy shadows.
3. **One shape language.** 26 dp for panels, 18–20 dp for rows and chips, full circles for controls.
4. **Motion confirms, never delays.** 120–180 ms, always interruptible.
5. **Legible first.** Contrast and text size win over translucency; glass never sits directly behind
   body text without a solid enough fill.

## 2. Colour tokens (`ui/theme/Color.kt`)

| Token | Light | Dark |
| --- | --- | --- |
| `backgroundTop` | `#F7F8FC` | `#12141C` |
| `backgroundBottom` | `#E8EBF4` | `#06070B` |
| `glass` | `#CCFFFFFF` | `#B3141720` |
| `glassStrong` | `#F2FFFFFF` | `#E61A1E29` |
| `glassBorder` | `#66FFFFFF` | `#24FFFFFF` |
| `textPrimary` | `#0E1320` | `#F4F6FB` |
| `textSecondary` | `#5A6273` | `#A8B0C2` |
| `textTertiary` | `#8A92A6` | `#6F788C` |
| `accent` | `#2F6BFF` | `#6E9BFF` |
| `accentSecondary` | `#7A5CFF` | `#9E86FF` |
| `success` / `danger` | `#1FA463` / `#E0453B` | `#4BD08B` / `#FF6B60` |

The accent gradient (`accent → accentSecondary`, 135°) is reserved for primary actions and the Home hero.
Nothing else uses a gradient; that is what makes it read as "primary".

## 3. Typography (`ui/theme/Type.kt`)

One family (system sans). Sizes in `sp` so font scaling works. Display and headline sizes carry negative
tracking (−0.3 to −0.8 sp) for an optical fit at large sizes; body text is untracked.

| Style | Size / line | Weight | Use |
| --- | --- | --- | --- |
| displayLarge | 40 / 46 | SemiBold | unused in 0.1.0 |
| headlineLarge | 28 / 34 | SemiBold | screen titles |
| headlineMedium | 23 / 29 | SemiBold | onboarding titles |
| titleLarge | 19 / 25 | SemiBold | section headers |
| titleMedium | 16 / 22 | Medium | card titles |
| bodyMedium | 14 / 20 | Normal | body copy |
| bodySmall | 12.5 / 17 | Normal | metadata |
| labelLarge | 15 / 20 | SemiBold | buttons |
| labelMedium | 12 / 16 | Medium | chips, tabs |

## 4. Shape and spacing

- Radii: 34 / 26 / 20 / 14 / 10 dp (`extraLarge … extraSmall`).
- Spacing scale: 4, 8, 10, 12, 14, 16, 18, 22, 28 dp. Screen gutter 16–18 dp.
- Touch targets ≥ 46 dp for icon buttons; chips 36 dp tall.
- Cards never touch the screen edge; the glass tab bar floats 16 dp from each side and 12 dp above the
  navigation bar.

## 5. Component library (`ui/components/`)

| Component | File | States |
| --- | --- | --- |
| `GlassSurface` | Glass.kt | normal / strong (selected) |
| `LumenBackground` | Glass.kt | light / dark (from palette) |
| `GlassPrimaryButton` | Glass.kt | idle / pressed (scale 0.97) / disabled |
| `GlassSecondaryButton` | Glass.kt | idle / pressed |
| `GlassIconButton` | Glass.kt | idle / tinted (danger, accent) |
| `GlassChip` | Glass.kt | selected / unselected (animated colour) |
| `SectionTitle` | Glass.kt | with / without action |
| `EmptyState` | Glass.kt | icon optional, action optional |
| `LoadingState` | Glass.kt | spinner + optional label |
| `ErrorState` | Glass.kt | title + message + retry |
| `ThumbnailImage` | Glass.kt | image / placeholder |
| `SheetHeader` | Glass.kt | title + optional subtitle |
| `DocumentCard` | DocumentCard.kt | default / selected / missing cover |
| `DocumentRow` | DocumentCard.kt | default / selected |
| `GlassSearchField` | SearchField.kt | empty / typing / clearable |
| `CropEditor` | scanner/CropEditor.kt | dragging / idle |
| `GlassTabBar` | LumenApp.kt | per-tab active tint + underline |

Missing from the library and still required by the spec: page-selection sheet (UI-COMP-025), annotation
toolbar (UI-COMP-029), filter menu as a real dropdown, toast/feedback component.

## 6. Screen specification template

Every screen added from here records: purpose · reference screen · entry · exit · layout · header · content ·
toolbar · primary action · secondary actions · modals · gestures · loading · empty · error · success · dark ·
light · small screen · large screen · accessibility behaviour.

### 6.1 Home
Purpose: get to a scan in one tap. Entry: app start, tab bar. Exit: any tab, document, scanner.
Layout: scroll column — header (wordmark + Tools + Settings) → search → hero gradient card → Recent rail →
Favourites rail → Folder list → 110 dp bottom inset for the tab bar.
States: loading (spinner), empty (illustrated empty state with Scan), populated, error (repository message).

### 6.2 Library
Header: title + layout toggle. Below: search field, filter/sort chips, conditional selection bar
(select-all, favourite, move, delete), then grid (`Adaptive 132 dp`) or list.
States: loading, empty, no-results, populated, selection, confirming delete, move sheet, new-folder dialog.

### 6.3 Scanner
Two stages. **Capture:** full-bleed black camera, top glass row (close, mode chip, flash, lens switch),
bottom shutter + page count, a quality line and (in auto mode) a progress bar. **Review:** segmented
Crop/Look, page canvas, enhancement chips, brightness and contrast sliders, add page, save, remove page.
States: permission-denied copy, camera error, processing overlay, save dialog, error dialog.
The viewfinder draws the detected page outline: green once the whole page is inside the frame, amber while
it is cut off or too far away — the outline is the user's feedback for both capture and auto-capture.

### 6.4 Document
Header: back, name, page count, favourite, delete. Body: adaptive page grid with per-page rotate/delete,
long-press to reorder, tap to open a full-screen page reader. Footer: PDF (primary), add page, extract text,
share.
States: empty pages, busy overlay, rename dialog, delete confirmation, OCR result dialog, message dialog.

### 6.5 PDF viewer
Back + title + page count header, then a lazy column of pages rendered one at a time, page labels beneath.
States: rendering, page error, loaded.

### 6.6 Tools
Adaptive grid of 9 tiles; unavailable tiles are dimmed and say "Not in this build".

### 6.7 Settings
Grouped glass cards: appearance, layout, default enhancement, auto-capture, PDF page size, OCR capability
(truthful), privacy statement, about. Every control writes to DataStore immediately.

### 6.8 Onboarding
Four pages, horizontal pager, animated dot indicator, Skip and Next/Get started.

### 6.9 Signature
White canvas with baseline, undo, clear, save; list of saved signatures with removal.

## 7. Motion

| Interaction | Treatment |
| --- | --- |
| Tab change | Colour tween 180 ms + 14 dp underline |
| Primary button press | Scale to 0.97, 120 ms |
| Chip selection | Background/foreground colour tween 160 ms |
| Navigation push/pop | Navigation-Compose default fade/slide |
| Processing | Indeterminate spinner over a 45–55 % scrim |

Not yet implemented: bottom-sheet motion, page-reorder motion, shared-element thumbnail transition,
reduced-motion handling.

## 8. Accessibility rules

- Every icon-only control has a `contentDescription`.
- Text uses `sp`; layouts avoid fixed heights that clip at 200 % font scale.
- Accent-on-glass pairs were chosen to exceed 4.5:1 for body text; `textTertiary` is metadata only.
- Nothing is communicated by colour alone: selection also changes surface strength and shows a count. The
  viewfinder outline is an example — the quality line under the shutter says the same thing in words.

## 9. Adaptive behaviour

`GridCells.Adaptive` everywhere; no fixed column counts. Tablet gets more columns, not larger cards. A
navigation rail for ≥ 600 dp is planned (UI-NAV-014) and not implemented.
