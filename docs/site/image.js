// Opening, resizing and saving pictures. The size search follows the app's SizeTargeter.
import {inspect} from './check.js';
import {Notice, t} from './ui.js';

export const TYPES = {jpg: 'image/jpeg', png: 'image/png', webp: 'image/webp'};
export const canvas = (w, h) => Object.assign(document.createElement('canvas'), {width: Math.max(1, Math.round(w)), height: Math.max(1, Math.round(h))});
const CAP_EDGE = 4096, CAP_PIXELS = 12e6;

/** The picture upright, on a canvas small enough for a phone. w and h are the file's own size. */
export async function open(file, cap = CAP_EDGE) {
  if (!file.size) throw new Notice(t('That file is empty. Choose another one.'));
  const info = await inspect(file);
  if (info.type === 'pdf') throw new Notice(t('That’s a PDF. Use the PDF tools for it.'));
  let picture;
  try { picture = await createImageBitmap(file, {imageOrientation: 'from-image'}); }
  catch {
    throw new Notice(info.type === 'heic'
      ? t('This browser can’t open HEIC photos. On an iPhone, share the photo as JPG, or take a screenshot of it.')
      : t('That file isn’t a picture this browser can open. Try a JPG or PNG.'));
  }
  const {width: w, height: h} = picture;
  const scale = Math.min(1, cap / Math.max(w, h), Math.sqrt(CAP_PIXELS / (w * h)));
  const c = scaled(picture, 0, 0, w, h, canvas(w * scale, h * scale));
  picture.close?.();
  return {canvas: c, w, h, size: file.size, name: file.name || 'photo', type: info.type};
}

/** Draws part of a picture into all of `to`, halving first so a big reduction stays sharp. */
export function scaled(from, sx, sy, sw, sh, to) {
  const w = to.width, h = to.height;
  let src = from;
  while (sw > w * 2.2 && sh > h * 2.2) {
    const half = canvas(sw / 2, sh / 2), g = half.getContext('2d');
    g.imageSmoothingQuality = 'high';
    g.drawImage(src, sx, sy, sw, sh, 0, 0, half.width, half.height);
    [src, sx, sy, sw, sh] = [half, 0, 0, half.width, half.height];
  }
  const g = to.getContext('2d');
  g.imageSmoothingQuality = 'high';
  g.drawImage(src, sx, sy, sw, sh, 0, 0, w, h);
  return to;
}

export const toBlob = (c, type, q) => new Promise((ok, no) => c.toBlob(b => b && b.type === type ? ok(b) : no(new Notice(t('This browser can’t save that format. Choose JPG.'))), type, q));

/**
 * The best-looking file at or under `max` bytes and at or over `min`. draw(w, h) gives a canvas.
 * `exact` keeps the pixels; otherwise a tight limit shrinks the picture rather than wreck its quality.
 */
export async function fit(draw, w, h, {format = 'jpg', max = Infinity, min = 0, exact = true, stop = () => false} = {}) {
  const type = TYPES[format], lossless = format === 'png';
  if (min > max) throw new Notice(t('The smallest size must be below the limit.'));
  let scale = 1, smallest = Infinity;
  for (let round = 0; round < 14; round++) {
    const cw = Math.max(1, Math.round(w * scale)), ch = Math.max(1, Math.round(h * scale)), c = await draw(cw, ch);
    const last = exact || Math.min(cw, ch) <= 100, floor = last ? .02 : .5;
    const done = (blob, q) => ({blob, w: cw, h: ch, q});
    let best = null;
    const top = await toBlob(c, type, .95);
    if (stop()) return null;
    if (top.size <= max) best = done(top, .95);
    else if (!lossless) {
      const bottom = await toBlob(c, type, floor);
      smallest = Math.min(smallest, bottom.size);
      if (bottom.size <= max) {
        best = done(bottom, floor);
        for (let lo = floor, hi = .95, i = 0; i < 7 && best.blob.size < max * .97; i++) {
          const q = (lo + hi) / 2, b = await toBlob(c, type, q);
          if (stop()) return null;
          if (b.size <= max) { best = done(b, q); lo = q; } else hi = q;
        }
      }
    } else smallest = Math.min(smallest, top.size);
    if (best) {
      if (best.blob.size < min) best.blob = await grow(best.blob, c, type, min, max);
      return best;
    }
    if (last) throw new Notice(lossless
      ? t('PNG can’t get under that limit at this size. Choose JPG, or make the picture smaller.')
      : t('That limit is too small for this picture. The smallest it can go is about {size}.', {size: Math.ceil(smallest / 1000) + ' KB'}));
    scale *= Math.min(.9, Math.max(.3, Math.sqrt(max * .9 / smallest)));
    scale = Math.max(scale, 100 / Math.min(w, h));
  }
  throw new Notice(t('That limit is too small for this picture. The smallest it can go is about {size}.', {size: Math.ceil(smallest / 1000) + ' KB'}));
}

