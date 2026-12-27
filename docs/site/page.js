// Turning a photo of a page into a flat, clean page. Ports of the app's PageEdgeFinder and ScanFilters.
import {canvas, scaled} from './image.js';

const DEG = 180 / Math.PI, {abs, min, max, hypot, floor, round} = Math;
const between = (a, b) => { const d = abs(a - b) % 180; return min(d, 180 - d); };
const clamp = (v, lo, hi) => min(hi, max(lo, v));

/** The page's four corners as fractions of the photo, clockwise from the top left, or null when unsure. */
export function findCorners(photo) {
  const s = min(1, 480 / max(photo.width, photo.height)), c = scaled(photo, 0, 0, photo.width, photo.height, canvas(photo.width * s, photo.height * s));
  const W = c.width, H = c.height;
  if (min(W, H) < 48) return null;
  const d = c.getContext('2d').getImageData(0, 0, W, H).data, gray = new Int32Array(W * H);
  for (let i = 0; i < gray.length; i++) gray[i] = (d[i * 4] * 77 + d[i * 4 + 1] * 150 + d[i * 4 + 2] * 29) >> 8;
  const smooth = blur(blur(gray, W, H, 2), W, H, 1), edges = edgeMap(smooth, W, H);
  if (edges.list.length < 40) return null;
  const lines = strongest(edges, W, H).map(l => exact(l, edges, W));
  return lines.length < 4 ? null : outline(lines, directions(edges, W, H), smooth, W, H);
}

function blur(src, W, H, r) {
  const n = 2 * r + 1, across = new Int32Array(src.length), out = new Int32Array(src.length);
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { let s = 0; for (let k = -r; k <= r; k++) s += src[y * W + clamp(x + k, 0, W - 1)]; across[y * W + x] = s / n; }
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { let s = 0; for (let k = -r; k <= r; k++) s += across[clamp(y + k, 0, H - 1) * W + x]; out[y * W + x] = s / n; }
  return out;
}

function edgeMap(p, W, H) {
  const m = new Int32Array(W * H), gx = new Int32Array(W * H), gy = new Int32Array(W * H), angle = new Int16Array(W * H).fill(-1), list = [];
  for (let y = 1; y < H - 1; y++) for (let x = 1; x < W - 1; x++) {
    const i = y * W + x;
    gx[i] = p[i - W + 1] + 2 * p[i + 1] + p[i + W + 1] - p[i - W - 1] - 2 * p[i - 1] - p[i + W - 1];
    gy[i] = p[i + W - 1] + 2 * p[i + W] + p[i + W + 1] - p[i - W - 1] - 2 * p[i - W] - p[i - W + 1];
    m[i] = abs(gx[i]) + abs(gy[i]);
  }
  for (let y = 2; y < H - 2; y++) for (let x = 2; x < W - 2; x++) {
    const i = y * W + x, s = m[i];
    if (s < 24) continue;
    const k = abs(gy[i]) * 2 < abs(gx[i]) ? 1 : abs(gx[i]) * 2 < abs(gy[i]) ? W : (gx[i] > 0) === (gy[i] > 0) ? W + 1 : W - 1;
    if (s < m[i - k] || s <= m[i + k]) continue;
    angle[i] = (round(Math.atan2(gy[i], gx[i]) * DEG) + 180) % 180;
    list.push(i);
  }
  return {angle, list};
}

const COS = Array.from({length: 180}, (_, i) => Math.cos(i / DEG)), SIN = Array.from({length: 180}, (_, i) => Math.sin(i / DEG));
const line = (deg, rho, votes) => ({deg, rho, votes, cos: Math.cos(deg / DEG), sin: Math.sin(deg / DEG)});

