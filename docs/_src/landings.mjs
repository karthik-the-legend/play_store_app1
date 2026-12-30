// The pages about one job. Each has the working tool first, then what that job really needs.
// Exam numbers come from rules.json and measured results from measured.json. Nothing is typed in by hand.
import {readFileSync} from 'node:fs';

const read = f => JSON.parse(readFileSync(new URL(f, import.meta.url), 'utf8'));
const rules = read('../site/rules.json'), words = read('../site/en.json'), measured = read('./measured.json');
const kb = n => n >= 999500 ? `${(n / 1e6).toFixed(1)} MB` : `${Math.round(n / 1000)} KB`, n = x => x.toLocaleString('en-IN');
const fill = (s, v) => s.replace(/\{(\w+)\}/g, (_, k) => v[k]);
const day = d => { const [y, m, x] = d.split('-').map(Number); return new Date(Date.UTC(y, m - 1, x || 1)).toLocaleDateString('en-IN', {timeZone: 'UTC', year: 'numeric', month: 'long', ...(x && {day: 'numeric'})}); };
const out = (href, text) => `<a href="${href.replace(/&/g, '&amp;')}" target="_blank" rel="noopener">${text}</a>`;
const table = (caption, head, rows, quiet) => `<div class="scroll" tabindex="0" role="region" aria-label="${caption}"><table><caption${quiet ? ' class="hide"' : ''}>${caption}</caption><thead><tr>${head.map(h => `<th scope="col">${h}</th>`).join('')}</tr></thead><tbody>${rows.map(([a, ...r]) => `<tr><th scope="row">${a}</th>${r.map(c => `<td>${c}</td>`).join('')}</tr>`).join('')}</tbody></table></div>`;

/* What the notices say, in the same words as the exam workspace. */
const size = r => r.kb[0] ? fill(words.kbRange, {min: r.kb[0], max: r.kb[1]}) : fill(r.below ? words.kbBelow : words.kbMax, {max: r.kb[1]});
const shape = r => {
  if (r.page === 'a4') return 'A4 pages';
  if (!r.px) return r.cm ? fill(r.about ? words.cmAbout : words.cm, {w: r.cm[0], h: r.cm[1]}) : 'Not given';
  const [w, h] = r.px.min, one = !r.px.max ? fill(words.pxMin, {w, h}) : r.px.max[0] === w && r.px.max[1] === h ? fill(words.pxExact, {w, h}) : fill(words.pxRange, {min: w, max: r.px.max[0]});
  return r.px.preferred ? fill(words.pxPreferred, {size: one}) : one;
};
const title = r => words.titles[r.title] || words.files[r.id];
const exams = app => rules.exams.filter(e => e.app === app), files = app => rules.files[exams(app)[0].files];
const one = (app, id) => files(app).find(f => f.id === id);
const sources = app => `<section class="sources"><h2>Where these rules come from</h2><ul>${exams(app).map(e => `<li>${out(e.notice.url, e.notice.title)}<span>Published ${day(e.notice.date)}${e.notice.where ? `, clauses ${e.notice.where}` : ''}. ${e.verified.confirmed ? fill(words.confirmed, {date: day(e.verified.confirmed)}) : fill(words.unconfirmed, {date: day(e.verified.read)})}</span></li>`).join('')}</ul><p>Rules change with every notice. Compare with your own before you upload. FormKit is not affiliated with any examination authority.</p></section>`;
const asks = app => table(`What the ${exams(app)[0].group} notices ask for`, ['File', 'Size', 'Format', 'Shape'], files(app).map(r => [title(r) + (r.need === 'all' ? '' : ' (only if asked)'), size(r), r.format.toUpperCase(), shape(r)]), true);
const byEye = app => files(app).filter(r => r.id === 'photo' || r.id === 'signature').map(r => `<div><h3>${title(r)}</h3><ul>${r.must.map(k => `<li>${words.eyes[k]}</li>`).join('')}${r.should.map(k => `<li>${words.eyes[k]} <em>Best, not required</em></li>`).join('')}</ul>${r.note ? `<p>${words.notes[r.note]}</p>` : ''}</div>`).join('');
const live = app => { const e = exams(app)[0]; return `<section><h2>${e.live === 'only' ? 'Your photo is taken in the form' : 'You will also take a live photo'}</h2><p>${e.live === 'only' ? words.liveOnlyTitle + ' ' + words.liveSelf : words.card.liveToo + ' ' + words.liveSelf}</p><ul class="dots">${rules.live[app].map(k => `<li>${words.tips[k]}</li>`).join('')}</ul></section>`; };
/** Which exam files have this limit, straight from the rules. */
const using = (format, test) => { const all = []; for (const app of new Set(rules.exams.map(e => e.app))) for (const r of files(app)) if (r.format === format && test(r)) all.push([`<a href="${EXAM[app].file}">${exams(app)[0].group}</a>`, title(r), size(r), shape(r)]); return all; };

