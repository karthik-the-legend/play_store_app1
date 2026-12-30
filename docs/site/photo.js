import {$, baseName, el, intake, later, Notice, pause, px, save, size, t, tabs} from './ui.js';
import {canvas, finest, fit, open, scaled, sheet, verify, withDpi} from './image.js';
import {afterwards, handedOver, limits, number, outcome, preset, put, ruleFor, wire, wrong} from './form.js';

const MM = 300 / 25.4, GUIDE = {'35x45': [4 / 45, 38 / 45], '50.8x50.8': [.096, .69], '51x51': [.096, .69]};
let rule, forced, tool, photo, cut, view, made, name, turn = 0, url, fixedName;

const printed = () => tool === 'passport' || tool === 'sheet';
const chosen = n => document.querySelector(`[name=${n}]:checked`).value;
const backdrop = () => { const v = tool === 'resize' || tool === 'compress' ? 'keep' : chosen('bg'); return v === 'custom' ? $('tone').value : v; };
const format = () => tool === 'passport' ? backdrop() === 'clear' ? 'png' : 'jpg' : $('format').value;

function shape() {
  if (printed()) return $('preset').value.split('x').map(mm => Math.round(mm * MM));
  if (tool === 'resize') return [number('w') || photo.canvas.width, number('h') || photo.canvas.height].map(n => Math.min(8000, n));
  return [photo.canvas.width, photo.canvas.height];
}

/** The part of the photo behind a w×h frame, in photo pixels. */
function region(w, h) {
  const W = photo.canvas.width, H = photo.canvas.height, r = w / h, tall = Math.min(H, W / r) / view.zoom, wide = tall * r, free = cut && backdrop() !== 'keep';
  const hold = (c, part, all) => free || part >= all ? free ? c : all / 2 : Math.min(all - part / 2, Math.max(part / 2, c));
  view.x = hold(view.x, wide, W); view.y = hold(view.y, tall, H);
  return [view.x - wide / 2, view.y - tall / 2, wide, tall];
}
/** quick is for the preview. A file to save is drawn again from the photo itself, with the finest scaling. */
function paint(w, h, quick) {
  const c = canvas(w, h), g = c.getContext('2d'), bg = backdrop(), from = cut && bg !== 'keep' ? cut : photo.canvas, [x, y, sw, sh] = region(w, h);
  if (bg !== 'clear' || format() === 'jpg') { g.fillStyle = bg.startsWith('#') ? bg : '#fff'; if (bg !== 'keep' || format() === 'jpg') g.fillRect(0, 0, w, h); }
  // Moved past the photo's edge, only the part that exists is drawn and the backdrop fills the rest.
  const x0 = Math.max(0, x), y0 = Math.max(0, y), x1 = Math.min(from.width, x + sw), y1 = Math.min(from.height, y + sh), k = w / sw;
  // Placed on whole pixels, so nothing softens it a second time.
  if (x1 > x0 && y1 > y0) g.drawImage((quick ? scaled : finest)(from, x0, y0, x1 - x0, y1 - y0, canvas((x1 - x0) * k, (y1 - y0) * k), true), Math.round((x0 - x) * k), Math.round((y0 - y) * k));
  return c;
}
function printSheet(w, h, count, quick) {
  const s = sheet(w, h, count), c = canvas(s.w, s.h), g = c.getContext('2d'), one = paint(w, h, quick);
  g.fillStyle = '#fff'; g.fillRect(0, 0, s.w, s.h);
  g.strokeStyle = '#c4c4cc';
  for (const [x, y] of s.slots) { g.drawImage(one, x, y); g.strokeRect(x + .5, y + .5, w - 1, h - 1); }
  return c;
}

function preview() {
  if (!photo) return;
  const [w, h] = shape(), s = Math.min(1, 900 / Math.max(w, h));
  const c = tool === 'sheet' ? printSheet(w, h, +$('count').value, true) : paint(Math.max(1, Math.round(w * s)), Math.max(1, Math.round(h * s)), true);
  $('view').width = c.width; $('view').height = c.height; $('view').getContext('2d').drawImage(c, 0, 0);
  $('frame').style.setProperty('--ratio', c.width / c.height);
  $('frame').classList.toggle('clear', backdrop() === 'clear' && !!cut);
  $('result').hidden = true;
  const g = GUIDE[$('preset').value], e = $('head').firstElementChild;
  $('head').toggleAttribute('hidden', tool !== 'passport');
  e.setAttribute('cx', 50); e.setAttribute('cy', (g[0] + g[1]) * 50); e.setAttribute('ry', (g[1] - g[0]) * 50); e.setAttribute('rx', (g[1] - g[0]) * 50 * .74 * h / w);
}

