import {boxMean} from './pixels.js';
// Finds the ink in a photo of a signature. A port of the app's SignatureCleaner. How dark this pen is on this paper is
// measured first, so pale ink, grey paper and shadows need no setting, and a stroke comes out as wide as it was written.
const BINS = 1024;

/** ImageData to ink, 0 to 255 per pixel. strength is 0 (only firm strokes) to 1 (the faintest ones too). */
export function clean(image, strength) {
  const {width: W, height: H, data} = image, n = W * H, R = Math.max(8, Math.floor(Math.max(W, H) / 24)), gray = new Float32Array(n);
  // The brightest channel counts as much as brightness, so coloured ruled lines fade into the paper.
  for (let i = 0, k = 0; i < n; i++, k += 4) gray[i] = (((data[k] * 77 + data[k + 1] * 150 + data[k + 2] * 29) >> 8) + Math.max(data[k], data[k + 1], data[k + 2])) / 2;
  const {depth, grain} = depths(gray, W, H, R), least = Math.max(.045, 4.5 * grain), {kept, split, full} = strokes(depth, W, H, R, least);
  const ink = new Uint8ClampedArray(n);
  if (!full) return {w: W, h: H, ink};
  const lo = Math.max(least * .8, split, full * (.45 - .4 * strength)), hi = Math.max(lo + .03, full * (1.05 - .6 * strength));
  for (let i = 0; i < n; i++) if (depth[i] > lo && beside(kept, i, W, H)) ink[i] = (depth[i] - lo) / (hi - lo) * 255 + .5;
  dropFaint(ink, W, H);
  return {w: W, h: H, ink};
}

/** How much darker than its paper each pixel is, 0 to 1, and how grainy the paper is. */
function depths(gray, W, H, R) {
  const n = W * H, first = boxMean(gray, W, H, R), keep = new Float32Array(n), lit = new Float32Array(n);
  // The first average has ink in it. The second is of paper only.
  for (let i = 0; i < n; i++) if (gray[i] >= first[i] * .93) { keep[i] = 1; lit[i] = gray[i]; }
  const share = boxMean(keep, W, H, R), light = boxMean(lit, W, H, R), depth = new Float32Array(n), count = new Int32Array(BINS + 1);
  for (let i = 0; i < n; i++) {
    const paper = Math.max(1, share[i] > .05 ? light[i] / share[i] : first[i]), d = 1 - gray[i] / paper;
    depth[i] = Math.max(0, d); count[Math.min(BINS, Math.round(Math.abs(d) * BINS))]++;
  }
  return {depth, grain: at(count, n * .5) / BINS * 1.4826};
}
const at = (count, wanted) => { let sum = 0, i = 0; while (i < count.length - 1 && (sum += count[i]) < wanted) i++; return i; };

/**
 * Which pixels are handwriting. Specks, ruled lines and paper edges are dropped. A signature that touches one of those is
 * looked at again with a higher bar, which the paler line or edge falls under and the ink doesn't.
 */
