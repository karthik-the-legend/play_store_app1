import {$, baseName, intake, later, Notice, px, save, size, t, tabs} from './ui.js';
import {canvas, fit, open} from './image.js';
import {clean, cropped, fromAlpha} from './ink.js';
import {corners, handedOver, limits, number, outcome, put, ruleFor, wire, wrong} from './form.js';

let tool, photo, area, lines = [], made, turn = 0, url, ruled, name = 'signature';
const clear = () => document.querySelector('[name=bg]:checked').value === 'clear';

function ink() {
  if (tool === 'draw') { if (!lines.length) return null; const p = $('ink-pad'); return cropped(fromAlpha(p.getContext('2d').getImageData(0, 0, p.width, p.height))); }
  if (!photo) return null;
  const c = photo.canvas, x = Math.round(area[0][0] * c.width), y = Math.round(area[0][1] * c.height), w = Math.max(8, Math.round((area[2][0] - area[0][0]) * c.width)), h = Math.max(8, Math.round((area[2][1] - area[0][1]) * c.height));
  const found = cropped(clean(c.getContext('2d').getImageData(x, y, w, h), $('ink').value / 100));
  if (!found) throw new Notice(t('No signature found here. Move the corners, or raise the ink strength.'));
  return found;
}

async function make() {
  const mine = ++turn, stop = () => mine !== turn;
  made = null; outcome(null); wrong();
  try {
    const s = ink();
    $('done').hidden = !s;
    if (!s) return;
    let w = number('w'), h = number('h');
    if (!w && !h) [w, h] = [s.width, s.height]; else if (!w) w = Math.round(h * s.width / s.height); else if (!h) h = Math.round(w * s.height / s.width);
    const draw = (cw, ch) => {
      const c = canvas(cw, ch), g = c.getContext('2d'), k = Math.min(cw / s.width, ch / s.height), dw = s.width * k, dh = s.height * k;
      if (!clear()) { g.fillStyle = '#fff'; g.fillRect(0, 0, cw, ch); }
      let from = s;
      while (from.width > dw * 2.2) { const half = canvas(from.width / 2, from.height / 2), q = half.getContext('2d'); q.imageSmoothingQuality = 'high'; q.drawImage(from, 0, 0, half.width, half.height); from = half; }
      g.imageSmoothingQuality = 'high'; g.drawImage(from, (cw - dw) / 2, (ch - dh) / 2, dw, dh);
      return c;
    };
    const {max, min} = limits(), out = await fit(draw, w, h, {format: $('format').value, max, min, exact: !!(number('w') || number('h')), stop});
    if (!out || stop()) return;
    made = out.blob;
    if (url) URL.revokeObjectURL(url);
    $('result').src = url = URL.createObjectURL(made);
    $('done').classList.toggle('clear', clear());
    const dims = `${px(out.w, out.h)} px`;
    $('after').textContent = `${dims}, ${size(made.size)}`;
    outcome(made, dims, max, number('min') ? min : 0);
  } catch (e) { if (!stop()) { wrong(e); $('done').hidden = true; } }
}
const soon = later(220, make);
const update = () => { turn++; $('save').disabled = true; soon(); };

async function take([file]) {
  if (tool === 'draw') { location.hash = '#photo'; }
  try { photo = await open(file, 1600); } catch (e) { return wrong(e); }
  name = baseName(photo.name); area = [[0, 0], [1, 0], [1, 1], [0, 1]];
  $('drop').hidden = true; $('work').hidden = false;
  photo.canvas.setAttribute('role', 'img'); photo.canvas.setAttribute('aria-label', t('Your photo'));
  corners($('crop'), photo.canvas, area, {rect: true, change: p => { area = p; update(); }});
  update();
}