async function make() {
  if (!photo) return;
  const mine = ++turn, stop = () => mine !== turn;
  made = null; outcome(null); wrong();
  try {
    if (!cut && !['keep'].includes(backdrop())) { if (!await separate() || stop()) return; preview(); }
    const [w, h] = shape(), {max, min} = tool === 'sheet' ? {max: Infinity, min: 0} : limits();
    if (number('min') && max < Infinity && min > max) throw new Notice(t('The smallest size must be below the limit.'));
    if (tool === 'compress' && max === Infinity) { $('after').textContent = t('Set a file size limit'); return; }
    let out, dims, note = '';
    if (tool === 'sheet') {
      const c = printSheet(w, h, +$('count').value);
      out = await fit(() => c, c.width, c.height, {});
      out.blob = await withDpi(out.blob, 300); await verify(out.blob, 'jpg', out.w, out.h, {drawn: c}); dims = t('4×6 inch, 300 dpi');
      if (chosen('as') === 'pdf') {
        const {PDFDocument} = await (await import('./pdfs.js')).lib(), doc = await PDFDocument.create(), size = [c.width * .24, c.height * .24];
        doc.addPage(size).drawImage(await doc.embedJpg(await out.blob.arrayBuffer()), {x: 0, y: 0, width: size[0], height: size[1]});
        out.shown = out.blob; out.blob = new Blob([await doc.save()], {type: 'application/pdf'});
      }
    } else {
      out = await fit((cw, ch) => paint(cw, ch), w, h, {format: format(), max, min, pick: true, exact: tool === 'resize' || tool === 'passport' || (tool === 'compress' && $('exact').checked), stop,
        // Typed or printed sizes are kept, unless the notice only prefers its size. Then the same shape, larger, is the honest way up to its minimum.
        growTo: tool === 'compress' ? [w * 3, h * 3] : tool === 'resize' && rule?.px?.preferred ? [w * 3, h * 3] : tool === 'resize' && rule && !rule.px ? [w * 3, h * 3] : null});
      if (!out) return;
      if (tool === 'passport' && format() === 'jpg') { out.blob = await withDpi(out.blob, 300); await verify(out.blob, 'jpg', out.w, out.h, {max, min, drawn: out.drawn}); }
      dims = `${px(out.w, out.h)} px`;
      if (out.enlarged) note = t('Made larger in the same shape to reach the smallest size. No blank data was added.');
    }
    if (stop()) return;
    made = out.blob;
    if (url) URL.revokeObjectURL(url);
    url = URL.createObjectURL(out.shown || made);
    const img = $('result'); img.src = url;
    await img.decode().catch(() => {});
    if (stop()) return;
    img.hidden = false;
    $('after').textContent = `${dims}, ${size(made.size)}`;
    if (note) $('after').append(el('small', {}, note));
    else if (tool === 'resize' && (out.w > photo.w || out.h > photo.h)) $('after').append(el('small', {}, t('Bigger than the original, so it may look soft.')));
    outcome(made, dims, max, number('min') ? min : 0, photo.size);
  } catch (e) { if (!stop()) { wrong(e); $('after').textContent = '–'; } }
}
// A see-through background needs PNG. The format goes back to JPG once it isn't needed.
function seeThrough() {
  const on = backdrop() === 'clear';
  if (on && $('format').value === 'jpg') { $('format').value = 'png'; forced = true; } else if (!on && forced) { $('format').value = 'jpg'; forced = false; }
}
const soon = later(300, make);
const update = () => { preview(); turn++; $('save').disabled = true; soon(); };

/** Finds the person once per photo. */
async function separate() {
  const mine = photo, busy = $('busy');
  busy.hidden = false; busy.textContent = t('Getting the background tool, about 4 MB, first time only');
  try {
    const {cutout, prepare} = await import('./cutout.js');
    await prepare(p => { busy.textContent = `${t('Getting the background tool, about 4 MB, first time only')} (${Math.round(p * 100)}%)`; });
    busy.textContent = t('Finding the person'); await pause();
    await new Promise(r => requestAnimationFrame(() => setTimeout(r, 30)));
    const s = Math.min(1, 2000 / Math.max(mine.canvas.width, mine.canvas.height));
    if (s < 1) { mine.canvas = scaled(mine.canvas, 0, 0, mine.canvas.width, mine.canvas.height, canvas(mine.canvas.width * s, mine.canvas.height * s)); view.x *= s; view.y *= s; }
    const done = await cutout(mine.canvas);
    if (mine !== photo) return false;
    cut = done; $('zoom').min = 50;
    return true;
  } finally { busy.hidden = true; }
}

async function take([file]) {
  wrong();
  try { photo = await open(file); } catch (e) { return wrong(e); }
  cut = null; $('zoom').min = 100; name = baseName(photo.name);
  view = {x: photo.canvas.width / 2, y: photo.canvas.height / 2, zoom: 1}; $('zoom').value = 100;
  $('drop').hidden = true; $('work').hidden = false;
  if (!fixedName) { put('w', photo.canvas.width); put('h', photo.canvas.height); }
  $('before').textContent = `${px(photo.w, photo.h)} px, ${size(photo.size)}`;
  $('after').textContent = '–';
  update();
}

