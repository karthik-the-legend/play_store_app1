// Cuts the person out of a photo with the app's own model, on this device. The model's answer is rough, so,
// like the app, it looks twice at the head and shoulders and then snaps the edge to the photo (a guided filter).
import {canvas, scaled} from './image.js';
import {here, Notice, t} from './ui.js';

let model;
/** Loads about 4 MB the first time only. progress(0 to 1). */
export function prepare(progress) {
  const c = document.createElement('canvas');
  if (!model && !(c.getContext('webgl2') || c.getContext('webgl'))) throw new Notice(t('This browser can’t run the background tool, because its graphics support (WebGL) is off. Try Chrome, or the FormKit app.'));
  return model ||= load(progress).catch(e => { model = null; console.error(e); throw new Notice(t('The background tool didn’t load. Check your connection and try again.')); });
}

async function load(progress) {
  const [{ImageSegmenter}, packed] = await Promise.all([import('./vendor/cutout/vision.js'), fetched('vendor/cutout/runtime.bin', progress)]);
  const wasm = await new Response(packed.stream().pipeThrough(new DecompressionStream('gzip'))).blob();
  const url = URL.createObjectURL(new Blob([wasm], {type: 'application/wasm'}));
  const files = {wasmLoaderPath: here('vendor/cutout/runtime.js'), wasmBinaryPath: url};
  return ImageSegmenter.createFromOptions(files, {baseOptions: {modelAssetPath: here('vendor/cutout/person.tflite'), delegate: 'CPU'}, runningMode: 'IMAGE', outputConfidenceMasks: true, outputCategoryMask: false});
}
async function fetched(name, progress) {
  const r = await fetch(here(name));
  if (!r.ok) throw new Error(name);
  const total = +r.headers.get('content-length') || 3.9e6, parts = [], reader = r.body.getReader();
  for (let got = 0, x; !(x = await reader.read()).done;) { parts.push(x.value); progress?.(Math.min(1, (got += x.value.length) / total)); }
  return new Blob(parts);
}

const WORK = 1024;
/** The photo with everything but the person transparent. */
export async function cutout(photo, progress) {
  const segmenter = await prepare(progress);
  const s = Math.min(1, WORK / Math.max(photo.width, photo.height)), small = scaled(photo, 0, 0, photo.width, photo.height, canvas(photo.width * s, photo.height * s));
  const W = small.width, H = small.height;
  const believe = c => { let v; segmenter.segment(c, r => { const all = r.confidenceMasks, m = all[all.length - 1]; v = {w: m.width, h: m.height, v: m.getAsFloat32Array().slice()}; }); return v.w === c.width && v.h === c.height ? v.v : grownTo(v.v, v.w, v.h, c.width, c.height); };
  const whole = believe(small), box = closer(whole, W, H);
  if (box) {
    const c = canvas(box.s, box.s);
    c.getContext('2d').drawImage(small, box.x, box.y, box.s, box.s, 0, 0, box.s, box.s);
    blend(whole, W, H, believe(c), box);
  }
  const image = small.getContext('2d').getImageData(0, 0, W, H).data, guide = new Float32Array(W * H);
  for (let i = 0; i < guide.length; i++) guide[i] = ((image[i * 4] * 77 + image[i * 4 + 1] * 150 + image[i * 4 + 2] * 29) >> 8) / 255;
  const edge = guided(whole, guide, W, H, 16, .001);
  for (let i = 0; i < edge.length; i++) { const k = Math.min(1, Math.max(0, (edge[i] - .5) / .2)); edge[i] = k * k * (3 - 2 * k); }
  if (!mainShape(edge, W, H)) throw new Notice(t('No person found in this photo. Try one where the face and shoulders are clear.'));
  const w = photo.width, h = photo.height, alpha = grownTo(edge, W, H, w, h), g = photo.getContext('2d'), out = g.getImageData(0, 0, w, h);
  for (let i = 0; i < alpha.length; i++) out.data[i * 4 + 3] = alpha[i] * 255;
  trueColours(out.data, w, h, Math.max(4, Math.round(6 / s)));
  const c = canvas(w, h);
  c.getContext('2d').putImageData(out, 0, 0);
  return c;
}

