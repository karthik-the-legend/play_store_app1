# FormKit quality audit

30 December 2026. App version in the code: 1.0.4. Website: not published.

Every output below was opened by a second program (Pillow for pictures, pypdf for PDFs), not only by FormKit.

## Problems found and corrected

| # | Problem | Where | Correction | Test |
|---|---|---|---|---|
| 1 | The library that finds the person sent usage reports to Google (app name, version, how often and how fast), while the privacy policy promises no analytics. No photo was ever sent. | App | Its do-nothing logger is swapped in when the app is built | `PassportPipelineTest`, and the built app is inspected |
| 2 | Pages taken out of a PDF could carry the pages left behind, hidden inside the file, when links pointed at them | App and website | Links to pages left behind are dropped | `FileIntegrityTest`, website file test |
| 3 | Merged and split PDFs held second, hidden copies of linked pages, and links led to those | Website | Links lead to the real page and the copies are gone | Website file test |
| 4 | Background removal failed on a computer with a full disk, and blamed the connection | Website | Unpacked in memory; the message names storage too | Both ways tried side by side on a full disk |
| 5 | A saved exam signature was not ticked off its form | App | Recorded with the form, as photos were | Read in code |
| 6 | Android 9 and older: "Delete" removed a document from the list but left the file on the phone | App | The file is deleted too, only inside FormKit's own folders | `LegacyStorageTest` |
| 7 | Android 9 and older: a failed save could leave half a file | App | Removed | `LegacyStorageTest` |
| 8 | Half a PNG or WebP could be called readable | App | The end of the file is checked | `FileIntegrityTest` |
| 9 | A narrow size range, such as 190-200 KB, could be called impossible when it was not | App | A few nearby picture sizes are tried | `FileIntegrityTest` |
| 10 | Choosing the sharpest version could drop under the minimum size | App | Such versions are skipped | `SizeTargeterTest`, `FileIntegrityTest` |
| 11 | UPSC asks for the file names photo.jpg and signature.jpg; the app neither used nor checked them | App | Both | `NamesTest` |
| 12 | Hindi file names lost their vowel signs, and long ones could be cut through a letter | App | Fixed | `NamesTest` |
| 13 | "Fix this file" was out of sight on a laptop | Website | Moved under the verdict | Seen at 1366x768 and 1440x900 |
| 14 | On 320 px phones, file names in Merge and Image to PDF shrank to one letter; at 160% text the header and the Railway button overflowed | Website | Fixed | Seen at 320 px and 160% text |
| 15 | Licence notices were incomplete: MediaPipe's own notices, Apache, BSD, MIT and ISC texts were missing | App and website | Full texts in Settings, Licences and in `docs/licences.txt` | Read |
| 16 | The privacy policy did not say that saved files stay after FormKit is removed, nor cover the website | Policy | Corrected | Read |
| 17 | The app required a rear camera, so Google Play would have hidden it from devices without one | App | The camera is optional | `ManifestTest` |
| 18 | On a finished exam photo, and in the website's exam list, points the notice only recommends (a white background, no harsh shadows) read like rules | App and website | Marked "(recommended)" | `ScreensTest`, seen on Android and in the browser |
| 19 | SSC notices with long names touched each other | App | Spaced | Seen on Android |

## Website: files made in Chrome, then opened elsewhere

| Test | Result |
|---|---|
| 3.1 MP detailed photo, up to 50, 100, 200, 500 KB | 46,122; 99,178; 196,013; 486,939 bytes |
| Same photo, 20-50, 50-100, 190-200 KB | 46,122; 99,178; 196,013 bytes |
| Same photo at full pixels, up to 10 or 20 KB, or 20-21 KB | Refused: "The smallest it can go is about 32 KB" |
| 200x230, 20-50 KB | 200x230, 45,105 bytes |
| All 8 camera orientations | 400x600, every corner in its right place |
| Transparent PNG | PNG with transparency kept; as JPG, on white |
| PNG named .jpg, 24 MP photo, long Hindi name | All correct |
| Cut-short photo, cut-short PNG, cut-short PDF, empty PDF, password PDF, PDF locked against changes | All refused with the reason |
| Merge 3 + 2 pages | 5 pages in the chosen order, links right |
| Take out pages 4 and 2 of 5 | Those 2, in that order, nothing hidden |
| 1.5 MB PDF with photos, up to 600 and 300 KB | 505,460 and 283,973 bytes, text still searchable |
| Same, up to 60 KB | 57,291 bytes. The pages become pictures, so the text is no longer searchable |
| Same, up to 5 KB | Refused |
| Print sheet | JPG 1800x1200 at 300 dpi; PDF 152.4 x 101.6 mm |
| Photos to PDF, scan | A4 pages, turned to suit the photo; 1 straightened A4 page |

Requests during all 42 jobs: none outside the site, and nothing but plain downloads of the site's own files. No file was sent anywhere.

The exam checker was rerun: locked, broken and wrong files, wrong page size, sideways photo, wrong name, reuse between exams, sending a file to a tool and back, and Remove all. All pass.

All 20 pages were checked again after the last changes: nothing overflows at 7 widths from 320 to 1920 px, and the accessibility checker (axe) found no real problem in light or dark. Its two contrast warnings are false: it cannot see the coloured highlight that slides behind the chosen option.

