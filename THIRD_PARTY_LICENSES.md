# Third-Party Licences

Every dependency below is Apache-2.0 unless stated otherwise. Lumen Scan itself is MIT.

| Component | Version | Licence | Purpose |
| --- | --- | --- | --- |
| Kotlin standard library | 2.0.20 | Apache-2.0 | Language runtime |
| AndroidX Core KTX | 1.13.1 | Apache-2.0 | Platform helpers |
| AndroidX Activity Compose | 1.9.2 | Apache-2.0 | Edge-to-edge, activity result APIs |
| AndroidX Lifecycle | 2.8.6 | Apache-2.0 | ViewModel, lifecycle-aware collection |
| AndroidX Navigation Compose | 2.8.2 | Apache-2.0 | Navigation graph |
| Jetpack Compose (BOM 2024.09.03) | — | Apache-2.0 | UI toolkit |
| Compose Material 3 | via BOM | Apache-2.0 | Base components and shape/typography system |
| Compose Material Icons Extended | via BOM | Apache-2.0 | Icon set |
| AndroidX Room | 2.6.1 | Apache-2.0 | Local SQLite persistence |
| AndroidX DataStore | 1.1.1 | Apache-2.0 | Preferences |
| CameraX | 1.3.4 | Apache-2.0 | Camera preview and capture |
| AndroidX ExifInterface | 1.3.7 | Apache-2.0 | Orientation metadata |
| AndroidX WorkManager | 2.9.1 | Apache-2.0 | Declared for future background jobs (unused in 0.1.0) |
| AndroidX Biometric | 1.1.0 | Apache-2.0 | Declared for SEC-005 (unused in 0.1.0) |
| ML Kit Text Recognition | 16.0.0 | Google ML Kit Terms of Service | On-device Latin-script OCR |
| Kotlin Coroutines | 1.8.1 | Apache-2.0 | Concurrency |
| JUnit 4 | 4.13.2 | EPL-1.0 | Unit tests |
| AndroidX Test / Espresso | 1.2.1 / 3.6.1 | Apache-2.0 | Instrumentation tests |
| Apache PDFBox | 2.0.27 | Apache-2.0 | **Test only** (`testImplementation`): re-opens the generated PDF and extracts its text to prove the searchable layer round-trips. Not in the APK |

## Notes

- **ML Kit** is not Apache-2.0. It is distributed under Google's ML Kit terms, is free for on-device use,
  and ships its Latin model inside the APK (no Play Services required at runtime, no network call).
  A future Arabic/Urdu recogniser must be checked against those terms before being bundled.
- No GPL, AGPL or source-available-copyleft component is used, so the MIT licence on this project stays
  valid for the whole binary.
- **The enhancement pipeline added in CR-011 is original Kotlin** (`imaging/enhance/GrayOps.kt`). CLAHE,
  Sauvola thresholding and unsharp masking are published algorithms implemented here from their
  descriptions; no library code was copied, so no new licence row was created for it.
- No proprietary CamScanner asset, font, icon set or design file is included. The design language is
  original; the benchmark informed behaviour, not artwork.
- **PDFBox is test scope only.** It is never packaged into the APK; the shipping PDF writer
  (`TextPdfWriter`) is hand-written Kotlin with no third-party code. The dependency exists so a real PDF
  reader can verify the output instead of the writer marking its own homework.
- This file must be regenerated whenever a dependency is added. A dependency added without a row here is
  a documentation defect.
