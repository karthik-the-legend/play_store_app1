# FormKit website: creative direction pass

30 December 2026. The website is not published. Everything here was tested in Chrome on a Windows computer, with phone sizes emulated. No real phone was used.

![Exam, photo and home pages at phone, tablet and desktop widths, light and dark](screens.webp)

## What changed

- **The homepage is a working tool.** The first screen resizes a sample photo to the limit you pick, shows before and after, and takes your own photo.
- **Six more parts run for real**: signature cleanup, PDF compression, passport photo, PDF merge, exam file check, and a live count of what the page has requested.
- **13 pages for single jobs.** Each opens with its tool ready, then explains, shows measured results or the notice's rules, answers questions, and links its sources.
- **On exam pages, the file comes first on a phone**, and the panel names the notice its numbers come from.

![The whole homepage on a phone](homepage-phone.webp)

## Pages

| Page | Tool it opens with |
|---|---|
| resize-photo-to-20kb, 50kb, 100kb | Photo tool, limit set |
| compress-pdf-to-200kb, 500kb | Compress PDF, limit set |
| passport-size-photo-maker | Passport photo and print sheet |
| signature-background-remover | Signature tool, clear background |
| ibps-photo-signature-checker | IBPS Clerk, PO, RRB |
| sbi-document-checker | SBI Clerk, PO |
| ssc-signature | SSC CGL, CHSL, CPO, JE, Steno |
| railway-signature | RRB NTPC, Station Master |
| upsc-document-preparation | UPSC |
| neet-document-checker | NEET UG |

Exam numbers come only from the rules file, each with its notice. The Railway notices could not be confirmed again, and the page says so.

## Tests

| Check | Result |
|---|---|
| The 13 job pages, desktop and phone | each did its job with the right result |
| Homepage demonstrations | all work, with samples and with your own file |
| Older tools | 40 of 40 jobs behave as before |
| Exam workspace | all 14 exams completed; 43 saved files opened by another program and inside the notice's limits |
| Exam workspace behaviour and keyboard | every check passed |
| 20 pages, 7 widths from 320 to 1920 px | nothing overflows |
| Accessibility (axe), light and dark | no real problems. One contrast warning is false: the checker cannot see the sliding highlight behind the word |
| Homepage by keyboard | 70 stops, each with a visible ring |
| Outside requests, files sent | 0 and 0 |
| Homepage with the internet off | the photo tool still works |
| Links, titles, descriptions, main addresses, sitemap | no problems across 20 pages |

Fixed during testing:

- A quick second choice could briefly offer the previous result for download.
- A file that could not be opened left the old result on screen.
- An exam check could show the result of the file chosen before it.
- The privacy box could say "online" after the connection was lost.
- Exam pages jumped while their rules loaded (layout shift 0.288, now 0.001).

## Speed

Lab numbers. Phone: processor slowed 4 times, 1.6 Mbps, 150 ms delay. Each figure is the middle of 3 loads. Old and new homepages were measured in turn, because other programs were keeping this computer busy. Expect better on an idle computer, and check again on real phones after publishing.

| Homepage | Before | Now |
|---|---|---|
| Phone: main content visible (LCP) | 3.0, 3.8, 4.0 s | 2.5, 3.1, 2.6 s |
| Phone: processor blocked while loading | 4.3, 2.9, 4.1 s | 0.6, 0.7, 0.9 s |
| Phone: layout shift (CLS) | 0.000 | 0.000 to 0.021 |
| Desktop: main content visible | 2.5 s | 1.1 s |
| Downloaded | 407 KB | 250 KB |

| Other pages, phone | Main content | Layout shift | Tap response |
|---|---|---|---|
| Photo to 20 KB | 2.6 and 2.9 s | 0.000 | 0.34 and 0.20 s |
| PDF to 200 KB | 3.0 s | 0.000 | 0.06 s |
| IBPS checker | 3.4 s | 0.000 | 0.16 s |
| Signature background | 3.8 s | 0.000 | 0.22 s |

Good Core Web Vitals are 2.5 s, 0.1 and 0.2 s. **Layout shift is met. Main content and tap response are not reliably met** under this load: the homepage tap took between 0.06 and 0.42 s.

The last three pages were measured before the text font was made to load earlier, which helped the 20 KB page.

## Limits

- **English only.** The brief asked for Hindi to be kept, but Hindi was removed earlier at the owner's request. Pages are marked English, with no language links to pages that do not exist.
- **The US passport photo page blocked automatic reading.** It is linked, not quoted.
- **No ranking or acceptance is promised**, and there are no ratings or user counts.
- **After publishing, submit `sitemap.xml` in Google Search Console.** The site sits in a subfolder, so search engines will not find the sitemap through robots.txt.