/* Drawing: points are joined with curves, and a faster stroke is a little thinner, like a pen. */
const pad = $('ink-pad'), g = pad.getContext('2d', {willReadFrequently: true});
function redraw() {
  g.clearRect(0, 0, pad.width, pad.height);
  for (const l of lines) for (let i = 0; i < l.p.length; i++) stroke(l, i);
  $('pad').classList.toggle('used', lines.length > 0);
  $('undo').disabled = $('wipe').disabled = !lines.length;
}
function stroke({p, nib}, i) {
  const s = pad.width, at = q => [q[0] * s, q[1] * s], a = at(p[Math.max(0, i - 2)]), b = at(p[Math.max(0, i - 1)]), c = at(p[i]), w = nib * s / 700;
  if (!i) { p[0].w = w; g.beginPath(); g.arc(...c, w * .55, 0, 7); g.fill(); return; }
  const speed = Math.hypot(c[0] - b[0], c[1] - b[1]) / s * 40;
  p[i].w = p[i - 1].w * .75 + w * Math.max(.55, 1.15 - speed * .35) * .25;
  g.lineWidth = p[i].w; g.lineCap = g.lineJoin = 'round';
  g.beginPath(); g.moveTo((a[0] + b[0]) / 2, (a[1] + b[1]) / 2); g.quadraticCurveTo(...b, (b[0] + c[0]) / 2, (b[1] + c[1]) / 2); g.stroke();
}
function fitPad() { const w = Math.round(pad.clientWidth * Math.max(2, devicePixelRatio)); if (w && w !== pad.width) { pad.width = w; pad.height = Math.round(w * pad.clientHeight / pad.clientWidth); redraw(); } }
const spot = e => { const r = pad.getBoundingClientRect(); return [(e.clientX - r.left) / r.width, (e.clientY - r.top) / r.width]; };
pad.onpointerdown = e => {
  if (e.button) return;
  e.preventDefault(); pad.setPointerCapture(e.pointerId);
  const l = {p: [spot(e)], nib: +$('nib').value}; lines.push(l); stroke(l, 0); $('pad').classList.add('used');
  pad.onpointermove = m => { for (const q of m.getCoalescedEvents?.().length ? m.getCoalescedEvents() : [m]) { const n = spot(q), o = l.p.at(-1); if (Math.hypot(n[0] - o[0], n[1] - o[1]) > .002) { l.p.push(n); stroke(l, l.p.length - 1); } } };
};
pad.onpointerup = pad.onpointercancel = () => { if (pad.onpointermove) { pad.onpointermove = null; redraw(); update(); } };
$('undo').onclick = () => { lines.pop(); redraw(); update(); };
$('wipe').onclick = () => { lines = []; redraw(); update(); };
new ResizeObserver(fitPad).observe(pad);

wire(id => {
  if (id === 'nib') { for (const l of lines) l.nib = +$('nib').value; redraw(); }
  if (id === 'bg' && clear()) $('format').value = 'png';
  if (id === 'format' && $('format').value === 'jpg' && clear()) document.querySelector('[name=bg][value=white]').checked = true;
  update();
});
intake($('stage'), $('file'), take);
$('camera').addEventListener('change', () => { const f = [...$('camera').files]; $('camera').value = ''; if (f.length) take(f); });
$('choose').onclick = $('again').onclick = () => $('file').click();
$('snap').onclick = () => $('camera').click();
$('save').onclick = () => made && save(made, `${ruled ? ruled.id : tool === 'draw' ? 'signature' : name + '-formkit'}.${made.type === 'image/png' ? 'png' : 'jpg'}`);

ruled = await ruleFor().catch(() => null);
if (ruled) { put('kb', ruled.max); put('min', ruled.min); if (ruled.px) { put('w', ruled.px.make[0]); put('h', ruled.px.make[1]); } }
tabs(now => {
  tool = now;
  if (tool === 'remove' && !ruled) { document.querySelector('[name=bg][value=clear]').checked = true; $('format').value = 'png'; }
  if (tool === 'photo' && !ruled) { document.querySelector('[name=bg][value=white]').checked = true; $('format').value = 'jpg'; }
  $('drop').hidden = !!photo; $('work').hidden = tool === 'draw' || !photo;
  if (tool === 'draw') fitPad();
  update();
});
handedOver(take);
