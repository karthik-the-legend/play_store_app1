# Third-party software, fonts and models

Everything FormKit ships that someone else made, and what's used only to build and test it. The app shows the same notices under **Settings > Open-source licences** (`app/src/main/assets/licenses`). The website keeps its licence files next to the code they cover.

The redesign added no app or website library. It swapped the typeface files and removed Anek.

## In the Android app

| Part | Version | Licence | Used for |
|---|---|---|---|
| AndroidX Core, Splashscreen, Activity, Lifecycle | 1.19.0, 1.2.0, 1.13.0, 2.11.0 | Apache 2.0 | App shell |
| Jetpack Compose with Material 3 | BOM 2026.09.00 | Apache 2.0 | All screens |
| Navigation Compose | 2.10.1 | Apache 2.0 | Moving between screens |
| DataStore Preferences | 1.2.1 | Apache 2.0 | Settings and recent files |
| Protocol Buffers, inside DataStore | from DataStore | BSD 3-Clause | DataStore's file format |
| ExifInterface | 1.4.2 | Apache 2.0 | Photo rotation |
| CameraX | 1.6.2 | Apache 2.0 | Scan to PDF camera |
| Kotlin, coroutines, serialization | 2.4.20, 1.11.0, 1.11.0 | Apache 2.0 | Language and background work |
| Dagger Hilt, AndroidX Hilt | 2.60.1, 1.4.0 | Apache 2.0 | Wiring |
| Coil | 3.6.2 | Apache 2.0 | Showing pictures |
| Okio, inside Coil | from Coil | Apache 2.0 | Reading files |
| Telephoto | 0.19.0 | Apache 2.0 | Full-screen zoom |
| MediaPipe Tasks Vision | 1.0.0 | Apache 2.0 | Running the two models below |
| Selfie segmenter, BlazeFace short range | bundled `.tflite` | Apache 2.0 | Background removal, head position |
| PdfBox-Android, without BouncyCastle | 2.0.27.0 | Apache 2.0 | PDF tools |
| Guava, inside CameraX and MediaPipe | from those | Apache 2.0 | Shared utilities |
| Google Mobile Ads, User Messaging Platform | 25.4.0, 4.0.0 | Android SDK licence, not open source | Ads and consent in the free version |
| Google Play Billing | 9.1.0 | Android SDK licence, not open source | FormKit Pro |

## On the website

| Part | Licence | Used for | Licence file |
|---|---|---|---|
| PDF.js | Apache 2.0 | Reading PDFs | `docs/site/vendor` |
| pdf-lib | MIT | Writing PDFs | `docs/site/vendor` |
| MediaPipe Tasks Vision and selfie segmenter | Apache 2.0 | Changing a photo's background | `docs/site/vendor` |

They load only when a tool needs them, from FormKit's own address.

## Fonts

| Font | Where | Licence |
|---|---|---|
| Plus Jakarta Sans | App and website headings | SIL Open Font License 1.1 |
| Inter | App and website text | SIL Open Font License 1.1 |
| IBM Plex Mono | File sizes and pixels | SIL Open Font License 1.1 |

The files are cut down to the characters used. Full licences: `app/src/main/assets/licenses` and `docs/site/licenses`.

## Pictures and icons

- **Line icons:** Lucide, ISC licence, plus a few Material Icons, Apache 2.0.
- **3D illustrations:** made for FormKit.
- **Sample portrait and signature:** AI-generated and made up. Nobody real is shown.

## Only for building and testing, never shipped

JUnit 4.13.2 (EPL 1.0), Turbine 1.2.1, AndroidX Test, Espresso, Robolectric 4.18.1 (MIT), Roborazzi 1.84.0, LeakCanary 2.14 (debug builds only). Apache 2.0 unless noted.