function strokes(depth, W, H, R, least) {
  const n = W * H, state = new Uint8Array(n), stack = new Int32Array(n), members = new Int32Array(n), speck = Math.max(6, Math.floor(n / 1e5));
  let level = least, split = 0, kept = 0, left = 0;
  for (let i = 0; i < n; i++) if (depth[i] > level) { state[i] = 1; left++; }
  for (let round = 0; round < 10 && left && level <= .75; round++) {
    const next = level * 1.45; let found = 0; left = 0;
    for (let start = 0; start < n; start++) {
      if (state[start] !== 1) continue;
      let top = 0, count = 0, x0 = W, y0 = H, x1 = -1, y1 = -1;
      stack[top++] = start; state[start] = 4;
      while (top) {
        const i = stack[--top], x = i % W, y = (i - x) / W;
        members[count++] = i;
        if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y;
        for (let ny = Math.max(0, y - 1); ny <= Math.min(H - 1, y + 1); ny++) for (let nx = Math.max(0, x - 1); nx <= Math.min(W - 1, x + 1); nx++) {
          const k = ny * W + nx;
          if (state[k] === 1) { state[k] = 4; stack[top++] = k; }
        }
      }
      const dirt = count < speck, writing = !dirt && !notWriting(x0, y0, x1, y1, count, W, H, R);
      if (writing) found += count;
      for (let k = 0; k < count; k++) { const i = members[k]; if (writing) state[i] = 2; else if (!dirt && depth[i] > next) { state[i] = 3; left++; } else state[i] = 0; }
    }
    kept += found;
    if (round && found > kept * .2) split = level;
    for (let i = 0; i < n; i++) if (state[i] === 3) state[i] = 1;
    level = next;
  }
  const count = new Int32Array(BINS + 1);
  for (let i = 0; i < n; i++) if (state[i] === 2) count[Math.min(BINS, Math.round(depth[i] * BINS))]++; else state[i] = 0;
  return {kept: state, split, full: kept ? at(count, kept * .9) / BINS : 0};
}
function notWriting(x0, y0, x1, y1, area, W, H, R) {
  const w = x1 - x0 + 1, h = y1 - y0 + 1;
  const rule = (w >= W * .8 && h <= Math.max(3, H * .03)) || (h >= H * .8 && w <= Math.max(3, W * .03));
  const band = (y0 === 0 && y1 === H - 1 && w <= R * 3) || (x0 === 0 && x1 === W - 1 && h <= R * 3);
  return rule || band || ((x0 === 0 || y0 === 0 || x1 === W - 1 || y1 === H - 1) && (w >= W * .6 || h >= H * .6) && area / (w * h) < .3);
}
function beside(kept, i, W, H) {
  if (kept[i]) return true;
  const x = i % W, y = (i - x) / W;
  for (let ny = Math.max(0, y - 1); ny <= Math.min(H - 1, y + 1); ny++) for (let nx = Math.max(0, x - 1); nx <= Math.min(W - 1, x + 1); nx++) if (kept[ny * W + nx]) return true;
  return false;
}
/** Marks that never get even half dark are stains, not strokes. */
function dropFaint(ink, W, H) {
  const seen = new Uint8Array(ink.length), stack = new Int32Array(ink.length), members = new Int32Array(ink.length), few = Math.max(6, Math.floor(ink.length / 2e5));
  for (let start = 0; start < ink.length; start++) {
    if (seen[start] || !ink[start]) continue;
    let top = 0, count = 0, darkest = 0;
    stack[top++] = start; seen[start] = 1;
    while (top) {
      const i = stack[--top], x = i % W, y = (i - x) / W;
      members[count++] = i; if (ink[i] > darkest) darkest = ink[i];
      for (let ny = Math.max(0, y - 1); ny <= Math.min(H - 1, y + 1); ny++) for (let nx = Math.max(0, x - 1); nx <= Math.min(W - 1, x + 1); nx++) { const k = ny * W + nx; if (!seen[k] && ink[k]) { seen[k] = 1; stack[top++] = k; } }
    }
    if (darkest < 128 || count < few) for (let k = 0; k < count; k++) ink[members[k]] = 0;
  }
}

export function fromAlpha(image) {
  const ink = new Uint8ClampedArray(image.width * image.height);
  for (let i = 0; i < ink.length; i++) ink[i] = image.data[i * 4 + 3];
  return {w: image.width, h: image.height, ink};
}

/** Just the signature, in black on nothing, with a small margin. Null when there's no ink. */
export function cropped({w: W, h: H, ink}) {
  let x0 = W, y0 = H, x1 = -1, y1 = -1;
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) if (ink[y * W + x] >= 64) { if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y; }
  if (x1 < 0) return null;
  const m = Math.max(6, Math.round(Math.max(x1 - x0 + 1, y1 - y0 + 1) * .08));
  x0 = Math.max(0, x0 - m); y0 = Math.max(0, y0 - m); x1 = Math.min(W, x1 + 1 + m); y1 = Math.min(H, y1 + 1 + m);
  const out = new ImageData(x1 - x0, y1 - y0);
  for (let y = y0, i = 3; y < y1; y++) for (let x = x0; x < x1; x++, i += 4) out.data[i] = ink[y * W + x];
  const c = Object.assign(document.createElement('canvas'), {width: out.width, height: out.height});
  c.getContext('2d').putImageData(out, 0, 0);
  return c;
}