async function grow(blob, c, type, min, max) {
  if (type !== TYPES.jpg) throw new Notice(t('Choose JPG to reach a smallest size.'));
  const finest = await toBlob(c, type, 1);
  if (finest.size >= min && finest.size <= max) return finest;
  return padded(finest.size <= max ? finest : blob, min);
}

/** Tiny pictures can't reach a form's minimum, so the shortfall goes in a JPEG comment, which every reader skips. */
export async function padded(blob, min) {
  const data = new Uint8Array(await blob.arrayBuffer());
  let missing = min - data.length;
  if (missing <= 0) return blob;
  const at = data[2] === 0xFF && data[3] === 0xE0 ? 4 + (data[4] << 8 | data[5]) : 2, parts = [data.slice(0, at)];
  while (missing > 0) {
    const pay = Math.min(65533, Math.max(0, missing - 4)), block = new Uint8Array(pay + 4).fill(32);
    block.set([0xFF, 0xFE, (pay + 2) >> 8, (pay + 2) & 255]);
    parts.push(block); missing -= pay + 4;
  }
  return new Blob([...parts, data.slice(at)], {type: blob.type});
}

/** Records the print size in the JPEG header, so a 35×45 mm photo prints at 35×45 mm. */
export async function withDpi(blob, dpi) {
  const d = new Uint8Array(await blob.arrayBuffer());
  if (d[2] !== 0xFF || d[3] !== 0xE0 || d[6] !== 0x4A) return blob;
  d.set([1, dpi >> 8, dpi & 255, dpi >> 8, dpi & 255], 13);
  return new Blob([d], {type: blob.type});
}

/** How passport photos tile on a 4×6 inch sheet at 300 dpi: with gaps when they fit, else edge to edge. */
export function sheet(w, h, count) {
  const grid = (sw, sh, m, g) => [Math.max(0, Math.floor((sw - 2 * m + g) / (w + g))), Math.max(0, Math.floor((sh - 2 * m + g) / (h + g)))];
  const options = [[30, 24], [0, 0]].flatMap(([m, g]) => [[1200, 1800], [1800, 1200]].map(([sw, sh]) => { const [c, r] = grid(sw, sh, m, g); return {sw, sh, g, c, room: c * r}; }));
  const most = Math.max(...options.map(o => o.room));
  if (!count) return {most};
  const empty = o => { const c = Math.min(o.c, count); return c * Math.ceil(count / c) - count; };
  const roomy = options.slice(0, 2).filter(o => o.room >= count), tight = options.slice(2).filter(o => o.room >= count);
  const o = (roomy.length ? roomy : tight).sort((a, b) => empty(a) - empty(b))[0];
  if (!o) return {most};
  const c = Math.min(o.c, count), r = Math.ceil(count / c);
  const x0 = Math.floor((o.sw - c * w - (c - 1) * o.g) / 2), y0 = Math.floor((o.sh - r * h - (r - 1) * o.g) / 2);
  return {most, w: o.sw, h: o.sh, slots: Array.from({length: count}, (_, i) => [x0 + i % c * (w + o.g), y0 + Math.floor(i / c) * (h + o.g)])};
}
