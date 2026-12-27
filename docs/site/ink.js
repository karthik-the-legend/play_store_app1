// Lifts a signature off its paper. A port of the app's SignatureCleaner: each pixel is compared with the paper
// around it, so shadows and off-white paper drop out, then specks, ruled lines and paper edges are removed.
export function clean(image, strength) {
  const {width: W, height: H, data} = image, S = W + 1, n = W * H;
  const gray = new Uint8Array(n), sums = new Float64Array(S * (H + 1));
  for (let i = 0; i < n; i++) gray[i] = (data[i * 4] * 77 + data[i * 4 + 1] * 150 + data[i * 4 + 2] * 29) >> 8;
  for (let y = 0; y < H; y++) for (let x = 0, row = 0; x < W; x++) { row += gray[y * W + x]; sums[(y + 1) * S + x + 1] = sums[y * S + x + 1] + row; }
  const R = Math.max(8, Math.floor(Math.max(W, H) / 24)), limit = 1 - (.35 + (.08 - .35) * strength), ink = new Uint8ClampedArray(n);
  for (let y = 0; y < H; y++) {
    const top = Math.max(0, y - R), bottom = Math.min(H, y + R + 1);
    for (let x = 0; x < W; x++) {
      const l = Math.max(0, x - R), r = Math.min(W, x + R + 1);
      const mean = Math.max(1, (sums[bottom * S + r] - sums[top * S + r] - sums[bottom * S + l] + sums[top * S + l]) / ((r - l) * (bottom - top)));
      ink[y * W + x] = (limit - gray[y * W + x] / mean) / .1 * 255;
    }
  }
  tidy(ink, W, H, R);
  return {w: W, h: H, ink: strength >= .75 ? thicken(ink, W, H) : ink};
}

function tidy(ink, W, H, R) {
  const seen = new Uint8Array(W * H), stack = new Int32Array(W * H), members = new Int32Array(W * H), least = Math.max(6, Math.floor(W * H / 1e5));
  for (let start = 0; start < W * H; start++) {
    if (seen[start] || !ink[start]) continue;
    let depth = 0, count = 0, x0 = W, y0 = H, x1 = -1, y1 = -1;
    stack[depth++] = start; seen[start] = 1;
    while (depth) {
      const i = stack[--depth], x = i % W, y = (i - x) / W;
      members[count++] = i;
      if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y;
      for (let ny = Math.max(0, y - 1); ny <= Math.min(H - 1, y + 1); ny++) for (let nx = Math.max(0, x - 1); nx <= Math.min(W - 1, x + 1); nx++) {
        const k = ny * W + nx;
        if (!seen[k] && ink[k]) { seen[k] = 1; stack[depth++] = k; }
      }
    }
    const w = x1 - x0 + 1, h = y1 - y0 + 1;
    const rule = (w >= W * .8 && h <= Math.max(3, H * .03)) || (h >= H * .8 && w <= Math.max(3, W * .03));
    const band = (y0 === 0 && y1 === H - 1 && w <= R * 3) || (x0 === 0 && x1 === W - 1 && h <= R * 3);
    const border = (x0 === 0 || y0 === 0 || x1 === W - 1 || y1 === H - 1) && (w >= W * .6 || h >= H * .6) && count / (w * h) < .3;
    if (count < least || rule || band || border) for (let k = 0; k < count; k++) ink[members[k]] = 0;
  }
}

function thicken(ink, W, H) {
  const out = new Uint8ClampedArray(ink.length);
  for (let y = 0; y < H; y++) for (let x = 0; x < W; x++) {
    let most = 0;
    for (let ny = Math.max(0, y - 1); ny <= Math.min(H - 1, y + 1); ny++) for (let nx = Math.max(0, x - 1); nx <= Math.min(W - 1, x + 1); nx++) if (ink[ny * W + nx] > most) most = ink[ny * W + nx];
    out[y * W + x] = most;
  }
  return out;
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
