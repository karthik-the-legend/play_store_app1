# FormKit: features and UI

FormKit is an Android app that gets photos, signatures and PDFs ready for online forms, such as exam applications, job portals and government sites. All the work happens on the phone: files are never uploaded, and there is no account.

| | |
|---|---|
| Current release | **1.0.4** |
| Works on | Android 7.0 and newer |
| Price | Free with ads; one payment for FormKit Pro removes them |
| Tools | 9: three for photos and signatures, six for PDFs |
| Internet | Not needed for any tool; used only for ads and the Pro purchase |

> **Two versions are described here.** Anything marked **[Next]** is built in the project but is **not in 1.0.4**. Everything else is in 1.0.4.

## Contents

1. [Photo and signature tools](#1-photo-and-signature-tools)
2. [PDF tools](#2-pdf-tools)
3. [Exam forms (Next)](#3-exam-forms-next)
4. [Saving, sharing and recent files](#4-saving-sharing-and-recent-files)
5. [Privacy and permissions](#5-privacy-and-permissions)
6. [Free version and FormKit Pro](#6-free-version-and-formkit-pro)
7. [The UI, screen by screen](#7-the-ui-screen-by-screen)
8. [Design system](#8-design-system)
9. [Accessibility](#9-accessibility)
10. [Known limits](#10-known-limits)
11. [1.0.4 compared with the next version](#11-104-compared-with-the-next-version)

---

## 1. Photo and signature tools

### Resize to exact KB

Makes a photo fit under a size limit without going over it.

| Option | Choices |
|---|---|
| Opens | JPEG, PNG, WebP, HEIC (HEIC needs Android 9 or newer) |
| Size limit | 20, 50, 100, 200 or 500 KB, 1 MB, or your own from 5 KB to 50,000 KB |
| Minimum size | Optional, for forms that also refuse files that are too small |
| Dimensions | Keep original, 200×230, 140×160, 160×160, 300×300, 413×531 (passport), or your own up to 8000 px a side |
| Format | JPEG or PNG |
| Allow smaller dimensions | Shrinks the photo when lowering quality alone can't reach the limit |

- The result shows before and after, with file size, dimensions and how much smaller it is.
- If a limit can't be reached, the app says the smallest size it can reach and what to change.
- **[Next]** Drag the crop to choose which part of the photo stays. In 1.0.4 it always crops from the centre.
- **[Next]** If a JPEG is under the minimum size, blank data is added to reach it. The picture doesn't change, and the app tells you.

### Passport photo

Turns a portrait into a correctly sized photo with a plain background.

| Option | Choices |
|---|---|
| Start with | Camera or an existing photo |
| Photo size | India 35×45 mm, US 2×2 in, 51×51 mm, Schengen 35×45 mm, or your own in mm, inches or pixels |
| Resolution | 300 DPI; can be changed for a custom size |
| Background | White, light blue, light grey, red, or any custom colour |
| File size limit | None, 20, 50, 100 or 200 KB, or your own |

- **Background removal** runs on the phone (Android 8 or newer).
- **Position:** drag and pinch, with guide lines for the top of the head, eyes and chin. Auto-fit does it for you.
- **Touch up:** Erase and Restore brushes with adjustable size, undo and undo all.
- **Print sheet:** 1 to 12 copies on a 4×6 inch sheet, as many as fit, saved as JPEG or PDF. No watermark.
- **[Next]** Optional white strip under the face with the name and the date the photo was taken.

### Signature

Lifts a signature off paper, or lets you draw one.

| Option | Choices |
|---|---|
| Start with | Camera, an existing photo, or drawing with a finger or stylus |
| Clean-up | Removes paper, ruled lines and shadows, with an ink strength slider |
| Crop | Auto crop, whole photo, or drag the frame |
| Pen when drawing | Thin, medium or bold; undo and clear |
| Background | White (JPEG) or transparent (PNG) |
| Size limit | None, 10, 20 or 50 KB, or your own |
| Dimensions | Fit signature, 140×60, 160×60, or your own |

For an exact size, space is added around the signature, so no part of the name is cut off.

---

## 2. PDF tools

| Tool | What it does | Options |
|---|---|---|
| **Scan to PDF** | Photographs pages, finds their edges, straightens and cleans them | Up to 30 pages, from camera or photos. Looks: Original, Greyscale, Black & white, Enhanced. Rotate, adjust corners, choose page size. Limit: none, 200 KB, 500 KB, 1 MB or 2 MB |
| **Images to PDF** | Puts photos into one PDF, one per page | Up to 50 photos, reorder. A4, Letter or fit to photo. Auto, portrait or landscape. No, small or large margin |
| **Compress PDF** | Shrinks a PDF under a limit | 100, 200 or 500 KB, 1 MB, 2 MB, or your own |
| **Merge PDFs** | Joins two or more PDFs | Drag, or use arrows, to set the order |
| **Split PDF** | Takes pages out | Page ranges such as `1-3, 5, 8-` (one PDF per range), or tap pages to put them in one PDF |
| **PDF to images** | Saves pages as pictures | All or chosen pages; 72, 150 or 300 DPI; JPEG or PNG |

- **Compress PDF keeps text sharp.** It shrinks the pictures and leaves text selectable. It turns pages into images only when nothing else reaches the limit, and tells you when it does.
- **Password-protected PDFs** open after you type the password. The new file has no password. PDFs locked to a digital certificate can't be opened.

---

## 3. Exam forms [Next]

**This whole section is not in 1.0.4.**

Pick the form you're filling, and each file starts with that form's rules already set.

| Form | Files | Size | Pixels | Rules taken from |
|---|---|---|---|---|
| **IBPS** and **SBI** | Photo | 20–50 KB | 200×230 (preferred) | IBPS CRP CSA-XVI notice, 1 August 2026; SBI Clerk notice CRPD/CR/2026-27/17, August 2026 |
| | Signature | 10–20 KB | 140×60 (preferred) | |
| | Left thumb print | 20–50 KB | 240×240 (preferred) | |
| | Handwritten declaration | 50–100 KB | 800×400 (preferred) | |
| **SSC** | Signature | 10–20 KB | None stated | SSC CGL notice, 21 May 2026 |
| **Railway (RRB)** | Signature | 30–49 KB | At least 140×60 | RRB NTPC notice CEN 06/2026, 7 October 2026 |
| **UPSC** | Photo | 20–200 KB | None stated | UPSC photo and signature instructions, February 2026 |
| | Signature, signed three times | 20–100 KB | 350×350 to 500×500 | |
| **NEET UG** | Photo | 10–200 KB | None stated | NEET UG 2026 bulletin, February 2026 |
| | Signature | 10–100 KB | None stated | |
| | Finger and thumb prints | 50–200 KB* | None stated | |

All of these files must be JPG. Certificates, as PDF: IBPS up to 500 KB, Railway up to 400 KB (only for SC and ST candidates who want the free travel pass), NEET 50–300 KB.

\* The NEET bulletin gives two different ranges for this file. 50–200 KB fits both.

> Rules change every year. The app tells people to compare with their own notice, and every number can be edited. FormKit isn't connected to any exam body.

- **Make it** opens the right tool with the rules filled in.
- **Check a file** tests a file you already have for size, pixels and real format. It catches a PNG that was only renamed to .jpg.
- **Result checklist** says whether a finished file meets the rules, might not pass, or doesn't meet them.
- **Progress** shows how many of the form's files are saved on the phone.
- **Live photo notes:** SSC and Railway take the photo by camera while you apply, so the app offers no photo file for them.

---

## 4. Saving, sharing and recent files

- **Save to phone:** photos go to `Pictures/FormKit`, PDFs to `Documents/FormKit`.
- **Share** sends the result straight to another app.
- **Do another** starts again with a new file.
- **Recent files** lists what you've saved (up to 100), to share again or delete.
- **Temporary files** are cleared automatically after a day, or by hand in Settings.

## 5. Privacy and permissions

- Files are opened, processed and saved on the phone. FormKit has no server, cloud storage, account or analytics.
- Android's backup of the app's data is turned off.
- The app asks for the **camera** only to take photos and scan, and for **storage** only when saving on Android 9 or older.
- The free version's ads come from Google AdMob, which uses the phone's advertising ID.

## 6. Free version and FormKit Pro

| | Free | Pro |
|---|---|---|
| All nine tools | Yes | Yes |
| Watermark | None | None |
| Ads | Yes | None |
| Payment | None | Once, no subscription |

- Full-screen ads appear only after a task finishes, never after the first two tasks, and at most once every 90 seconds.
- Recent files can show one ad in the list, labelled "Ad".
- Settings has Get Pro, Restore purchase and, where it applies, Ad privacy choices.

---

## 7. The UI, screen by screen

### How the screens connect

```text
First launch:  Onboarding (3 pages) ──► Home

Home ──► Tool ──► Adjust ──► Result ──► Save / Share / Do another
  ├────► Exam form ──► Tool, with rules filled in      [Next]
  ├────► Recent files
  └────► Settings
```

### Onboarding

Three pages with drawn illustrations, plus Skip, Next and Get started:

1. Hit every upload limit
2. Photos and signatures, form-ready
3. Private by design

### Home

```text
┌──────────────────────────────────┐
│ FormKit                    ↺  ⚙ │  Recent files, Settings
│                                  │
│ Get your files form-ready        │  Large headline
│ Photos, signatures and PDFs…     │
│ (🔒 Works offline · Files never  │  Privacy badge
│     leave your phone)            │
│                                  │
│ Which form are you filling?      │  [Next]
│ [IBPS] [SBI] [SSC] [Railway] →   │  Swipe sideways
│                                  │
│ Photos & signatures              │
│ ┌──────────────────────────────┐ │
│ │ Resize to exact KB  Most used│ │  Wide indigo card
│ └──────────────────────────────┘ │
│ [Passport photo] [Signature    ] │
│                                  │
│ PDF tools                        │
│ [Images to PDF ] [Scan to PDF  ] │  Two columns of cards
│ [Compress PDF  ] [Merge PDFs   ] │
│ [Split PDF     ] [PDF to images] │
└──────────────────────────────────┘
```

Each card has an icon tile, a name and a one-line description. In 1.0.4 the indigo card sits directly under the badge and there is no form row.

### Exam form screen [Next]

One card lists every file the form needs. Each row has a small drawing in the file's real shape, its rules in indigo, a short tip, and the buttons **Make it** and **Check a file**. Below it are the live photo note and the notice the rules came from.

### Tool screens

Every tool follows the same three steps:

1. **Start:** what the tool does, one or two buttons to pick or take a file, and tips for a good result.
2. **Adjust:** a preview, then options as chips, switches and number fields. The main button stays at the bottom, and errors appear beside the field they're about.
3. **Result:** the finished file with its details, then Save to phone, Share and Do another.

Longer jobs show a progress window, for example "Page 3 of 12".

| Screen | Special controls |
|---|---|
| Passport photo | Position and Touch up modes, head guides, brush, colour picker, print sheet preview |
| Signature | Crop frame, ink strength slider, drawing pad |
| Scan to PDF | Built-in camera, draggable corners, look chips, page list |
| Merge PDFs, Images to PDF | Drag handles and up/down arrows |
| Split PDF | Page thumbnails to tap |
| Photo, signature and scan previews | **[Next]** Open full screen and zoom up to 16× |

### Recent files and Settings

- **Recent files:** each saved file has Share and Delete. When empty, it explains what will appear and offers "Resize a photo".
- **Settings:** theme (System, Light, Dark), save locations, temporary files, FormKit Pro, privacy, rate, share and version.

---

## 8. Design system

Built with Kotlin, Jetpack Compose and Material 3. There is one accent colour, and the app looks the same on every phone because it doesn't take colours from the wallpaper.

### Colours [Next]

| Role | Light | Dark |
|---|---|---|
| Accent (indigo) | `#3F3CBB` | `#BFBDFF` |
| Accent container | `#E3E1FF` | `#34309E` |
| Page | `#F5F5FA` | `#121318` |
| Card | `#FFFFFF` | `#1B1B21` |
| Main text | `#1B1B21` | `#E4E1E9` |
| Secondary text | `#47464F` | `#C8C5D0` |
| Error | `#BA1A1A` | `#FFB4AB` |

1.0.4 uses the same indigo with slightly different page and card shades.

### Type [Next]

Typeface: **Anek**, an open-source family designed in India. 1.0.4 uses the phone's own font.

| Style | Size | Used for |
|---|---|---|
| Display | 30 sp | The headline on Home |
| Headline | 22 sp | What a screen is for |
| Title | 18 / 16 sp | Sections, cards and rows |
| Body | 16 / 15 / 13 sp | Reading text and help |
| Label | 15 / 13 / 12 sp | Buttons, chips and badges |

### Shape, spacing and motion

- **Corners:** 12 dp for buttons, 16 dp for cards.
- **Spacing:** steps of 4, 8, 16, 24, 32 and 48 dp.
- **Icons:** the app's own line icons, plus standard ones for back, history and settings.
- **Illustrations:** drawn in code, so they follow the light and dark themes.
- **Motion in 1.0.4:** screens slide slightly and fade over 300 ms.
- **Motion [Next], "Spring cards":** a tapped card grows into its screen and shrinks back. Cards and main
  buttons give under the finger. The marker in a row of choices slides to the new one. Progress opens
  where the button was. On the result, the size counts down (Resize, Compress PDF), and the tick and photo
  spring in. All of it switches off with the phone's "Remove animations" setting.

## 9. Accessibility

- Labels for TalkBack, Android's screen reader.
- Large text: Home switches to one column and long screens scroll.
- Arrow buttons do the same job as dragging when reordering files.
- Light and dark themes throughout.

## 10. Known limits

- The app is in English only.
- Automatic background removal needs Android 8; on Android 7 you erase by hand.
- A hard shadow running across a signature can't always be removed.
- PNG files can only get smaller by reducing their dimensions.
- There is no way to choose a different save folder.

## 11. 1.0.4 compared with the next version

| Feature | 1.0.4 | Next |
|---|---|---|
| All nine tools, print sheets, Pro, dark mode | Yes | Yes |
| Exam forms with rules filled in | No | Yes |
| Check a file, and result checklists | No | Yes |
| Crop when resizing | From the centre | Drag to choose |
| Full-screen zoom on photos, signatures and scans | No | Yes |
| Name and date strip on photos | No | Yes |
| Reaching a minimum JPEG size | Explains why it can't | Fills up to it |
| PDFs at small size limits | Standard | Sharper pictures |
| Look | Phone's font | Anek font, white cards on a tinted page |

---

**Screenshots:** [docs/screenshots](docs/screenshots) shows the 1.0.4 look.