The 71 old website screens that still apply were captured again and compared with the old ones, side by side. Also seen: a 320 px phone, a tablet, 160% text, a keyboard-height screen, a long Hindi file name, and error messages.

## App: files made by the app's own code, then opened elsewhere

Made by the app's real code in Android's own graphics library, running on a computer (Robolectric), then read by Pillow and pypdf.

| Test | Result |
|---|---|
| 3 MP photo, up to 10, 20, 50, 100, 200, 500, 1000 KB | 9,930; 19,944; 49,137; 97,351; 199,413; 498,127; 940,592 bytes |
| Same photo, 20-50, 50-100, 190-200, 20-21 KB | 49,137; 97,351; 199,413; 20,516 bytes |
| 413x531 px, 20-50 and 50-100 KB | 413x531, 44,898 and 97,778 bytes |
| Limits that cannot be met | Reported, and no file is left behind |
| All 8 camera orientations | 400x600, every corner in its right place |
| Transparent signature | PNG, clear to solid ink |
| 140x60 signature | 140x60, 4,507 bytes |
| Print sheets of 4 and 8 | 1200x1800 and 1800x1200 at 300 dpi, which is 4x6 inches |
| Merge 3 + 2 pages; take out pages 4 and 2 | Right order; exactly 2 pages in the file |
| 1.52 MB PDF under 380 KB | 377,557 bytes, text still searchable |
| Password PDFs (RC4, AES-128, AES-256) | Open only with the password, saved without it |
| Photos to PDF | A4 and Letter pages, exact sizes |
| Photos cut to 50% and 95% | Refused every time |

A 1 KB minimum counts as 1,024 bytes and a 1 KB maximum as 1,000, so a file passes whichever way the form counts.

## Android

Run on an Android 17 emulator (API 37) with the network off, using the debug build. Not a real phone.

Tests on the device, all passing: file checker 1, passport 5 (including that nothing is reported to Google), resize 7, signature 5, scan 4, navigation 3, PDF 11.

Used by hand:

| Journey | Result |
|---|---|
| Resize a photo to 20 KB, save, share | 19,970 bytes in Pictures/FormKit; Android's share sheet opened with the picture. Nothing was sent |
| Passport photo, custom blue background | 413x531, 300 dpi, 122,901 bytes, clean edges round the hair |
| IBPS photo from the exam page | 200x230, 300 dpi, 30,937 bytes; ticked off on the exam page, manual review still asked for |
| A picture with no person in it | "No person was found in this photo" |
| Draw a signature | 930x366 JPEG, 19 KB; an older file of the same name was kept |
| Merge two PDFs | 6 pages in the chosen order |
| Password PDF, wrong password | The reason is shown, and the box stays above the keyboard |
| Camera refused, then allowed | A way forward is offered; then a picture is taken. The emulator's scene has no page in it, and FormKit said so |
| Delete a file | Asked first; gone from the list and the phone |
| Dark theme, 1.8x text | Home and Files read well; Settings seen in dark |

Afterwards the app's log held no file names, addresses or passwords, its private folders held no copies of the files, and there were no crashes. It used 207 MB of memory. Cold start took 7 to 12 s on this slow emulator with the debug build; that says nothing about a real phone, which was not measured.

## Builds and tests

| Check | Result, 30 December 2026, final code |
|---|---|
| Unit tests | 299 run, 299 pass |
| Lint | 0 errors, 72 warnings (mostly newer library versions, plural forms and style) |
| Debug app | Built, 80 MB |
| Release bundle | Built and signed, 37.7 MB, version 1.0.4 (5). The usage reporter is replaced, the test shop is absent, licence texts are inside |
| Website | Rebuilt, 20 pages |

```powershell
$env:JAVA_HOME = "D:\android-toolchain\jdk"; $env:GRADLE_USER_HOME = "D:\android-toolchain\gradle-home"
.\gradlew.bat testDebugUnitTest
.\gradlew.bat lintDebug
.\gradlew.bat assembleDebug
.\gradlew.bat bundleRelease
cd docs; node _src/build.mjs
```

Install on a phone with USB debugging on:

```powershell
D:\android-toolchain\sdk\platform-tools\adb.exe install -r app\build\outputs\apk\debug\app-debug.apk
```

If the phone has FormKit from Google Play, the debug app has a different signature. Remove the Play one first, which clears FormKit's own list (saved files stay).

## Still open

Not tested:

- A real phone: speed, camera quality, TalkBack, and Android versions other than 17 with this code.
- Real ads and a real purchase. The debug app uses a pretend shop.
- The release bundle was inspected but not installed and run.
- By hand on Android: images to PDF, split, PDF to images, print sheet, PDF compression, and unlocking with the right password. Their code passes its tests, and their screens were drawn on the computer.
- The "working" message was never seen in its new look. It goes too quickly to photograph.
- Safari, Firefox, and screen readers.

To decide or do:

- The version on Google Play (1.0.4) still sends the photo library's usage reports. Only a new release fixes that, and it needs a higher version number.
- Hindi was in the audit brief, but the instruction before it was English only. The app and site are English only; Hindi file names work.
- The Railway notices could not be opened again to confirm the rules, and the app says so.
- The website is not published, and its Terms page is a draft.