function closer(v, W, H) {
  let x0 = W, y0 = H, x1 = -1, y1 = -1;
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) if (v[y * W + x] >= .5) { if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y; }
  if (x1 < 0) return null;
  const s = Math.min(Math.round(1.25 * Math.max(x1 - x0 + 1, .55 * (y1 - y0 + 1))), W, H);
  if (s < 64 || s > Math.max(W, H) * .85) return null;
  const clamp = (a, top) => Math.min(top, Math.max(0, a));
  return {s, x: clamp(Math.floor((x0 + x1) / 2) - (s >> 1), W - s), y: clamp(y0 - Math.round(.12 * s), H - s)};
}
function blend(v, W, H, crop, {x: X, y: Y, s}) {
  const soft = Math.max(1, s * .05);
  for (let y = 0; y < s; y++) for (let x = 0; x < s; x++) {
    let e = Infinity;
    if (X) e = Math.min(e, x); if (Y) e = Math.min(e, y); if (X + s < W) e = Math.min(e, s - 1 - x); if (Y + s < H) e = Math.min(e, s - 1 - y);
    const k = Math.min(1, e / soft), i = (Y + y) * W + X + x;
    v[i] = v[i] * (1 - k) + crop[y * s + x] * k;
  }
}
function mean(a, W, H, r) {
  const across = new Float32Array(a.length), out = new Float32Array(a.length);
  for (let y = 0; y < H; y++) for (let x = 0, sum = 0, f = 0, l = -1; x < W; x++) {
    while (l < Math.min(W - 1, x + r)) sum += a[y * W + ++l];
    while (f < x - r) sum -= a[y * W + f++];
    across[y * W + x] = sum / (l - f + 1);
  }
  // Row by row rather than down each column: the same sums, far kinder to a phone's memory.
  const sum = new Float64Array(W);
  for (let y = 0, f = 0, l = -1; y < H; y++) {
    while (l < Math.min(H - 1, y + r)) { l++; for (let x = 0; x < W; x++) sum[x] += across[l * W + x]; }
    while (f < y - r) { for (let x = 0; x < W; x++) sum[x] -= across[f * W + x]; f++; }
    const n = l - f + 1;
    for (let x = 0; x < W; x++) out[y * W + x] = sum[x] / n;
  }
  return out;
}
function guided(p, g, W, H, r, eps) {
  const mul = (a, b) => a.map((v, i) => v * b[i]), mg = mean(g, W, H, r), mp = mean(p, W, H, r), gg = mean(mul(g, g), W, H, r), gp = mean(mul(g, p), W, H, r);
  const a = gp.map((v, i) => (v - mg[i] * mp[i]) / (gg[i] - mg[i] * mg[i] + eps)), b = mp.map((v, i) => v - a[i] * mg[i]), ma = mean(a, W, H, r), mb = mean(b, W, H, r);
  return ma.map((v, i) => Math.min(1, Math.max(0, v * g[i] + mb[i])));
}
function mainShape(v, W, H) {
  const label = new Int32Array(v.length), stack = new Int32Array(v.length), strong = [0];
  for (let start = 0; start < v.length; start++) {
    if (label[start] || v[start] <= .03) continue;
    const id = strong.length; let depth = 0, n = 0;
    stack[depth++] = start; label[start] = id;
    while (depth) {
      const i = stack[--depth], x = i % W, y = (i - x) / W;
      if (v[i] >= .5) n++;
      for (let ny = Math.max(0, y - 1); ny <= Math.min(H - 1, y + 1); ny++) for (let nx = Math.max(0, x - 1); nx <= Math.min(W - 1, x + 1); nx++) { const k = ny * W + nx; if (!label[k] && v[k] > .03) { label[k] = id; stack[depth++] = k; } }
    }
    strong.push(n);
  }
  const most = Math.max(...strong);
  for (let i = 0; i < v.length; i++) if (!label[i] || strong[label[i]] < most * .25) v[i] = 0;
  return most > v.length * .01;
}
function grownTo(v, W, H, w, h) {
  if (W === w && H === h) return v;
  const out = new Float32Array(w * h);
  for (let y = 0; y < h; y++) {
    const sy = Math.min(H - 1, Math.max(0, (y + .5) * H / h - .5)), y0 = sy | 0, y1 = Math.min(H - 1, y0 + 1), fy = sy - y0;
    for (let x = 0; x < w; x++) {
      const sx = Math.min(W - 1, Math.max(0, (x + .5) * W / w - .5)), x0 = sx | 0, x1 = Math.min(W - 1, x0 + 1), fx = sx - x0;
      out[y * w + x] = (v[y0 * W + x0] * (1 - fx) + v[y0 * W + x1] * fx) * (1 - fy) + (v[y1 * W + x0] * (1 - fx) + v[y1 * W + x1] * fx) * fy;
    }
  }
  return out;
}
/** Soft edge pixels still hold some of the old wall's colour. Give them the person's own colour from nearby. */
function trueColours(d, W, H, r) {
  const n = W * H, weight = new Float32Array(n);
  for (let i = 0; i < n; i++) weight[i] = (d[i * 4 + 3] / 255) ** 4;
  const total = mean(weight, W, H, r), part = new Float32Array(n);
  for (let c = 0; c < 3; c++) {
    for (let i = 0; i < n; i++) part[i] = d[i * 4 + c] * weight[i];
    const m = mean(part, W, H, r);
    for (let i = 0; i < n; i++) { const a = d[i * 4 + 3]; if (a && a <= 250 && total[i] >= .01) d[i * 4 + c] = m[i] / total[i]; }
  }
}
