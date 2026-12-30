// Pixel arithmetic shared by the picture tools. No page, no canvas: the same sums as the app's Resampler, Ssim and Grid.

/** The mean around each value, in a square of 2r+1, narrower at the borders. */
export function boxMean(a, W, H, r) {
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

const lanczos = x => { const a = Math.abs(x), p = Math.PI * x; return a < 1e-9 ? 1 : a >= 3 ? 0 : 3 * Math.sin(p) * Math.sin(p / 3) / (p * p); };
const cubic = x => { const a = Math.abs(x); return a < 1 ? 1.5 * a ** 3 - 2.5 * a * a + 1 : a < 2 ? -.5 * a ** 3 + 2.5 * a * a - 4 * a + 2 : 0; };

/** Which source pixels make each new pixel, and how much each counts. */
function weights(from, to) {
  const ratio = from / to, shrink = ratio > 1, stretch = shrink ? ratio : 1, reach = (shrink ? 3 : 2) * stretch, taps = Math.ceil(reach * 2) + 2;
  const start = new Int32Array(to), count = new Int32Array(to), w = new Float32Array(to * taps);
  for (let i = 0; i < to; i++) {
    const mid = (i + .5) * ratio - .5, first = Math.max(0, Math.floor(mid - reach) + 1), last = Math.max(first, Math.min(from - 1, Math.ceil(mid + reach) - 1));
    let sum = 0;
    start[i] = first; count[i] = Math.min(taps, last - first + 1);
    for (let k = 0; k < count[i]; k++) sum += w[i * taps + k] = (shrink ? lanczos : cubic)((first + k - mid) / stretch);
    for (let k = 0; k < count[i]; k++) w[i * taps + k] /= sum;
  }
  return {start, count, w, taps};
}

/** Lanczos-3 when shrinking, Catmull-Rom when enlarging. data is RGBA; see-through pixels never lend their hidden colour. */
export function resample(data, W, H, w, h) {
  const across = weights(W, w), down = weights(H, h), clear = seeThrough(data), rows = Array.from({length: down.taps + 1}, () => new Float32Array(w * 4)), held = new Int32Array(rows.length).fill(-1);
  const line = new Float32Array(W * 4), sum = new Float32Array(w * 4), out = new Uint8ClampedArray(w * h * 4);
  const row = y => {
    const slot = y % rows.length, to = rows[slot];
    if (held[slot] === y) return to;
    for (let x = 0, i = y * W * 4, o = 0; x < W; x++, i += 4, o += 4) { const a = data[i + 3], f = clear ? a / 255 : 1; line[o] = data[i] * f; line[o + 1] = data[i + 1] * f; line[o + 2] = data[i + 2] * f; line[o + 3] = a; }
    for (let x = 0; x < w; x++) {
      let r = 0, g = 0, b = 0, a = 0;
      for (let k = 0, n = across.count[x], i = across.start[x] * 4, q = x * across.taps; k < n; k++, i += 4) { const f = across.w[q + k]; r += line[i] * f; g += line[i + 1] * f; b += line[i + 2] * f; a += line[i + 3] * f; }
      to[x * 4] = r; to[x * 4 + 1] = g; to[x * 4 + 2] = b; to[x * 4 + 3] = a;
    }
    held[slot] = y;
    return to;
  };
  for (let y = 0; y < h; y++) {
    sum.fill(0);
    for (let k = 0; k < down.count[y]; k++) { const f = down.w[y * down.taps + k], from = row(down.start[y] + k); for (let i = 0; i < sum.length; i++) sum[i] += from[i] * f; }
    for (let x = 0, o = y * w * 4, i = 0; x < w; x++, o += 4, i += 4) {
      const a = clear ? Math.min(255, Math.max(0, sum[i + 3])) : 255, f = clear ? a ? 255 / a : 0 : 1;
      out[o] = sum[i] * f; out[o + 1] = sum[i + 1] * f; out[o + 2] = sum[i + 2] * f; out[o + 3] = a;
    }
  }
  return out;
}
const seeThrough = d => { for (let i = 3; i < d.length; i += 4) if (d[i] < 255) return true; return false; };

/** A light unsharp mask for a photo that was just shrunk. Differences under 2 are left alone, so skin stays smooth. */
export function sharpen(d, W, H) {
  if (W < 3 || H < 3 || seeThrough(d)) return;
  const side = Math.exp(-1 / .72), a = side / (1 + 2 * side), b = 1 / (1 + 2 * side), was = d.slice(), step = W * 4;
  for (let y = 0; y < H; y++) {
    const up = y ? -step : 0, down = y < H - 1 ? step : 0;
    for (let x = 0; x < W; x++) {
      const l = x ? -4 : 0, r = x < W - 1 ? 4 : 0;
      for (let c = 0; c < 3; c++) {
        const i = y * step + x * 4 + c, u = i + up, v = i + down;
        const soft = a * (a * was[u + l] + b * was[u] + a * was[u + r]) + b * (a * was[i + l] + b * was[i] + a * was[i + r]) + a * (a * was[v + l] + b * was[v] + a * was[v + r]), more = was[i] - soft;
        if (Math.abs(more) >= 2) d[i] = was[i] + .4 * more;
      }
    }
  }
}

export function luma(d) {
  const out = new Float32Array(d.length / 4);
  for (let i = 0, k = 0; i < out.length; i++, k += 4) out[i] = .299 * d[k] + .587 * d[k + 1] + .114 * d[k + 2];
  return out;
}

const times = (p, q) => { const out = new Float32Array(p.length); for (let i = 0; i < out.length; i++) out[i] = p[i] * q[i]; return out; };
/** The sums about one picture that every comparison with it needs again. */
export const known = (a, W, H) => ({mean: boxMean(a, W, H, 3), square: boxMean(times(a, a), W, H, 3)});
/** How alike two brightness pictures are to the eye: 1 is identical. */
export function ssim(a, b, W, H, {mean: ma, square: aa} = known(a, W, H)) {
  const {mean: mb, square: bb} = known(b, W, H), ab = boxMean(times(a, b), W, H, 3);
  let sum = 0;
  for (let i = 0; i < a.length; i++) sum += (2 * ma[i] * mb[i] + 6.5025) * (2 * (ab[i] - ma[i] * mb[i]) + 58.5225) / ((ma[i] ** 2 + mb[i] ** 2 + 6.5025) * (aa[i] - ma[i] ** 2 + bb[i] - mb[i] ** 2 + 58.5225));
  return sum / a.length;
}