function counts() {
  const [w, h] = $('preset').value.split('x').map(mm => Math.round(mm * MM)), {most} = sheet(w, h), was = +$('count').value, all = [1, 2, 4, 6, 8, 10, 12].filter(n => n <= most);
  $('count').replaceChildren(...all.map(n => el('option', {value: n}, String(n))));
  $('count').value = all.includes(was) ? was : all.at(-1);
}

wire(id => {
  if ((id === 'w' || id === 'h') && photo && $('lock').checked && number(id)) {
    const r = photo.canvas.width / photo.canvas.height;
    id === 'w' ? put('h', Math.max(1, Math.round(number('w') / r))) : put('w', Math.max(1, Math.round(number('h') * r)));
  }
  if (id === 'lock' && photo && $('lock').checked && number('w')) put('h', Math.max(1, Math.round(number('w') * photo.canvas.height / photo.canvas.width)));
  if (id === 'preset') counts();
  if (id === 'bg') { $('colour').hidden = chosen('bg') !== 'custom'; seeThrough(); }
  if (id === 'format') forced = false;
  if (id === 'format' && $('format').value === 'jpg' && chosen('bg') === 'clear') document.querySelector('[name=bg][value="#ffffff"]').checked = true;
  if (photo) update();
});
counts();

intake($('stage'), $('file'), take);
$('camera').addEventListener('change', () => { const f = [...$('camera').files]; $('camera').value = ''; if (f.length) take(f); });
$('choose').onclick = $('again').onclick = () => $('file').click();
$('snap').onclick = () => $('camera').click();
$('save').onclick = () => {
  if (!made) return;
  const ext = made.type === 'application/pdf' ? 'pdf' : {'image/png': 'png', 'image/webp': 'webp'}[made.type] || 'jpg';
  save(made, `${fixedName && tool === 'resize' ? fixedName : `${name}-${tool === 'sheet' ? '4x6' : 'formkit'}`}.${ext}`);
};

const frame = $('frame');
const nudge = (dx, dy) => { const [w, h] = shape(), [, , wide] = region(w, h), k = wide / frame.clientWidth; view.x -= dx * k; view.y -= dy * k; update(); };
const zoomTo = z => { view.zoom = Math.min(4, Math.max(cut && backdrop() !== 'keep' ? .5 : 1, z)); $('zoom').value = view.zoom * 100; update(); };
frame.onpointerdown = e => { if (tool === 'sheet') return; frame.setPointerCapture(e.pointerId); let at = [e.clientX, e.clientY]; frame.onpointermove = m => { nudge(m.clientX - at[0], m.clientY - at[1]); at = [m.clientX, m.clientY]; }; };
frame.onpointerup = frame.onpointercancel = () => { frame.onpointermove = null; };
frame.onkeydown = e => {
  if (tool === 'sheet') return;
  const k = {ArrowLeft: [-8, 0], ArrowRight: [8, 0], ArrowUp: [0, -8], ArrowDown: [0, 8]}[e.key];
  if (k) { e.preventDefault(); nudge(...k); } else if (e.key === '+' || e.key === '=') zoomTo(view.zoom * 1.05); else if (e.key === '-') zoomTo(view.zoom / 1.05);
};
$('zoom').oninput = () => zoomTo($('zoom').value / 100);

rule = await ruleFor().catch(() => null);
function filled() {
  fixedName = rule.id; put('kb', rule.max); put('min', rule.min); $('lock').checked = false; $('format').value = rule.format;
  if (rule.px) { put('w', rule.px.make[0]); put('h', rule.px.make[1]); }
}
const given = () => { if (preset.kb) put('kb', preset.kb); if (preset.bg) document.querySelector(`[name=bg][value="${preset.bg}"]`).checked = true; };
rule ? filled() : given();
tabs(now => {
  tool = now;
  $('zoombox').hidden = tool === 'sheet';
  if (tool === 'compress' && !$('kb').value) put('kb', 50);
  if ((tool === 'background' || tool === 'passport') && chosen('bg') === 'keep' && tool === 'background') { document.querySelector('[name=bg][value="#ffffff"]').checked = true; }
  seeThrough();
  if (photo) update();
});
afterwards({
  reset() { forced = false; if (rule) filled(); else if (photo) { put('w', photo.canvas.width); put('h', photo.canvas.height); } if (tool === 'compress' && !rule) put('kb', 50); if (!rule) given(); if (tool === 'background') document.querySelector('[name=bg][value="#ffffff"]').checked = true; $('colour').hidden = true; counts(); if (photo) { view = {x: photo.canvas.width / 2, y: photo.canvas.height / 2, zoom: 1}; $('zoom').value = 100; update(); } },
  fresh() { turn++; photo = cut = made = null; $('work').hidden = true; $('drop').hidden = false; },
});
handedOver(take);
