// Makes a file that meets one rule of an exam notice, then measures what it made as if someone else had made it.
// Everything runs in this tab. The numbers come only from rules.json.
import {inspect, judge} from './check.js';
import {canvas, finest, fit, open, scaled} from './image.js';
import {clean, cropped} from './ink.js';
import {Notice, t} from './ui.js';

/** What a file really is. A PDF is opened too, because only that shows damage, a password or its page size. */
export async function measure(file) {
  const info = await inspect(file);
  if (info.type !== 'pdf') return info;
  const {openPdf} = await import('./pdfs.js');
  try {
    const pdf = await openPdf(file);
    info.pages = pdf.pages; info.points = [];
    for (let i = 0; i < pdf.pages; i++) info.points.push(await pdf.sizeOf(i));
    info.pdf = pdf;
  } catch (e) {
    if (!(e instanceof Notice)) throw e;
    if (/password/.test(e.message)) info.locked = true; else info.damaged = true;
  }
  return info;
}

const RANK = {fail: 0, risk: 1, note: 2, pass: 3}, ORDER = ['size', 'format', 'pixels', 'page', 'name', 'damaged', 'sideways'];
/** Every check that was made, problems first. The two that are only news when they fail still get a line. */
export function report(rule, info) {
  // A file that can't be used at all needs replacing, so advice about its size or shape would only mislead.
  const useless = info.damaged || info.locked || info.type === 'other' || (info.type === 'pdf' && rule.format !== 'pdf');
  const lines = judge(rule, info).filter(l => !useless || l.what === 'format' || l.what === 'damaged'), has = what => lines.some(l => l.what === what);
  if (!has('damaged') && ['jpg', 'png', 'pdf'].includes(info.type)) lines.push({what: 'damaged', state: 'pass'});
  if (!has('sideways') && !info.damaged && info.type === 'jpg') lines.push({what: 'sideways', state: 'pass'});
  return lines.sort((a, b) => RANK[a.state] - RANK[b.state] || ORDER.indexOf(a.what) - ORDER.indexOf(b.what));
}
export const good = lines => !!lines && !lines.some(l => l.state === 'fail' || l.state === 'risk');

/** How a file can be put right: 'picture', 'ink' or 'pdf'. Null when only the person can, such as a damaged file. */
export function wayToFix(rule, info, lines) {
  if (info.damaged || info.locked || info.type === 'other') return null;
  if (rule.format === 'pdf') {
    if (info.type !== 'pdf') return 'pdf';
    return lines.some(l => l.what === 'size' && l.why === 'small') ? null : 'pdf';
  }
  if (info.type === 'pdf') return null;
  return rule.id === 'signature' ? 'ink' : 'picture';
}

const limits = rule => ({max: (rule.kb[1] - (rule.below ? 1 : 0)) * 1000, min: (rule.kb[0] || 0) * 1024});
/** The pixels to make. Where a notice gives only centimetres, their shape at 100 pixels to the centimetre. */
export const target = rule => rule.px ? rule.px.make : rule.cm && rule.about ? rule.cm.map(n => n * 100) : null;
const grow = (rule, w, h) => rule.px?.max && !rule.px.preferred ? rule.px.max : [w * 4, h * 4];

/** The part of a picture behind a w×h frame, never past its edges. */
export function region(photo, view, w, h) {
  const W = photo.canvas.width, H = photo.canvas.height, r = w / h, tall = Math.min(H, W / r) / view.zoom, wide = tall * r;
  const hold = (c, part, all) => part >= all ? all / 2 : Math.min(all - part / 2, Math.max(part / 2, c));
  view.x = hold(view.x, wide, W); view.y = hold(view.y, tall, H);
  return [view.x - wide / 2, view.y - tall / 2, wide, tall];
}
export function paint(photo, view, w, h, quick) {
  const c = canvas(w, h), g = c.getContext('2d');
  g.fillStyle = '#fff'; g.fillRect(0, 0, c.width, c.height);
  g.drawImage((quick ? scaled : finest)(photo.canvas, ...region(photo, view, w, h), canvas(w, h), true), 0, 0);
  return c;
}
/** A little above the middle, where a face usually is. */
export const middle = photo => ({x: photo.canvas.width / 2, y: photo.canvas.height * .44, zoom: 1});
export function quarterTurn(photo) {
  const {width: w, height: h} = photo.canvas, c = canvas(h, w), g = c.getContext('2d');
  g.translate(h, 0); g.rotate(Math.PI / 2); g.drawImage(photo.canvas, 0, 0);
  photo.canvas = c;
}
export const load = (file, way) => open(file, way === 'ink' ? 1600 : undefined);

/** Fits a whole picture inside w×h on white, with the finest scaling so thin pen strokes survive. */
function centred(from, w, h) {
  const c = canvas(w, h), g = c.getContext('2d'), k = Math.min(w / from.width, h / from.height), dw = Math.max(1, from.width * k), dh = Math.max(1, from.height * k);
  g.fillStyle = '#fff'; g.fillRect(0, 0, c.width, c.height);
  g.drawImage(finest(from, 0, 0, from.width, from.height, canvas(dw, dh)), Math.round((w - dw) / 2), Math.round((h - dh) / 2));
  return c;
}

/** The corrected picture. [work] holds the opened photo and what the person chose for it. */
export async function makePicture(rule, work, stop) {
  let draw, size = target(rule);
  if (work.way === 'ink') {
    const c = work.photo.canvas, [a, , b] = work.area, x = Math.round(a[0] * c.width), y = Math.round(a[1] * c.height), w = Math.max(8, Math.round((b[0] - a[0]) * c.width)), h = Math.max(8, Math.round((b[1] - a[1]) * c.height));
    let from;
    if (work.clean) {
      from = cropped(clean(c.getContext('2d').getImageData(x, y, w, h), work.strength));
      if (!from) throw new Notice(t('No signature found here. Move the corners, or raise the ink strength.'));
    } else from = scaled(c, x, y, w, h, canvas(w, h));
    size ||= [from.width, from.height];
    draw = (cw, ch) => centred(from, cw, ch);
  } else {
    size ||= [work.photo.canvas.width, work.photo.canvas.height];
    draw = (cw, ch) => paint(work.photo, work.view, cw, ch);
  }
  const {max, min} = limits(rule), out = await fit(draw, ...size, {format: rule.format, max, min, exact: !!target(rule), growTo: grow(rule, ...size), stop});
  return out && {blob: out.blob, enlarged: out.enlarged};
}

/** The corrected PDF: photos become A4 pages, other page sizes are put on A4 where the notice asks for it, and heavy files are compressed. */
export async function makePdf(rule, file, info, step) {
  const pdfs = await import('./pdfs.js'), {max} = limits(rule);
  if (info.type !== 'pdf') {
    const p = await open(file);
    return {blob: await pdfs.fromPictures([{w: p.canvas.width, h: p.canvas.height, draw: (w, h) => finest(p.canvas, 0, 0, p.canvas.width, p.canvas.height, canvas(w, h))}], {max, step}), way: 'photo'};
  }
  let pdf = info.pdf, moved = false;
  if (judge(rule, info).some(l => l.what === 'page' && l.state === 'fail')) {
    pdf = await pdfs.openPdf(new File([await pdfs.onA4(pdf)], file.name, {type: 'application/pdf'})); moved = true;
  }
  const done = await pdfs.compress(pdf, max, step);
  return {...done, moved};
}