function strongest({angle, list}, W, H) {
  const far = Math.ceil(hypot(W, H)) + 1, bins = 2 * far + 1, votes = new Int32Array(180 * bins), peaks = [];
  for (const i of list) {
    const x = i % W + .5, y = floor(i / W) + .5;
    for (let s = -8; s <= 8; s++) { const a = (angle[i] + s + 180) % 180; votes[a * bins + round(x * COS[a] + y * SIN[a]) + far]++; }
  }
  const least = max(20, round(min(W, H) * .12));
  const peak = (a, bin, n) => {
    for (let da = -3; da <= 3; da++) {
      let b = a + da, r = bin - far;
      if (b < 0) { b += 180; r = -r; } else if (b >= 180) { b -= 180; r = -r; }
      for (let dr = -6; dr <= 6; dr++) {
        if (!da && !dr) continue;
        const o = r + dr + far;
        if (o < 0 || o >= bins) continue;
        const v = votes[b * bins + o];
        if (v > n || (v === n && (da < 0 || (!da && dr < 0)))) return false;
      }
    }
    return true;
  };
  for (let a = 0; a < 180; a++) for (let b = 0; b < bins; b++) { const n = votes[a * bins + b]; if (n >= least && peak(a, b, n)) peaks.push(line(a, b - far, n)); }
  return peaks.sort((a, b) => b.votes - a.votes).slice(0, 16);
}

function exact(l, {angle, list}, W) {
  let n = 0, sx = 0, sy = 0, xx = 0, yy = 0, xy = 0;
  for (const i of list) {
    if (between(angle[i], l.deg) > 15) continue;
    const x = i % W + .5, y = floor(i / W) + .5;
    if (abs(x * l.cos + y * l.sin - l.rho) > 2) continue;
    n++; sx += x; sy += y; xx += x * x; yy += y * y; xy += x * y;
  }
  if (n < 10) return l;
  const mx = sx / n, my = sy / n, along = .5 * Math.atan2(2 * (xy / n - mx * my), xx / n - mx * mx - yy / n + my * my) * DEG, deg = ((along + 90) % 180 + 180) % 180;
  return line(deg, mx * Math.cos(deg / DEG) + my * Math.sin(deg / DEG), l.votes);
}

function directions({angle, list}, W, H) {
  const bits = new Int32Array(W * H), across = new Int32Array(W * H), out = new Int32Array(W * H);
  for (const i of list) { const p = angle[i] / 22.5, b = floor(p) % 8; bits[i] = 1 << b | 1 << (p - floor(p) >= .5 ? (b + 1) % 8 : (b + 7) % 8); }
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { let m = 0; for (let k = max(0, x - 2); k <= min(W - 1, x + 2); k++) m |= bits[y * W + k]; across[y * W + x] = m; }
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) { let m = 0; for (let k = max(0, y - 2); k <= min(H - 1, y + 2); k++) m |= across[k * W + x]; out[y * W + x] = m; }
  return out;
}

function outline(lines, dirs, smooth, W, H) {
  const pairs = [], apart = (a, b) => abs(a.rho - (abs(a.deg - b.deg) <= 90 ? b.rho : -b.rho)), margin = max(W, H) * .02;
  lines.forEach((a, i) => lines.slice(i + 1).forEach(b => { if (between(a.deg, b.deg) <= 40 && apart(a, b) >= min(W, H) * .2) pairs.push([a, b]); }));
  const cross = (a, b) => { const d = a.cos * b.sin - a.sin * b.cos; return abs(d) < 1e-9 ? null : [(a.rho * b.sin - b.rho * a.sin) / d, (a.cos * b.rho - b.cos * a.rho) / d]; };
  let best = null;
  pairs.forEach(([a1, a2], i) => pairs.slice(i + 1).forEach(([b1, b2]) => {
    if (between(a1.deg, b1.deg) < 45) return;
    const p = [cross(a1, b1), cross(a1, b2), cross(a2, b2), cross(a2, b1)];
    if (p.some(q => !q || q[0] < -margin || q[1] < -margin || q[0] > W + margin || q[1] > H + margin)) return;
    const found = judge(clockwise(p.map(([x, y]) => [clamp(x, 0, W), clamp(y, 0, H)])), dirs, smooth, W, H);
    if (found && (!best || found.score > best.score)) best = found;
  }));
  return best && best.p.map(([x, y]) => [x / W, y / H]);
}

