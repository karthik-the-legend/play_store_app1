// PDF work: PDF.js draws pages, pdf-lib builds files. Both load the first time a PDF tool needs them.
import {canvas, fit, toBlob, TYPES} from './image.js';
import {here, Notice, t} from './ui.js';

let viewer, builder;
const pdfjs = () => viewer ||= import('./vendor/pdfjs/pdf.min.mjs').then(m => { m.GlobalWorkerOptions.workerSrc = here('vendor/pdfjs/pdf.worker.min.mjs'); return m; });
export const lib = () => builder ||= import('./vendor/pdf-lib.min.js');

/** One opened PDF: its bytes, its page count, and a way to draw a page. */
export async function openPdf(file) {
  if (!file.size) throw new Notice(t('That file is empty. Choose another one.'));
  const bytes = new Uint8Array(await file.arrayBuffer());
  if (!new TextDecoder('latin1').decode(bytes.subarray(0, 1024)).includes('%PDF')) throw new Notice(t('“{name}” isn’t a PDF.', {name: file.name}));
  const {getDocument} = await pdfjs();
  let doc;
  try {
    doc = await getDocument({data: bytes.slice(), standardFontDataUrl: here('vendor/pdfjs/standard_fonts/'), wasmUrl: here('vendor/pdfjs/wasm/'), isEvalSupported: false, enableXfa: false, verbosity: 0}).promise;
  } catch (e) {
    throw new Notice(e.name === 'PasswordException' ? t('“{name}” has a password. Open it with the password, print it to a new PDF, and use that.', {name: file.name}) : t('“{name}” is damaged and can’t be opened.', {name: file.name}));
  }
  return {name: file.name, size: file.size, bytes, pages: doc.numPages, draw: (i, edge) => draw(doc, i, edge), dpi: (i, dpi) => draw(doc, i, 0, dpi / 72), sizeOf: async i => { const v = (await doc.getPage(i + 1)).getViewport({scale: 1}); return [v.width, v.height]; }, close: () => doc.loadingTask.destroy()};
}
async function draw(doc, i, edge, scale) {
  const page = await doc.getPage(i + 1), one = page.getViewport({scale: 1}), s = Math.min(scale || edge / Math.max(one.width, one.height), Math.sqrt(12e6 / (one.width * one.height))), viewport = page.getViewport({scale: s});
  const c = canvas(viewport.width, viewport.height), g = c.getContext('2d');
  g.fillStyle = '#fff'; g.fillRect(0, 0, c.width, c.height);
  await page.render({canvas: c, viewport}).promise;
  page.cleanup();
  return c;
}

async function load(pdf) {
  const {PDFDocument} = await lib();
  try { return await PDFDocument.load(pdf.bytes, {updateMetadata: false}); }
  catch (e) { throw new Notice(/encrypt/i.test(e.message) ? t('“{name}” is locked against changes. Print it to a new PDF, and use that.', {name: pdf.name}) : t('“{name}” is damaged and can’t be opened.', {name: pdf.name})); }
}
const finish = async doc => new Blob([await doc.save({useObjectStreams: true})], {type: 'application/pdf'});

export async function merge(pdfs, step = () => {}) {
  const {PDFDocument} = await lib(), out = await PDFDocument.create();
  for (const [i, pdf] of pdfs.entries()) {
    step(i / pdfs.length);
    const doc = await load(pdf);
    await copy(out, doc, doc.getPageIndices());
  }
  return finish(out);
}

/**
 * Copies `pages` of `doc` to the end of `out`. Links and form fields point at other pages, and copying follows what
 * they point at. Pages left behind are blanked out first, or they would travel along inside the new file. Pages that
 * do come along would be copied a second time, so what points at that second copy is pointed at the page itself.
 */
