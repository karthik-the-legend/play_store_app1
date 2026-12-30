// Opening, resizing and saving pictures. The size search follows the app's SizeTargeter.
import {inspect} from './check.js';
import {known, luma, resample, sharpen, ssim} from './pixels.js';
import {Notice, pause, size, t} from './ui.js';

export const TYPES = {jpg: 'image/jpeg', png: 'image/png', webp: 'image/webp'};
export const canvas = (w, h) => Object.assign(document.createElement('canvas'), {width: Math.max(1, Math.round(w)), height: Math.max(1, Math.round(h))});
// 16.7 million pixels is the most an iPhone lets a page hold in one picture. Every phone photo up to 16 MP stays whole.
const CAP_EDGE = 8192, CAP_PIXELS = 16.7e6;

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

/** Draws part of a picture into all of `to`, halving first so a big reduction stays sharp. Quick, so it's for previews. */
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
 * The same, for a file that will be saved: halved while it's at least twice too big, then one Lanczos step, which keeps
 * hair, eyelashes and pen strokes the browser's own scaling smears. A photo that shrank also gets a light sharpening.
 */
export function finest(from, sx, sy, sw, sh, to, photo = false) {
  const w = to.width, h = to.height, shrank = sw / w >= 1.25;
  let src = from, x = Math.min(from.width - 1, Math.max(0, Math.round(sx))), y = Math.min(from.height - 1, Math.max(0, Math.round(sy)));
  let W = Math.max(1, Math.min(from.width, Math.round(sx + sw)) - x), H = Math.max(1, Math.min(from.height, Math.round(sy + sh)) - y);
  while (W >= w * 2 && H >= h * 2) {
    const half = canvas(Math.floor(W / 2), Math.floor(H / 2)), g = half.getContext('2d');
    g.imageSmoothingQuality = 'high';
    g.drawImage(src, x, y, W, H, 0, 0, half.width, half.height);
    [src, x, y, W, H] = [half, 0, 0, half.width, half.height];
  }
  const g = to.getContext('2d');
  if (W === w && H === h && !(photo && shrank)) { g.drawImage(src, x, y, W, H, 0, 0, w, h); return to; }
  const from8 = src.getContext('2d').getImageData(x, y, W, H).data, done = W === w && H === h ? from8 : resample(from8, W, H, w, h);
  if (photo && shrank) sharpen(done, w, h);
  const sheet = canvas(w, h);
  sheet.getContext('2d').putImageData(new ImageData(done, w, h), 0, 0);
  g.drawImage(sheet, 0, 0);  // Drawn, not put, so a see-through picture keeps the white it's placed on.
  return to;
}

const GROWTH = 1.12;
/**
 * The best-looking file at or under `max` bytes and at or over `min`. draw(w, h) gives a canvas.
 * `exact` keeps the pixels; otherwise a tight limit shrinks the picture rather than wreck its quality.
 * When even the best quality is under `min`, the picture is made larger in the same shape, as far as `growTo`
 * ([w, h], or null for "not at all"). Nothing is ever added to a file just to make it heavier.
 * With `pick`, a shrunk picture is also tried larger at lower quality, and the one that looks most like the original wins.
 */
export async function fit(draw, w, h, options = {}) {
  const {format = 'jpg', max = Infinity, min = 0, growTo = null, stop = () => false} = options;
  let out = await attempt(draw, w, h, options);
  if (!out) return null;
  if (options.pick && format === 'jpg' && !options.exact && out.w < w) out = await clearest(draw, w, h, out, max, stop);
  const first = out, largest = growTo ? Math.min(growTo[0] / w, growTo[1] / h) : 1;
  for (let scale = 1; out && out.blob.size < min && scale < largest;) {
    scale = Math.min(scale * GROWTH, largest);
    const bigger = await attempt(draw, Math.round(w * scale), Math.round(h * scale), {...options, exact: true}).catch(e => { if (e instanceof Notice) return first; throw e; });
    if (!bigger || bigger === first) { out = bigger; break; }
    out = {...bigger, enlarged: true};
  }
  if (!out || stop()) return null;
  if (out.blob.size < min) throw new Notice(format === 'png'
    ? t('Choose JPG to reach a smallest size.')
    : first.q < .95
    ? t('No JPG quality lands between those two sizes at {size} px. Set the smallest and largest size a little further apart.', {size: `${first.w}×${first.h}`})
    : t('At {size} px the best quality comes to {best}, under your smallest size of {n} KB. Enter more pixels, or use a photo with more detail.', {size: `${first.w}×${first.h}`, best: size(first.blob.size), n: Math.round(min / 1024)}));
  await verify(out.blob, format, out.w, out.h, {max, min, drawn: out.drawn});
  return stop() ? null : out;
}

