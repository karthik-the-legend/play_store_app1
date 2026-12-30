# FormKit redesign: what was tested, and what was not

29 December 2026. App version in the code: 1.0.4.

## Read this first

- **The website was tested in a real browser** (Chrome, on a Windows computer).
- **The app was run on an Android 17 emulator** on 30 December 2026, not on a real phone. What was used by hand, and what was not, is in [the audit](../audit/README.md).
- **One app screen has not been seen in the new design**: the working message, which goes too quickly to photograph.

## App

| Check | Result |
|---|---|
| Unit tests | 299 run, 299 pass |
| Screens drawn and looked at | 49 of the 51 original ones, plus new screens, double text size, 320 dp phone, tablet and landscape |
| Lint | 0 errors, 72 warnings |
| Debug build, and device tests compile | Both built |
| Release build | Built and signed, 37.7 MB |

The unit tests make real files with the app's own code and check them against the exam rules, and check that an impossible size is reported honestly.

Found and fixed on the last pass: at double text size "FormKit" broke into one letter per line on Home, and the tab names were cut off.

## Website: files made by every tool

Each tool was used in Chrome, its download saved, and the file opened by separate programs (Pillow and pypdf). 35 files, all valid.

| Tool | Asked for | Got |
|---|---|---|
| Resize, 413×531 | up to 10, 20, 30, 50, 100 KB | 9,905; 19,822; 29,476; 49,401; 64,408 bytes, all 413×531 |
| Resize for IBPS photo | 200×230, 20–50 KB | 200×230, 46,105 bytes |
| Compress photo | up to 20 and 50 KB | 19,655 and 48,612 bytes |
| Passport 35×45 mm | 300 dpi, up to 50 KB | 413×531, 300 dpi, 49,401 bytes |
| Passport 2×2 inch, 51×51 mm | 300 dpi, up to 50 KB | 600×600 and 602×602, 300 dpi |
| Print sheet | 6×4 inch | JPG 1800×1200 at 300 dpi; PDF 432×288 points |
| Transparent signature, transparent photo | PNG | PNG with transparency |
| Signature for IBPS, SBI, SSC, RRB, UPSC, NEET | each form's rule | all pass the checker |
| Compress PDF | up to 100, 300, 500 KB | 93,849; 220,741; 353,373 bytes, 4 pages each |
| Merge, split, images to PDF, PDF to images, scan | correct pages | 5, 2, 2 pages; 4 images; 1 page |

Refused with a clear reason: a limit too small to reach, a minimum too high for the picture, a text file as a photo, a text file as a PDF, a photo as a PDF. No file is padded with blank data to reach a minimum.

## Exam workspace: every exam on the website

All 14 exams were worked through in Chrome: choose each file, correct it, check it again, tick the manual review, save it, and save the ZIP. A separate Python program then opened every saved file and compared it with numbers typed in from the notices.

| Check | Result |
|---|---|
| Documents across the 14 exams | 39 of 39 corrected files meet their rule, and all 14 ZIPs open |
| Password-protected, cut-off and wrong-type files | refused, with the reason and what to do |
| PDF below the minimum | refused; the advice is to scan again |
| Letter-size PDF for IBPS | put on A4, 595×842 points |
| Photo given where a PDF is needed, sideways photo, PNG renamed .jpg, wrong file name for UPSC | each corrected |
| Moving between documents and exams | the file, the correction and the ticks are kept |
| Same photo for another exam | reused without choosing it again |
| Change the background in the photo tool | the file comes back to its place and is checked again |
| 64 views: 8 states, 8 widths, light and dark | nothing overflows, contrast meets WCAG AA, controls named and 44 px |
| Keyboard | search, notice, document, correction, ticks and save all work, and focus stays put |

The signature for IBPS and SBI comes out at 276×118 px, not the preferred 140×60: at 140×60 it can't reach the 10 KB minimum without blank data. The page says so.

## Website: other checks

| Check | Result |
|---|---|
| Exam rule limits, one step either side of each | 163 checked, 0 wrong |
| Sizes from 320×568 to 1920×1080, light and dark | 91 views in English: nothing overflows, no unnamed controls, no text contrast below WCAG AA |
| Keyboard: skip link, focus rings, dialogs, menu, Escape, arrows | all pass |
| Reduced motion | nothing keeps moving |
| Private | requests go only to the site's own address, and nothing is uploaded |
| Offline | resizing works with the page already open; the site can't be opened for the first time offline |
| "Fix this file" and "Choose a file" | the file arrives in the right tool |

Not tested: Safari, Firefox, a real phone's browser, or a screen reader.

## Speed

Chrome with a processor slowed 4 times and a slowed network, on a busy computer, no compression from the server. Treat as rough.

| Page | Requests | Size | Largest paint | Layout shift |
|---|---|---|---|---|
| Home | 19 | 540 KB | 1.1–3.9 s | 0 |
| Photo | 11 | 176 KB | 2.1–5.0 s | 0 |
| Signature | 11 | 172 KB | 1.9–2.7 s | 0 |
| PDF | 11 | 185 KB | 2.7–5.1 s | 0 |

App speed has not been measured: that needs a phone.

## Build and install

You need JDK 17, the Android SDK and Node.

```powershell
.\gradlew.bat :app:testDebugUnitTest :app:lintDebug
```

```powershell
.\gradlew.bat :app:installDebug
```

```powershell
.\gradlew.bat :app:bundleRelease
```

The second needs a phone with USB debugging on. The third writes `app/build/outputs/bundle/release/app-release.aab`.

Website: `node docs/_src/build.mjs` writes the pages. To look at it, serve `docs` with any local web server; opening the files directly does not work.

## Still open

- Run the app on a real phone before releasing it.
- The version is still 1.0.4, so it must go up before a Play upload.
- ₹299 is a test price; set the real one in Play Console.
- The Terms page is a draft, not legal advice.
- Exam rules change each year and need checking against the notices.
- The website is not published.
