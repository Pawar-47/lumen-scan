# Android Compatibility

**Minimum:** Android 9, API 28 · **Target/compile:** API 35 · **JVM:** 17

## API-sensitive decisions

| Area | Decision | Why |
| --- | --- | --- |
| Camera | CameraX 1.3.4, not `android.hardware.Camera` | Single API across API 28+, automatic lifecycle handling, no vendor-specific camera2 quirks |
| Storage | App-private `filesDir` + Storage Access Framework | No `WRITE_EXTERNAL_STORAGE`, no scoped-storage breakage on 29+ |
| Media permission | `READ_MEDIA_IMAGES` (33+) with `READ_EXTERNAL_STORAGE maxSdk=32` | Both declared; the app prefers SAF pickers so neither is strictly needed |
| Edge to edge | `enableEdgeToEdge()` + `WindowInsetsController` | Behaviour consistent from 28 to 35 |
| PDF | `PdfDocument` / `PdfRenderer` (API 19/21) | No third-party PDF native library |
| Blur | Layered translucency, not `Modifier.blur` | `RenderEffect` blur is 31+; the design must look identical on 28 |
| Adaptive icon | `mipmap-anydpi-v26` + `mipmap-anydpi` fallback | Pre-26 devices still resolve a launcher icon |
| Back navigation | `enableOnBackInvokedCallback` not enabled | Predictive back (33+) is not yet adopted; system back still works via Navigation-Compose |

## Version matrix and current verification state

| Android | API | Expected behaviour | Verified |
| --- | --- | --- | --- |
| 9 | 28 | Minimum supported target | ✗ not run |
| 10 | 29 | Scoped storage | ✗ |
| 11 | 30 | One-time permissions | ✗ |
| 12 | 31 | Approximate location/notification changes (n/a) | ✗ |
| 13 | 33 | `READ_MEDIA_IMAGES`, notification permission | ✗ |
| 14 | 34 | Partial photo access | ✗ |
| 15 | 35 | Edge-to-edge enforcement | ✗ |
| 16 | 36 | Forward compatibility | ✗ |

Nothing in the table is verified. The manifest and code are written to compile and run across 28–35, but
**no emulator or device run has happened** — see [TEST_STRATEGY.md](TEST_STRATEGY.md).

## Layout adaptation

- Library and Tools use `GridCells.Adaptive`, so a tablet or unfolded foldable gets more columns instead
  of stretched cards.
- All screens are `fillMaxSize` with insets padding; no fixed widths.
- `supportsRtl="true"` is declared, so once Arabic/Urdu resources exist the layout mirrors.

## Known adaptation gaps

- No `WindowSizeClass`-driven navigation rail (UI-NAV-014).
- Landscape camera framing is untuned.
- Foldable hinge/posture handling is not implemented (AND-021/022).