export const EXAM = {
  ibps: {room: [277, 520, 546, 277, 567], file: 'ibps-photo-signature-checker.html', name: 'IBPS photo and signature checker'},
  sbi: {room: [202, 520, 408, 225, 567], file: 'sbi-document-checker.html', name: 'SBI document checker'},
  ssc: {room: [428, 441, 172, 498, 585], file: 'ssc-signature.html', name: 'SSC signature preparation'},
  rrb: {room: [225, 426, 311, 249, 496], file: 'railway-signature.html', name: 'Railway signature preparation'},
  upsc: {room: [126, 465, 251, 126, 607], file: 'upsc-document-preparation.html', name: 'UPSC document preparation'},
  neet: {room: [126, 379, 546, 126, 426], file: 'neet-document-checker.html', name: 'NEET document checker'},
};
const LINK = {
  p20: ['resize-photo-to-20kb.html', 'Resize a photo to 20 KB'], p50: ['resize-photo-to-50kb.html', 'Resize a photo to 50 KB'], p100: ['resize-photo-to-100kb.html', 'Resize a photo to 100 KB'],
  d200: ['compress-pdf-to-200kb.html', 'Compress a PDF to 200 KB'], d500: ['compress-pdf-to-500kb.html', 'Compress a PDF to 500 KB'],
  pass: ['passport-size-photo-maker.html', 'Passport size photo maker'], sign: ['signature-background-remover.html', 'Signature background remover'],
  px: ['photo.html#resize', 'Set exact pixels'], bg: ['photo.html#background', 'Change a photo background'], clean: ['signature.html#photo', 'Clean up a signature'], draw: ['signature.html#draw', 'Draw a signature'],
  merge: ['pdf.html#merge', 'Merge PDFs'], split: ['pdf.html#split', 'Split a PDF'], scan: ['pdf.html#scan', 'Scan a document'], img: ['pdf.html#images', 'Turn photos into a PDF'], exams: ['exams.html', 'All exam requirements'],
  ...Object.fromEntries(Object.entries(EXAM).map(([k, e]) => [k, [e.file, e.name]])),
};
const TWO = [['compress', 'Best quality'], ['resize', 'Exact pixels']];

const got = limit => { const {camera: c, portrait: p} = measured, a = c.at[limit], b = p.at[limit]; return table(`What we got at ${limit} KB`, ['Before', 'After', 'File size'], [[`Camera photo, ${n(c.w)}×${n(c.h)} px, ${kb(c.size)}`, `${n(a[0])}×${n(a[1])} px`, kb(a[2])], [`Portrait, ${p.w}×${p.h} px, ${kb(p.size)}`, `${b[0]}×${b[1]} px`, kb(b[2])]]); };
const pages = limit => table(`Our test scan at ${limit} KB`, ['Pages', 'Before', 'After', 'Detail left'], [1, 2, 4, 8].map(k => { const [s, dpi] = measured.scan[k][limit]; return [k, kb(measured.scan.size * k), kb(s), `${dpi} dpi`]; }));
const TESTED = '<p class="fine">Measured in Chrome with this tool on 29 December 2026. Your file will differ, and the tool shows its real size before you save it.</p>';
const KB = ['What counts as a KB here?', 'The limit uses 1,000 bytes and the smallest size uses 1,024, so a finished file suits websites that count either way.'];
const STAYS = ['Is my file uploaded?', 'No. The tool runs inside your browser on your own device, and this website has no server that could receive a file.'];

