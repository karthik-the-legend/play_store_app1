# Image quality pass, 29 December 2026

What was changed in the photo, passport and signature tools, what it measured before and after, and what
still can't be done. "Website" results were made by the real pages' code in desktop Chrome and read back by
Pillow, which shares no code with FormKit. "App" results come from Android's own image code running in tests
on a PC. **Nothing here was tested on a physical phone.**

## Faults found and fixed

| Fault | Where | Now |
|---|---|---|
| Pale ink, pencil and low contrast mostly vanished at the normal setting | App and website | How dark the ink is on that paper is measured first |
| A signature touching ruled lines or a hard shadow was deleted with them | App and website | The line is separated from the ink and only the line goes |
| The top quarter of the ink slider made every stroke up to 2.4 times too wide | App and website | Nothing is ever thickened |
| A photo a little over 4096 px, such as 4160 × 3120, was halved before anything else | App | Kept whole up to 16.8 million pixels |
| A 12 MP photo was resized to 4000 × 3000 even when only its KB were limited | Website | Kept at 4032 × 3024; whole up to 16.7 million pixels |
| Finished pictures were scaled by the browser's quick method | Website | One Lanczos step from the photo itself, then light sharpening, as in the app |
| A tight KB limit always shrank a page of text | Website | Larger sizes at lower quality are compared too, and the closest to the original wins |
| Zoomed-in passport photos were enlarged from the editor's 1600 px copy | App | Cut out again from the original |
| Wide-colour photos were not converted to ordinary colour | App | Converted while opening, from Android 8 |
| Cut-outs trimmed all loose hair, even on a plain wall | App and website | Hair the photo shows comes back; the outline never loses anything |
| The finished file's header was checked, not its picture | App | Decoded and compared with what was drawn; also whole, upright and within both limits |

## Signatures (website)

1600 × 900 photos of a drawn signature whose exact ink is known. "Kept" is the share of the ink that
survives. "Width" is the inked area against the true one, so 1.00 is right.

| Normal setting | Kept before | Kept now | Width before | Width now | Mean error before | Now |
|---|---|---|---|---|---|---|
| Blue pen in shadow | 100.0% | 99.4% | 1.08 | 1.00 | 1.38 | 0.32 |
| Fine 2 px pen | 100.0% | 99.9% | 1.19 | 1.06 | 1.52 | 0.53 |
| Pencil | 32.5% | 98.9% | 0.33 | 1.00 | 8.21 | 0.40 |
| Pale blue ink | 61.1% | 98.0% | 0.61 | 1.00 | 5.33 | 0.55 |
| Dark paper | 99.8% | 99.0% | 1.06 | 1.01 | 1.29 | 0.52 |
| Low contrast | 20.2% | 96.7% | 0.20 | 0.98 | 9.06 | 0.72 |
| Red ruled lines | 0.5% | 98.4% | 0.09 | 1.00 | 13.27 | 0.68 |
| Dark ruled lines | 0.5% | 88.0% | 0.00 | 0.89 | 14.61 | 2.05 |

| Strong setting (0.85) | Width before | Width now |
|---|---|---|
| Blue pen in shadow | 1.61 | 1.12 |
| Fine 2 px pen | 2.36 | 1.28 |
| Pencil | 1.43 | 1.15 |
| Dark paper | 1.61 | 1.12 |

![Signatures before and after](image-quality/sig.webp)

Rows 1 and 3 use the strong setting, rows 2 and 4 the normal one, all at 100%.

At the strongest setting on ruled paper, faint traces of the lines can stay (up to about 1,000 pixels of
1.44 million). At the normal setting it's 115 or fewer.

## Photos and text (website)

SSIM compares each file with an ideal reduction of the original: 1 is identical.

| Picture | Before | After |
|---|---|---|
| Portrait, 413 × 551, 50 KB | 0.9744 | 0.9763 |
| Portrait, 900 × 1200, 400 KB | 0.9438 | 0.9492 |
| 18 MP photo to 50 KB | 1229 × 819, 0.9566 | 1285 × 857, 0.9607 |
| 12 MP photo, only KB limited | 4000 × 3000, 0.9326 | 4032 × 3024, 0.9941 |
| Low-contrast photo, 300 × 400, 20 KB | 0.9932 | 0.9936 |
| Page of text, 60 KB | 493 × 697, 0.7457 | 576 × 815, 0.7607 |
| Page of text, 100 KB | 648 × 916, 0.8043 | 768 × 1086, 0.8207 |
| Page of text, 200 KB | 986 × 1394, 0.9017 | 1156 × 1634, 0.9129 |
| Page of text, 827 × 1170 | 0.9926 | 0.9972 |