function clockwise(p) {
  const cx = p.reduce((s, q) => s + q[0], 0) / 4, cy = p.reduce((s, q) => s + q[1], 0) / 4;
  const o = [...p].sort((a, b) => Math.atan2(a[1] - cy, a[0] - cx) - Math.atan2(b[1] - cy, b[0] - cx));
  const first = o.reduce((k, q, i) => q[0] + q[1] < o[k][0] + o[k][1] ? i : k, 0);
  return [0, 1, 2, 3].map(i => o[(first + i) % 4]);
}
export const area = p => abs(p.reduce((s, [x, y], i) => { const [u, v] = p[(i + 1) % 4]; return s + x * v - u * y; }, 0)) / 2;
export const usable = p => [0, 1, 2, 3].every(i => { const [a, b, c] = [p[i], p[(i + 1) % 4], p[(i + 2) % 4]]; return (b[0] - a[0]) * (c[1] - b[1]) - (b[1] - a[1]) * (c[0] - b[0]) > 0; }) && area(p) > .02;

function judge(p, dirs, smooth, W, H) {
  const share = area(p) / (W * H);
  if (share < .15 || !usable(p.map(([x, y]) => [x / W, y / H]))) return null;
  for (let i = 0; i < 4; i++) {
    const a = p[(i + 3) % 4], b = p[(i + 1) % 4], o = p[i], ax = a[0] - o[0], ay = a[1] - o[1], bx = b[0] - o[0], by = b[1] - o[1], corner = Math.acos(clamp((ax * bx + ay * by) / (hypot(ax, ay) * hypot(bx, by)), -1, 1)) * DEG;
    if (!(corner >= 35 && corner <= 145)) return null;
  }
  const cx = p.reduce((s, q) => s + q[0], 0) / 4, cy = p.reduce((s, q) => s + q[1], 0) / 4;
  let weakest = 1, total = 0, lighter;
  for (let i = 0; i < 4; i++) {
    const e = side(p[i], p[(i + 1) % 4], cx, cy, dirs, smooth, W, H);
    if (abs(e.contrast) < 6 || (lighter !== undefined && lighter !== e.contrast > 0)) return null;
    lighter = e.contrast > 0; weakest = min(weakest, e.support); total += e.support;
  }
  return weakest < .5 || total / 4 < .65 ? null : {p, score: weakest * total / 4 * Math.sqrt(share)};
}

function side([x0, y0], [x1, y1], cx, cy, dirs, smooth, W, H) {
  const L = hypot(x1 - x0, y1 - y0);
  let nx = -(y1 - y0) / L, ny = (x1 - x0) / L;
  if ((cx - (x0 + x1) / 2) * nx + (cy - (y0 + y1) / 2) * ny < 0) { nx = -nx; ny = -ny; }
  let deg = Math.atan2(ny, nx) * DEG; if (deg < 0) deg += 180;
  const bit = 1 << floor(deg / 22.5) % 8, n = max(12, floor(L * .88 / 2)), at = (x, y) => x < 0 || y < 0 || x >= W || y >= H ? -1 : smooth[(y | 0) * W + (x | 0)];
  let hits = 0, sum = 0, count = 0;
  for (let k = 0; k < n; k++) {
    const f = .06 + .88 * (k + .5) / n, x = x0 + (x1 - x0) * f, y = y0 + (y1 - y0) * f;
    if (x >= 0 && y >= 0 && x < W && y < H && dirs[(y | 0) * W + (x | 0)] & bit) hits++;
    const i = at(x + nx * 4, y + ny * 4), o = at(x - nx * 4, y - ny * 4);
    if (i >= 0 && o >= 0) { sum += i - o; count++; }
  }
  return {support: hits / n, contrast: count ? sum / count : 0};
}