async function copy(out, doc, pages) {
  const {PDFArray, PDFDict, PDFName, PDFNull, PDFNumber} = await lib(), mark = PDFName.of('FormKitPage'), all = doc.getPages();
  const left = all.filter((_, i) => !pages.includes(i));
  for (const p of left) doc.context.assign(p.ref, PDFNull);
  for (const n of pages) all[n].node.set(mark, PDFNumber.of(n));
  const made = await out.copyPages(doc, pages), home = new Map(pages.map((n, i) => [n, made[i].ref])), spare = new Map();
  for (const p of made) out.addPage(p);
  for (const p of left) doc.context.assign(p.ref, p.node);
  for (const n of pages) all[n].node.delete(mark);
  for (const [ref, o] of out.context.enumerateIndirectObjects()) {
    const n = o instanceof PDFDict && o.get(mark)?.asNumber();
    if (typeof n !== 'number') continue;
    if (ref === home.get(n)) o.delete(mark); else spare.set(ref, home.get(n));
  }
  if (!spare.size) return;
  for (const ref of spare.keys()) out.context.delete(ref);
  const point = o => {
    if (o?.dict instanceof PDFDict) o = o.dict;
    const each = o instanceof PDFDict ? o.entries() : o instanceof PDFArray ? o.asArray().entries() : [];
    for (const [k, v] of [...each]) spare.has(v) ? o.set(k, spare.get(v)) : point(v);
  };
  for (const [, o] of out.context.enumerateIndirectObjects()) point(o);
}
async function pick(doc, pages) {
  const {PDFDocument} = await lib(), out = await PDFDocument.create();
  await copy(out, doc, pages);
  return finish(out);
}
export const keep = async (pdf, pages) => pick(await load(pdf), pages);
/** Puts every page on A4, the way round it already is, whole and centred. Text stays text. */
export async function onA4(pdf) {
  const {PDFDocument} = await lib(), out = await PDFDocument.create(), pages = (await load(pdf)).getPages();
  for (const [i, page] of pages.entries()) {
    const [sw, sh] = await pdf.sizeOf(i), to = sw > sh ? [A4[1], A4[0]] : A4, sheet = out.addPage(to);
    // A page with a turn noted in it is drawn first: an embedded copy would lose the turn.
    if (page.getRotation().angle % 360) {
      const c = await pdf.draw(i, 2000), image = await out.embedJpg(await (await toBlob(c, TYPES.jpg, .9)).arrayBuffer()), k = Math.min(to[0] / c.width, to[1] / c.height);
      sheet.drawImage(image, {x: (to[0] - c.width * k) / 2, y: (to[1] - c.height * k) / 2, width: c.width * k, height: c.height * k});
      continue;
    }
    const copy = await out.embedPage(page), k = Math.min(to[0] / copy.width, to[1] / copy.height);
    sheet.drawPage(copy, {x: (to[0] - copy.width * k) / 2, y: (to[1] - copy.height * k) / 2, xScale: k, yScale: k});
  }
  return finish(out);
}
export async function each(pdf, pages, step = () => {}) {
  const doc = await load(pdf), files = [];
  for (const [i, n] of pages.entries()) {
    step(i / pages.length);
    files.push({n, blob: await pick(doc, [n])});
  }
  return files;
}

const A4 = [595.28, 841.89];
/**
 * Pictures, one to a page. Each picture is {w, h, draw(w, h)}. paper is 'a4' or 'fit'; gap is the margin in points.
 * With a limit, every page gets a share of the bytes that matches how much detail it holds.
 */
export async function fromPictures(pictures, {paper = 'a4', gap = 24, max = Infinity, edge = 2000, step = () => {}} = {}) {
  const {PDFDocument} = await lib(), probe = [];
  if (max < Infinity) for (const [i, p] of pictures.entries()) {
    step(i / pictures.length / 3);
    const s = Math.min(1, 640 / Math.max(p.w, p.h));
    probe.push((await toBlob(await p.draw(Math.round(p.w * s), Math.round(p.h * s)), TYPES.jpg, .6)).size);
  }
  const all = probe.reduce((a, b) => a + b, 0);
  for (let share = .97, tries = 0; tries < 4; tries++, share *= .9) {
    const out = await PDFDocument.create(), room = max * share - 900 - pictures.length * 420;
    for (const [i, p] of pictures.entries()) {
      step((max < Infinity ? 1 / 3 : 0) + i / pictures.length * (max < Infinity ? 2 / 3 : 1));
      const s = Math.min(1, edge / Math.max(p.w, p.h)), budget = max < Infinity ? room * probe[i] / all : Infinity;
      if (budget < 1500) throw new Notice(t('That limit is too small for {n} pages. Try a higher limit or fewer pages.', {n: pictures.length}));
      const {blob} = await fit(p.draw, Math.round(p.w * s), Math.round(p.h * s), {max: budget, exact: false, pick: pictures.length <= 6});
      const image = await out.embedJpg(await blob.arrayBuffer());
      const turn = p.w > p.h, [pw, ph] = p.points || (paper === 'a4' ? turn ? [A4[1], A4[0]] : A4 : [p.w * 72 / 150 + 2 * gap, p.h * 72 / 150 + 2 * gap]);
      const m = p.points ? 0 : gap, k = Math.min((pw - 2 * m) / p.w, (ph - 2 * m) / p.h), page = out.addPage([pw, ph]);
      page.drawImage(image, {x: (pw - p.w * k) / 2, y: (ph - p.h * k) / 2, width: p.w * k, height: p.h * k});
    }
    const file = await finish(out);
    if (file.size <= max) return file;
  }
  throw new Notice(t('That limit is too small for {n} pages. Try a higher limit or fewer pages.', {n: pictures.length}));
}