![Text before and after](image-quality/text.webp)

Top: a page at 60 KB. Bottom: at 100 KB. Both shown at the page's full size.

![Face before and after, at 3 times](image-quality/face.webp)

The photo gains at a fixed size are small. They show as crisper eyelashes and hair at 100% and 300%.

## Cut-outs (website code)

Drawn heads with loose hair whose exact transparency is known, given the outline the model's stage makes.
Error is along the edge, 0 to 1.

| Background | Dark hair, before → after | Light hair, before → after |
|---|---|---|
| Green wall | 0.536 → 0.214 | 0.558 → 0.558 (left alone) |
| Cream wall, uneven light | 0.559 → 0.245 | 0.577 → 0.378 |
| Wall with a flash shadow | 0.572 → 0.306 | 0.581 → 0.413 |
| Dark wall | 0.568 → 0.568 (left alone) | 0.592 → 0.308 |
| Blurred garden | 0.557 → 0.557 (left alone) | 0.564 → 0.564 (left alone) |

Two real portraits with blurred backgrounds came out identical to before, by design: an earlier version that
tried left a faint haze by the ear, so the step now stops when the wall isn't even. 

FormKit's own sample portrait has a plain wall, and there the gain is easy to see: the jagged edge softens and
the loose curl at the lower left comes back. Shown on blue at 3 times:

![Hair edges before and after](image-quality/hair.webp)

## App tests

The old and new app code, run on the same signature photos by Android's own decoder:

| Photo | Kept before, normal setting | Kept now | Width before, strong setting | Width now |
|---|---|---|---|---|
| Blue pen in shadow | 100.0% | 99.3% | 1.61 | 1.12 |
| Fine 2 px pen | 100.0% | 100.0% | 2.36 | 1.31 |
| Pencil | 32.5% | 98.5% | 1.43 | 1.14 |
| Pale blue ink | 61.1% | 98.8% | 1.49 | 1.15 |
| Dark paper | 99.8% | 98.0% | 1.61 | 1.10 |
| Low contrast | 20.2% | 96.9% | 1.40 | 1.09 |
| Red ruled lines | 0.5% | 95.5% | signature lost | 1.05 |
| Dark ruled lines | 0.5% | 77.5% | signature lost | 0.77 |

On dark ruled lines the whole signature survives, dots and underline included, but its strokes come out about a
quarter thinner.

The app was run on an Android 17 emulator on 30 December 2026: its passport, signature and resize tests pass, and a portrait came out with clean edges round the hair. See [the audit](audit/README.md).

## Decisions kept, with the measurement

- **Shrinking stays in ordinary brightness, not linear light.** Linear light lost 29% of the ink weight of
  small text and 45% of a fine signature at 140 px. On a portrait the two differ by 0.3 levels in 255.
- **One JPEG encode per file.** Each quality tried is encoded from the drawn pixels, never from another JPEG.
- **No new image library.** An earlier test found other JPEG encoders change SSIM by at most 0.002.

## What still can't be done

- A small limit costs detail. 60 KB for a full page leaves the smallest print hard to read, whatever the method.
- JPEG quality moves in steps. Two limits very close together, such as 49 and 50 KB, can have no quality
  between them. FormKit says so and adds nothing to the file to get there.
- Ink that matches both the colour and darkness of a ruled line it touches can't be separated from it.
- Loose hair isn't recovered on busy, blurred or similar-coloured backgrounds, and is partly lost in deep shadow.
- The model itself can still take a background object for part of the person, as it does with the beanie-shaped
  blur behind one test portrait. The app's touch-up brush is the way to fix that; the website has none.
- Website cut-outs are made at up to 2000 px on the long side.
- Photos over 16.8 million pixels are worked on at a reduced size, to fit in memory.
- Android 7 can't convert wide-colour photos.
- No program can say whether a person will find a document readable. FormKit checks that the file opens and
  shows what was drawn, and asks the person to look.