/** The page inside `corners` (fractions), straightened. */
export function flatten(photo, corners, longEdge = 2000) {
  const W = photo.width, H = photo.height, p = corners.map(([x, y]) => [x * W, y * H]), len = (a, b) => hypot(p[b][0] - p[a][0], p[b][1] - p[a][1]);
  const w0 = max(len(0, 1), len(3, 2)), h0 = max(len(0, 3), len(1, 2)), s = min(1, longEdge / max(w0, h0)), w = max(1, round(w0 * s)), h = max(1, round(h0 * s));
  // The unit square onto the four corners (Heckbert), then each output pixel looked up in the photo.
  const [[x0, y0], [x1, y1], [x2, y2], [x3, y3]] = p, dx1 = x1 - x2, dx2 = x3 - x2, dy1 = y1 - y2, dy2 = y3 - y2, sx = x0 - x1 + x2 - x3, sy = y0 - y1 + y2 - y3;
  const den = dx1 * dy2 - dx2 * dy1, g = (sx * dy2 - dx2 * sy) / den, q = (dx1 * sy - sx * dy1) / den;
  const a = x1 - x0 + g * x1, b = x3 - x0 + q * x3, d = y1 - y0 + g * y1, e = y3 - y0 + q * y3;
  const src = photo.getContext('2d').getImageData(0, 0, W, H).data, out = new ImageData(w, h), o = out.data;
  for (let y = 0, i = 0; y < h; y++) for (let x = 0; x < w; x++, i += 4) {
    const u = (x + .5) / w, v = (y + .5) / h, z = g * u + q * v + 1;
    const px = clamp((a * u + b * v + x0) / z - .5, 0, W - 1.001), py = clamp((d * u + e * v + y0) / z - .5, 0, H - 1.001), ix = px | 0, iy = py | 0, fx = px - ix, fy = py - iy, k = (iy * W + ix) * 4;
    const r = ix + 1 < W ? 4 : 0, n = iy + 1 < H ? W * 4 : 0;
    for (let c = 0; c < 3; c++) o[i + c] = (src[k + c] * (1 - fx) + src[k + r + c] * fx) * (1 - fy) + (src[k + n + c] * (1 - fx) + src[k + n + r + c] * fx) * fy;
    o[i + 3] = 255;
  }
  const c = canvas(w, h);
  c.getContext('2d').putImageData(out, 0, 0);
  return c;
}

/** Dividing by the brightness of the bare paper cancels shadows, so the page comes out white from edge to edge. */
export function tidyPage(page, look) {
  if (look === 'original') return page;
  const W = page.width, H = page.height, g = page.getContext('2d'), im = g.getImageData(0, 0, W, H), d = im.data, luma = i => (d[i] * 77 + d[i + 1] * 150 + d[i + 2] * 29) >> 8;
  if (look === 'grey') for (let i = 0; i < d.length; i += 4) d[i] = d[i + 1] = d[i + 2] = luma(i);
  else {
    const light = paper(luma, W, H);
    for (let y = 0, i = 0; y < H; y++) for (let x = 0; x < W; x++, i += 4) {
      const p = light(x, y);
      if (look === 'bw') d[i] = d[i + 1] = d[i + 2] = 255 * (1 - clamp((.75 - luma(i) / p) / .12, 0, 1));
      else for (let c = 0; c < 3; c++) d[i + c] = (d[i + c] * 255 / p - 25) * 255 / 210;
    }
  }
  const c = canvas(W, H);
  c.getContext('2d').putImageData(im, 0, 0);
  return c;
}

function paper(luma, W, H) {
  const cell = max(4, floor(max(W, H) / 64)), C = Math.ceil(W / cell), R = Math.ceil(H / cell);
  let grid = new Float32Array(C * R);
  for (let r = 0; r < R; r++) for (let c = 0; c < C; c++) {
    const bins = new Int32Array(128), x1 = min(W, (c + 1) * cell), y1 = min(H, (r + 1) * cell);
    let left = 0, b = 127;
    for (let y = r * cell; y < y1; y++) for (let x = c * cell; x < x1; x++, left++) bins[luma((y * W + x) * 4) >> 1]++;
    for (left = floor(left * .1); b > 0; b--) if ((left -= bins[b]) < 0) break;
    grid[r * C + c] = (b + .5) * 2;
  }
  const around = join => { const out = new Float32Array(C * R); for (let r = 0; r < R; r++) for (let c = 0; c < C; c++) { const v = []; for (let y = max(0, r - 1); y <= min(R - 1, r + 1); y++) for (let x = max(0, c - 1); x <= min(C - 1, c + 1); x++) v.push(grid[y * C + x]); out[r * C + c] = join(v); } return out; };
  grid = around(v => max(...v));
  grid = around(v => max(40, v.reduce((a, b) => a + b) / v.length));
  return (x, y) => {
    const u = clamp((x + .5) / cell - .5, 0, C - 1), v = clamp((y + .5) / cell - .5, 0, R - 1), c = u | 0, r = v | 0, c1 = min(C - 1, c + 1), r1 = min(R - 1, r + 1), fx = u - c, fy = v - r;
    return (grid[r * C + c] * (1 - fx) + grid[r * C + c1] * fx) * (1 - fy) + (grid[r1 * C + c] * (1 - fx) + grid[r1 * C + c1] * fx) * fy;
  };
}