/** First shrinks only the photos inside, which keeps text sharp and selectable. If that isn't enough, pages become pictures. */
export async function compress(pdf, max, step = () => {}) {
  if (pdf.size <= max) return {blob: new Blob([pdf.bytes], {type: 'application/pdf'}), way: 'same'};
  const {PDFName, PDFNumber, PDFRawStream} = await lib(), name = PDFName.of;
  /** The same PDF with its photos at most `edge` pixels long, saved at quality `q`. */
  const lighter = async (edge, q) => {
    const doc = await load(pdf);
    let photos = 0;
    for (const [ref, o] of doc.context.enumerateIndirectObjects()) {
      if (!(o instanceof PDFRawStream) || o.dict.get(name('Subtype')) !== name('Image')) continue;
      const filter = o.dict.lookup(name('Filter')), space = o.dict.lookup(name('ColorSpace')), only = filter === name('DCTDecode') || (filter?.size?.() === 1 && filter.lookup(0) === name('DCTDecode'));
      if (!only || o.dict.has(name('Decode')) || o.dict.get(name('ImageMask'))?.toString() === 'true' || o.dict.lookup(name('Mask'))?.size) continue;
      const plain = space === name('DeviceRGB') || space === name('DeviceGray') || (space?.lookup?.(0) === name('ICCBased') && [1, 3].includes(space.lookup(1).dict.lookup(name('N'))?.asNumber()));
      if (!plain) continue;
      let picture;
      try { picture = await createImageBitmap(new Blob([o.contents], {type: TYPES.jpg}), {imageOrientation: 'none'}).catch(() => createImageBitmap(new Blob([o.contents], {type: TYPES.jpg}))); } catch { continue; }
      const s = Math.min(1, edge / Math.max(picture.width, picture.height)), c = canvas(picture.width * s, picture.height * s), g = c.getContext('2d');
      g.imageSmoothingQuality = 'high'; g.drawImage(picture, 0, 0, c.width, c.height); picture.close();
      const small = await toBlob(c, TYPES.jpg, q);
      if (small.size >= o.contents.length) continue;
      const dict = o.dict.clone(doc.context);
      dict.set(name('Width'), PDFNumber.of(c.width)); dict.set(name('Height'), PDFNumber.of(c.height));
      dict.set(name('ColorSpace'), name('DeviceRGB')); dict.set(name('BitsPerComponent'), PDFNumber.of(8)); dict.set(name('Filter'), name('DCTDecode')); dict.delete(name('DecodeParms'));
      doc.context.assign(ref, PDFRawStream.of(dict, new Uint8Array(await small.arrayBuffer())));
      photos++;
    }
    return {blob: await finish(doc), photos};
  };
  let best = null, locked = null;
  try {
    const STEPS = [[2000, .8], [1600, .7], [1200, .6], [900, .5]];
    for (const [i, now] of STEPS.entries()) {
      step(i / 8);
      const {blob, photos} = await lighter(...now);
      if (blob.size <= max) {
        best = blob;
        // The step before was too heavy and this one may be lighter than it needs to be, so the space between is tried too.
        for (let k = 0, low = now, high = STEPS[i - 1]; high && k < 3 && best.size < max * .88; k++) {
          step((i + (k + 1) / 4) / 8);
          const mid = [Math.round((low[0] + high[0]) / 2), (low[1] + high[1]) / 2], next = (await lighter(...mid)).blob;
          if (next.size <= max) { if (next.size > best.size) best = next; low = mid; } else high = mid;
        }
        break;
      }
      if (!photos) break;
    }
  } catch (e) { if (!(e instanceof Notice)) console.error(e); locked = e; }
  if (best) return {blob: best, way: 'photos'};
  const pictures = [];
  for (let i = 0; i < pdf.pages; i++) {
    const points = await pdf.sizeOf(i), k = 200 / 72, last = {};
    // Drawing a page is the slow part, so keep the last one while the size search runs.
    pictures.push({w: points[0] * k, h: points[1] * k, points, draw: async (w, h) => {
      if (!last.c || last.c.width < w) last.c = await pdf.draw(i, Math.max(w, h));
      const c = canvas(w, h), g = c.getContext('2d');
      g.imageSmoothingQuality = 'high'; g.drawImage(last.c, 0, 0, w, h);
      return c;
    }});
  }
  const blob = await fromPictures(pictures, {max, step: p => step(.5 + p / 2)});
  return {blob, way: 'pages'};
}