async function attempt(draw, w, h, {format = 'jpg', max = Infinity, min = 0, exact = true, stop = () => false}) {
  const type = TYPES[format], lossless = format === 'png';
  if (min > max) throw new Notice(t('The smallest size must be below the limit.'));
  let scale = 1, smallest = Infinity;
  for (let round = 0; round < 14; round++) {
    if (round) await pause();
    const cw = Math.max(1, Math.round(w * scale)), ch = Math.max(1, Math.round(h * scale)), c = await draw(cw, ch);
    const last = exact || Math.min(cw, ch) <= 100, floor = last ? .02 : .5;
    const done = (blob, q) => ({blob, w: cw, h: ch, q, drawn: c});
    let best = null;
    const top = await toBlob(c, type, .95);
    if (stop()) return null;
    if (top.size <= max) best = done(top, .95);
    else if (!lossless) {
      const bottom = await toBlob(c, type, floor);
      smallest = Math.min(smallest, bottom.size);
      if (bottom.size <= max) {
        const found = await fill(c, type, bottom, floor, max, stop, min);
        if (!found) return null;
        best = done(...found);
      }
    } else smallest = Math.min(smallest, top.size);
    if (best) {
      // Quality 1 is much heavier than .95 and looks no worse, so it's the first way to reach a minimum.
      if (best.blob.size < min && type === TYPES.jpg) { const finest = await toBlob(c, type, 1); if (finest.size <= max) best = done(finest, 1); }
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

/** The best quality between `floor`, which is known to fit, and .95 that stays at or under `max`. */
async function fill(c, type, blob, floor, max, stop, min = 0) {
  let best = [blob, floor];
  // A close minimum needs a finer search than "nearly full", or a size that can be met would be called impossible.
  for (let lo = floor, hi = .95, i = 0; best[0].size < min ? i < 12 : i < 7 && best[0].size < max * .97; i++) {
    const q = (lo + hi) / 2, b = await toBlob(c, type, q);
    if (stop()) return null;
    if (b.size <= max) { if (b.size >= best[0].size) best = [b, q]; lo = q; } else hi = q;
  }
  return best;
}

const pixels = c => c.getContext('2d', {willReadFrequently: true}).getImageData(0, 0, c.width, c.height).data;
/** For text and screenshots a bigger picture at lower quality reads far better; for faces it's close. So both are looked at. */
async function clearest(draw, w, h, out, max, stop) {
  const k = Math.min(1, 1024 / Math.max(w, h)), W = Math.max(1, Math.round(w * k)), H = Math.max(1, Math.round(h * k)), wanted = luma(pixels(await draw(W, H)));
  await pause();
  const sums = known(wanted, W, H);
  const like = async blob => { const p = await createImageBitmap(blob), c = scaled(p, 0, 0, p.width, p.height, canvas(W, H)); p.close(); const seen = luma(pixels(c)); await pause(); return ssim(wanted, seen, W, H, sums); };
  let best = out, score = await like(out.blob);
  for (const factor of [1.2, 1.45, 1.75, 2.1]) {
    const s = Math.min(1, out.w / w * factor), cw = Math.round(w * s), ch = Math.round(h * s);
    if (stop() || cw <= best.w || cw * ch > 4e6) break;
    await pause();
    const c = await draw(cw, ch); await pause();
    const bottom = await toBlob(c, TYPES.jpg, .25);
    if (bottom.size > max) break;
    const found = await fill(c, TYPES.jpg, bottom, .25, max, stop);
    if (!found) break;
    const now = await like(found[0]);
    if (now > score) { score = now; best = {blob: found[0], q: found[1], w: cw, h: ch, drawn: c}; } else if (now < score - .002) break;
    if (s === 1) break;
  }
  return best;
}

/**
 * Opens a finished picture again: its real type, pixels, size, that it needs no turning, and that it shows what was drawn.
 * Nothing is offered for download before this.
 */
export async function verify(blob, format, w, h, {max = Infinity, min = 0, drawn = null} = {}) {
  const info = await inspect(blob), picture = await createImageBitmap(blob).catch(() => null);
  const good = blob.size > 0 && blob.size <= max && blob.size >= min && info.type === format && !info.damaged && !(info.turn > 1) && picture?.width === w && picture.height === h;
  const alike = good && (!drawn || apart(picture, drawn) < 20);
  picture?.close?.();
  if (!alike) throw new Error(`Finished file is wrong: ${info.type}, ${blob.size} bytes, wanted ${format} ${w}x${h}`);
}
/** How far apart two pictures are on average, 0 to 255, at thumbnail size on white. */
function apart(a, b) {
  const [p, q] = [a, b].map(x => { const c = canvas(48, 48), g = c.getContext('2d'); g.fillStyle = '#fff'; g.fillRect(0, 0, 48, 48); g.imageSmoothingQuality = 'high'; g.drawImage(x, 0, 0, 48, 48); return luma(pixels(c)); });
  return p.reduce((sum, v, i) => sum + Math.abs(v - q[i]), 0) / p.length;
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