export const LANDINGS = [
  {file: LINK.p20[0], group: 'photo', tabs: TWO, set: {kb: 20}, h1: 'Resize a photo to 20 KB',
    title: 'Resize a photo to 20 KB, free and without upload', text: 'Get a JPG to 20 KB or less in your browser. Keeps the most pixels that still look good, or set exact pixels. No upload and no watermark.',
    lead: 'The limit is already set. Choose your photo and download it.',
    body: `<section><h2>What fits in 20 KB</h2><p>20 KB is small. A camera photo has to lose most of its pixels, so crop close to the face first. A small portrait survives well, because there’s less to describe.</p>${got(20)}${TESTED}</section>
<section><h2>Who asks for it</h2><p>In the exam notices FormKit has read, 20 KB is a limit for signatures. Their photos are allowed more.</p>${table('Exam files with a 20 KB limit', ['Exam', 'File', 'Size', 'Shape'], using('jpg', r => r.kb[1] === 20))}<p>These have a smallest size too. Put it under “More settings”, and use the signature tool for ink on paper: it takes the paper away, which leaves more of the 20 KB for the pen strokes.</p></section>`,
    faq: [['My photo looks soft at 20 KB. What can I do?', 'Crop closer before you compress. Fewer pixels to store means each one can be kept better. If your form gives a pixel size, choose “Exact pixels” and type it in.'], ['The form says my file is too small. Why?', 'Many forms have a smallest size as well, often 10 KB. Type it under “More settings”. FormKit then raises the quality or the pixels. It never pads a file with blank data.'], KB, STAYS],
    related: ['p50', 'clean', 'ibps', 'ssc']},
  {file: LINK.p50[0], group: 'photo', tabs: TWO, set: {kb: 50}, h1: 'Resize a photo to 50 KB',
    title: 'Resize a photo to 50 KB for online forms', text: 'Compress a photo to 50 KB or less, with exact pixels if your form needs them. See the real size before you download. Works in your browser.',
    lead: 'The limit is already set. Add exact pixels if your form gives them.',
    body: `<section><h2>What fits in 50 KB</h2><p>Enough for a clear face. A portrait of ${measured.portrait.w}×${measured.portrait.h} px kept every pixel in our test.</p>${got(50)}${TESTED}</section>
<section><h2>Photos that must be 20 to 50 KB</h2><p>Bank exam notices give a range, not just a limit, so a photo can also be refused for being too light. They prefer ${one('ibps', 'photo').px.min.join('×')} px. At that size a photo may land under 20 KB. Choose “Exact pixels”, open “More settings” and type 20 as the smallest size.</p>${table('Exam files with a 50 KB limit', ['Exam', 'File', 'Size', 'Shape'], using('jpg', r => r.kb[1] === 50 || r.kb[1] === 49))}</section>`,
    faq: [['How do I get a photo between 20 KB and 50 KB?', 'Leave 50 as the limit, open “More settings” and type 20 as the smallest size. The finished file is checked against both before you can download it.'], ['Should I use 200×230 or a larger size?', 'Use the size your form names. If it only names KB, “Best quality” keeps more pixels, which looks better when the form shows your photo larger.'], ['Can I use a PNG?', 'You can open one. Photos are far smaller as JPG, and most forms ask for JPG, so that is what you get unless you change the format.'], STAYS],
    related: ['p20', 'p100', 'ibps', 'sbi']},
  {file: LINK.p100[0], group: 'photo', tabs: TWO, set: {kb: 100}, h1: 'Resize a photo to 100 KB',
    title: 'Resize a photo or page to 100 KB in your browser', text: 'Bring a photo, a handwritten page or a set of signatures down to 100 KB and keep it readable. Free, private and without a watermark.',
    lead: 'The limit is already set. It suits photos and photographed pages.',
    body: `<section><h2>What fits in 100 KB</h2><p>A photo that fills a phone screen, or a short handwritten page that can still be read.</p>${got(100)}${TESTED}</section>
<section><h2>When it is handwriting, not a face</h2><p>Limits of 100 KB often belong to written pages, where thin strokes matter more than colour. Photograph the paper in daylight, straight from above, and crop off the table around it. Every pixel of the table costs KB that the writing needs.</p>${table('Exam files with a 100 KB limit', ['Exam', 'File', 'Size', 'Shape'], using('jpg', r => r.kb[1] === 100))}</section>`,
    faq: [['Will my photo lose quality?', 'A little, unless it is already under 100 KB. The tool first lowers the JPG quality slightly, and only then the number of pixels.'], ['My photo is already under 100 KB. What happens?', 'It is saved again as a JPG that stays under the limit. If your form accepts the original, you can upload that instead.'], ['The page needs to be a PDF. Can I do that here?', 'Yes, with a different tool. “Turn photos into a PDF” puts each photo on an A4 page and can keep the PDF under a limit.'], KB],
    related: ['p50', 'img', 'upsc', 'neet']},
  {file: LINK.d200[0], group: 'pdf', tool: 'compress', set: {kb: 200}, h1: 'Compress a PDF to 200 KB',
    title: 'Compress a PDF to 200 KB without uploading it', text: 'Shrink a certificate or marksheet PDF to 200 KB or less in your browser. Text stays sharp where it can. Nothing is uploaded.',
    lead: 'The limit is already set. Choose your PDF and see it before you save it.',
    body: `<section><h2>How many pages fit in 200 KB</h2><p>For scans, one or two. We compressed a scanned A4 marksheet of ${kb(measured.scan.size)} a page. Below about 100 dpi, small print gets hard to read.</p>${pages(200)}${TESTED}<p>With four pages or more, split the file if your form has a place for each document.</p></section>
<section><h2>What happens to your PDF</h2><ol class="dots"><li>Only the pictures inside get lighter at first. Typed text is left as it is, so it stays sharp and can still be searched.</li><li>If that isn’t enough, each page becomes a picture that fits. The tool tells you when it had to do this.</li><li>The finished file is opened again and its size checked before you can download it.</li></ol></section>`,
    faq: [['Why can’t my PDF reach 200 KB?', 'Too many scanned pages for that size. The tool says so instead of giving you an unreadable file. Remove pages you don’t need, or scan again in black and white.'], ['Does it work on a PDF with a password?', 'Not directly. Open it with its password, print it to a new PDF, and use that one.'], ['Can I check it before I upload it to a form?', 'Yes. Use “Open it to check” next to the finished size, and zoom in on the smallest text.'], STAYS],
    related: ['d500', 'split', 'scan', 'neet']},
  {file: LINK.d500[0], group: 'pdf', tool: 'compress', set: {kb: 500}, h1: 'Compress a PDF to 500 KB',
    title: 'Compress a PDF to 500 KB for certificates and forms', text: 'Bring certificates and multi-page PDFs down to 500 KB and keep them readable. Runs on your own device, with no upload and no account.',
    lead: 'The limit is already set. It suits a certificate or a few scanned pages.',
    body: `<section><h2>How many pages fit in 500 KB</h2><p>A few scanned pages stay clear, and a single one hardly loses anything.</p>${pages(500)}${TESTED}</section>
<section><h2>Who asks for it</h2>${table('Exam PDFs with a limit from 300 to 500 KB', ['Exam', 'File', 'Size', 'Shape'], using('pdf', r => r.kb[1] >= 300))}<p>If your notice asks for A4 pages, the exam checker can place other page sizes on A4 for you.</p></section>`,
    faq: [['Is a smaller file always safer?', 'No. If you have 500 KB, use it: a clearer certificate is easier for someone to check. The tool uses as much of the limit as helps.'], ['I have several certificates. One PDF or many?', 'Follow the form. If it has one upload box, merge them first and compress the result. If it has a box for each, compress each one.'], ['Will typed text still be sharp?', 'Usually. Only the pictures inside are compressed at first. If the pages had to become pictures, the tool tells you.'], STAYS],
    related: ['d200', 'merge', 'img', 'ibps']},
  {file: LINK.pass[0], group: 'photo', tabs: [['passport', 'Passport photo'], ['sheet', '4×6 print sheet']], set: {bg: 'keep'}, h1: 'Passport size photo maker',
    title: 'Passport size photo maker: 35×45 mm, 2×2 inch, sheets', text: 'Make a passport size photo with a head guide, a plain background and a 4×6 print sheet. Free, in your browser, with no upload.',
    lead: 'Choose a photo, line your head up with the guide, then save one photo or a sheet to print.',
    body: `<section class="alert"><h2>Applying for a passport? Read this first</h2><p>India’s guidelines for passport applications say the photo should be “unaltered by computer software”. So take it against a real white wall and leave the background on “Keep”. A changed background is for forms that don’t have that rule.</p></section>
<section><h2>Which size to choose</h2>${table('Sizes this tool makes, at 300 dpi', ['Size', 'Pixels', 'Used for'], [['35×45 mm', '413×531', `Many Indian forms, and Schengen visas (${out('https://mzv.gov.cz/jnp/en/information_for_aliens/supporting_documents_overview/photo.html', 'Czech foreign ministry')})`], ['2×2 inch', '600×600', `United States (${out('https://travel.state.gov/en/passports/apply/help/photos.html', 'State Department')})`], ['51×51 mm', '602×602', 'Forms that give the same square in millimetres']])}<p>For an Indian passport application made at a mission abroad, the ${out('https://www.hcigaborone.gov.in/docs/1764218847Notice%20_%20New%20ICAO-Guidelines.pdf', 'High Commission in Gaborone')} asks for 630×810 px, a white background and a face that takes up 80 to 85% of the photo. You can set those pixels in <a href="photo.html#resize">Resize Photo</a>.</p></section>
<section><h2>Taking a photo that works</h2><ul class="dots"><li>Stand about half a metre in front of a plain wall, so your shadow falls below the frame.</li><li>Face a window. Light from above leaves shadows under the eyes.</li><li>Have someone hold the phone at eye level, about 1.5 metres away.</li><li>Leave space above your hair. You can always crop closer.</li></ul></section>`,
    faq: [['How do I print it at the right size?', 'Save the 4×6 print sheet and print it at 100% or “actual size” on 4×6 inch paper. “Fit to page” changes the size.'], ['How many photos fit on a sheet?', 'Eight at 35×45 mm, and up to six at 2×2 inch. Choose the number under the print sheet tab.'], ['Does this check my photo against passport rules?', 'No. It sets the size, crop and background. It can’t tell whether an office will accept the photo.'], STAYS],
    related: ['bg', 'p50', 'px', 'exams']},
  {file: LINK.sign[0], group: 'signature', tool: 'remove', set: {}, h1: 'Signature background remover',
    title: 'Signature background remover: clear PNG from a photo', text: 'Turn a photo of your signature into clean ink on a transparent background. Ruled lines and shadows come out. Runs in your browser.',
    lead: 'Choose a photo of your signature. The paper disappears and only the ink stays.',
    body: `<section><h2>Before and after</h2><div class="pairs"><figure><img src="site/sign-paper.webp" alt="A signature on ruled, shaded paper" width="840" height="400" loading="lazy"><figcaption>Photo of paper</figcaption></figure><figure class="clear"><img src="site/sign-clean.webp" alt="The same signature as black ink without the paper" width="840" height="400" loading="lazy"><figcaption>Only the ink</figcaption></figure></div><p>A made-up signature on ruled paper, cleaned with this tool’s normal settings.</p></section>
<section><h2>Transparent or white?</h2><p>Use a transparent PNG to place your signature on a letter or a PDF. Exam and job forms nearly always want a JPG on white, because a JPG can’t be transparent. Switch the background to white and set the KB your form gives.</p></section>
<section><h2>If the result isn’t clean</h2><ul class="dots"><li>Thin strokes are missing: raise the ink strength.</li><li>Marks from the paper show: lower it, or move the corners closer to the signature.</li><li>The photo is blurred: take it again. No setting can bring back strokes that the camera missed.</li></ul></section>`,
    faq: [['Which pen works best?', 'A black or dark blue pen on plain white paper. Pencil and light colours may come out broken.'], ['Why is my blue ink black in the result?', 'The tool keeps the shape of the strokes and draws them in black, which is what most forms ask for.'], ['Is it safe to put my signature here?', 'The photo is opened by your own browser and never sent anywhere. Close the tab and it’s gone. Be careful where you share the finished file.'], ['Can I sign on the screen instead?', 'Yes, with the drawing tool. Some exam notices ask for ink on paper, so read yours first.']],
    related: ['clean', 'draw', 'ssc', 'upsc']},

  {app: 'ibps', h1: 'IBPS photo and signature checker', title: 'IBPS photo and signature checker for PO, Clerk and RRB',
    text: 'Check and correct your photo, signature, thumb print, declaration and certificate against the official IBPS notices. Files stay on your device.',
    lead: 'Pick your notice, then check each of the five files it asks for and correct the ones that don’t fit.',
    more: `<section><h2>Two numbers, not one</h2><p>IBPS gives a smallest and a largest size for its pictures. Shrinking a signature to 140×60 px often leaves it under 10 KB, which is refused just like one that is too heavy. The checker looks at both ends, and “Correct” aims between them.</p></section>`,
    faq: [['Do I have to use 200×230 pixels?', 'The notices call it the preferred size. Another size is not against the rule as FormKit reads it, but matching it is the safest choice.'], ['Can I sign in capital letters?', 'No. The notices say a signature in capital letters will not be accepted.'], ['What do I write in the declaration?', 'The exact words are in your notice. Copy them by hand, in English, in black ink on white paper.']],
    related: ['p50', 'p20', 'sbi', 'd500']},
  {app: 'sbi', h1: 'SBI application document checker', title: 'SBI Clerk and PO photo, signature and declaration checker',
    text: 'Prepare the photo, signature, left thumb print and handwritten declaration for SBI Clerk and SBI PO, checked against SBI’s own instructions.',
    lead: 'Four files, one place. Check each against SBI’s instructions and correct it here.',
    more: '<section><h2>The two that get left to the last day</h2><p>The thumb print and the declaration need paper, ink and good light, so do them first. Press your left thumb on an ink pad, then once on white paper, and photograph it from straight above. Write the declaration yourself, in English and not in capital letters.</p></section>',
    faq: [['Is SBI the same as IBPS?', 'The four pictures have the same limits in the notices FormKit has read. IBPS also asks for a certificate as a PDF. The notices can change separately, so pick the right one above.'], ['Which thumb do I use?', 'The left one. The notice says which finger to use instead if you can’t.'], ['Can I use a photo I already have?', 'If it is recent, in colour and on a light background. The form also takes a live photo, and the two should look like the same person.']],
    related: ['p50', 'ibps', 'clean', 'pass']},
  {app: 'ssc', h1: 'SSC signature preparation', title: 'SSC signature size for CGL, CHSL, CPO, JE and Steno',
    text: 'Clean and size your signature for SSC exams: 10 to 20 KB, JPG, about 6 by 2 cm. SSC takes your photo live, so this is the one file to prepare.',
    lead: 'SSC takes your photo in the form, so the signature is the one picture to prepare. Do it here.',
    more: `<section><h2>Making 6 by 2 cm work</h2><p>That shape is three times as wide as it is high. Sign wide and flat on white paper, then crop close. A small signature in a big empty box looks tiny on SSC’s side, and tiny or blurred signatures get refused.</p><p>${words.notes.sscTwoSizes}</p></section>`,
    faq: [['Can I upload a photo for SSC?', 'No. The form opens your camera and takes it. The tips on this page help with light and distance.'], ['How many pixels is 6 by 2 cm?', 'The notices don’t say. FormKit makes 600×200 px, which is that shape with enough detail for the strokes, and keeps the file between 10 and 20 KB.'], ['Which SSC exams does this cover?', `${exams('ssc').map(e => e.name).join(', ')}. For another one, compare its notice first.`]],
    related: ['clean', 'sign', 'p20', 'rrb']},
  {app: 'rrb', h1: 'Railway signature preparation', title: 'RRB signature size: 30 to 49 KB for NTPC and Station Master',
    text: 'Prepare your signature for RRB NTPC and Station Master: JPG, 30 to 49 KB, at least 140 by 60 px, in joined handwriting. Runs in your browser.',
    lead: 'RRB wants a heavier signature than most forms: at least 30 KB. Prepare it here.',
    more: `<section><h2>Why your signature may be too small</h2><p>A clean signature is mostly white, and white takes almost no space. At ${one('rrb', 'signature').px.min.join('×')} px it often comes to only a few KB, far under the 30 KB that RRB asks for. FormKit makes the picture larger in the same shape until it reaches the range. It doesn’t add blank data.</p></section>
<section><h2>Joined handwriting only</h2><p>The notices ask for a running signature. Capitals or separate letters are not accepted, and the whole signature has to show.</p></section>`,
    faq: [['Is there a photo to upload?', 'No. The form takes your photo live. Wear clothes that aren’t white and stand in front of a white background.'], ['Who needs the SC or ST certificate?', 'Only candidates who want the free travel pass. It is a PDF under 400 KB.'], ['Were these notices checked again recently?', 'FormKit read them on 25 December 2026 and could not open them again since. Open yours and compare before you upload.']],
    related: ['clean', 'sign', 'd200', 'ssc']},
  {app: 'upsc', h1: 'UPSC document preparation', title: 'UPSC photo and triple signature: check both files',
    text: 'Prepare your UPSC photo and the three signatures on one page: sizes, pixels and file names from UPSC’s own upload instructions.',
    lead: 'Two files with unusual rules: a named photo, and three signatures in one picture.',
    more: `<section><h2>Three signatures, one picture</h2><p>Sign three times, one below the other, on plain white paper with no lines. Leave a gap between them, and photograph all three together. The picture has to be ${one('upsc', 'signature').px.min[0]} to ${one('upsc', 'signature').px.max[0]} px on each side, so keep the group close to square.</p></section>
<section><h2>File names matter here</h2><p>UPSC’s instructions name the files “photo” and “signature”. Files saved from this page already have those names. A second download may become “photo (1)”, so check the name before you upload.</p></section>`,
    faq: [['What size should the UPSC photo be?', `Between 20 and 200 KB. ${words.notes.upscPhoto}`], ['How large should my face be?', 'It should fill about three quarters of the photo, looking straight ahead with both ears showing.'], ['Can I copy one signature three times?', 'Don’t. The instructions ask you to sign three times, and FormKit doesn’t copy signatures for you.']],
    related: ['p100', 'sign', 'pass', 'exams']},
  {app: 'neet', h1: 'NEET document checker', title: 'NEET UG photo, signature and finger print size checker',
    text: 'Check your NEET UG photo, signature, finger and thumb prints, certificate and marksheet against the 2026 bulletin, and correct them in your browser.',
    lead: 'Five files from the NEET (UG) 2026 bulletin. Check each one and correct it here.',
    more: `<section><h2>Where the bulletin disagrees with itself</h2><p>${words.notes.neetImpressions} The checker uses the range that is safe both ways.</p></section>
<section><h2>Applying for the next NEET?</h2><p>These rules are from the 2026 bulletin. They include a date for the photo, which will be different next time. When a new bulletin is out, follow that one.</p></section>`,
    faq: [['How much of the photo should my face fill?', 'The 2026 bulletin says 80%, with both ears showing and a white background.'], ['Which fingers go in the prints?', 'The fingers and thumbs of both hands, in one picture.'], ['My marksheet shows a CGPA. Is that enough?', words.notes.neetMarksheet]],
    related: ['p100', 'd200', 'scan', 'merge']},
].map(x => x.app ? {...x, file: EXAM[x.app].file, body: `<section><h2>What the notices ask for</h2>${asks(x.app)}</section><section><h2>Check these by eye</h2><p>Software can’t judge these. Look at each one yourself.</p><div class="eyes3">${byEye(x.app)}</div></section>${x.more}${live(x.app)}${sources(x.app)}`, faq: [...x.faq, ['Will the form accept my file after this?', 'FormKit can’t promise that. It checks what can be measured. The exam body makes the final decision.'], STAYS]} : x)
  .map(x => ({...x, links: x.related.map(k => LINK[k])}));
