// The homepage's working demonstrations. Each runs the same code as its tool, on a sample or on the visitor's own file, in this tab.
import {$, baseName, count, el, here, icon, intake, json, later, Notice, px, save, size, t} from './ui.js';
import {canvas, finest, fit, open, scaled, sheet, toBlob, TYPES, withDpi} from './image.js';

const picked = n => document.querySelector(`[name=${n}]:checked`).value;
const sample = async (path, name, type) => { const r = await fetch(here(path)); if (!r.ok) throw new Notice(t('The sample didn’t load. Check your connection, or use your own file.')); return new File([await r.blob()], name, {type}); };
const links = {};
const link = (key, blob) => { if (links[key]) URL.revokeObjectURL(links[key]); return links[key] = URL.createObjectURL(blob); };
/** Says how a demonstration went, in its own line of text. */
function say(id, text, state = 'check') { $(id).className = `ok${state === 'triangle-alert' ? ' bad' : ''}${state === 'loader-circle' ? ' busy-line' : ''}`; $(id).replaceChildren(icon(state), text); }
const trouble = (id, e) => { if (!(e instanceof Notice)) console.error(e); say(id, e instanceof Notice ? e.message : t('Something went wrong with this file. Try another one.'), 'triangle-alert'); };
const own = (zone, id, take) => { $(`${id}-pick`).onclick = () => $(`${id}-file`).click(); intake(zone, $(`${id}-file`), take, false); };

/* Paper to ink. */
export async function signature(zone) {
  const {clean, cropped} = await import('./ink.js');
  let photo, file, ink, turn = 0;
  const make = async () => {
    if (!photo) return;
    const mine = ++turn, {width: w, height: h} = photo.canvas;
    try {
      ink = clean(photo.canvas.getContext('2d').getImageData(0, 0, w, h), $('sg-ink').value / 100);
      const all = new ImageData(w, h);
      for (let i = 0; i < ink.ink.length; i++) all.data[i * 4 + 3] = ink.ink[i];
      const c = canvas(w, h); c.getContext('2d').putImageData(all, 0, 0);
      const seen = await toBlob(c, TYPES.png), just = cropped(ink);
      if (mine !== turn) return;
      if (!just) throw new Notice(t('No signature found here. Raise the ink strength, or try a clearer photo.'));
      file = await toBlob(just, TYPES.png);
      if (mine !== turn) return;
      $('sg-after').src = link('sign', seen);
      $('sg-save').disabled = false;
      say('sg-ok', t('Clear background, {px} px, {size}', {px: px(just.width, just.height), size: size(file.size)}));
    } catch (e) { if (mine === turn) { file = null; $('sg-save').disabled = true; trouble('sg-ok', e); } }
  };
  const take = async ([f]) => {
    try {
      photo = await open(f, 1600);
      if (!f.sample) $('sg-before').src = link('paper', await toBlob(photo.canvas, TYPES.jpg, .9));
      $('sg-slide').style.setProperty('--ratio', photo.canvas.width / photo.canvas.height);
      await make();
    } catch (e) { trouble('sg-ok', e); }
  };
  const soon = later(120, make);
  $('sg-ink').oninput = () => { turn++; file = null; $('sg-save').disabled = true; soon(); };
  $('sg-at').oninput = () => $('sg-slide').style.setProperty('--at', $('sg-at').value + '%');
  $('sg-save').onclick = () => file && save(file, `${photo.sample ? 'sample-signature' : baseName(photo.name)}.png`);
  own(zone, 'sg', take);
  try { const f = Object.assign(await sample('sign-paper.webp', 'signature.webp', 'image/webp'), {sample: true}); await take([f]); photo.sample = true; } catch (e) { trouble('sg-ok', e); }
}

/* A lighter PDF, with the same patch of the page enlarged before and after. */
export function compress(zone) {
  let file, made, busy;
  const patch = async (pdf, id) => {
    const page = await pdf.draw(0, 1700), w = Math.round(page.width * .52), h = Math.round(w * .56), c = $(id);
    c.width = w; c.height = h;
    c.getContext('2d').drawImage(page, page.width * .1, Math.min(page.height - h, page.height * .36), w, h, 0, 0, w, h);
  };
  const run = async () => {
    if (busy) return;
    busy = true; $('cp-run').disabled = true; $('cp-save').hidden = true; zone.classList.add('running');
    const max = picked('cp') * 1000, step = p => say('cp-ok', `${t('Compressing on your device')} (${Math.round(p * 100)}%)`, 'loader-circle');
    try {
      say('cp-ok', t('Getting the PDF tool, first time only'), 'loader-circle');
      const {openPdf, compress} = await import('./pdfs.js');
      file ||= await sample('samples/scan.pdf', 'sample-marksheet.pdf', 'application/pdf');
      const pdf = await openPdf(file), done = await compress(pdf, max, step);
      made = done.blob;
      const after = await openPdf(new File([made], 'after.pdf'));
      await Promise.all([patch(pdf, 'cp-before'), patch(after, 'cp-after')]);
      $('cp-was').textContent = size(pdf.size); count($('cp-now'), pdf.size, made.size);
      zone.classList.add('shown');
      say('cp-ok', done.way === 'same' ? t('Already under {n} KB, so nothing was changed', {n: max / 1000}) : t('{n} KB limit met, {pages} checked', {n: max / 1000, pages: after.pages === 1 ? t('1 page') : t('{n} pages', {n: after.pages})}));
      $('cp-save').hidden = false;
      pdf.close?.(); after.close?.();
    } catch (e) { zone.classList.remove('shown'); trouble('cp-ok', e); } finally { busy = false; $('cp-run').disabled = false; zone.classList.remove('running'); }
  };
  $('cp-run').onclick = run;
  $('cp-save').onclick = () => save(made, `${baseName(file.name)}-${size(made.size).replace(/\s/g, '').toLowerCase()}.pdf`);
  for (const r of document.querySelectorAll('[name=cp]')) r.onchange = () => { made = null; $('cp-save').hidden = true; zone.classList.remove('shown'); $('cp-ok').replaceChildren(); $('cp-run-text').textContent = t('Compress to {n} KB', {n: r.value}); };
  own(zone, 'cp', ([f]) => { file = f; $('cp-name').textContent = f.name; run(); });
}

/* A passport photo: the background and the print sheet. */
export async function passport() {
  const [w, h] = [413, 531], load = src => { const i = new Image(); i.src = here(src); return i.decode().then(() => { const c = canvas(i.naturalWidth, i.naturalHeight); c.getContext('2d').drawImage(i, 0, 0); return c; }); };
  let photo, person, file, turn = 0;
  const one = bg => {
    const c = canvas(w, h), g = c.getContext('2d'), from = bg === 'keep' ? photo : person, tall = Math.min(from.height, from.width * h / w), wide = tall * w / h;
    g.fillStyle = bg === 'keep' ? '#fff' : bg; g.fillRect(0, 0, w, h);
    g.drawImage(finest(from, (from.width - wide) / 2, 0, wide, tall, canvas(w, h), true), 0, 0);
    return c;
  };
  const draw = async () => {
    file = null; $('pp-save').disabled = true;
    const mine = ++turn, many = picked('pp-as') === 'sheet', pic = one(picked('pp-bg'));
    let c = pic;
    if (many) {
      const s = sheet(w, h, 8), g = (c = canvas(s.w, s.h)).getContext('2d');
      g.fillStyle = '#fff'; g.fillRect(0, 0, s.w, s.h); g.strokeStyle = '#c4c4cc';
      for (const [x, y] of s.slots) { g.drawImage(pic, x, y); g.strokeRect(x + .5, y + .5, w - 1, h - 1); }
    }
    const v = $('pp-view'), small = many ? scaled(c, 0, 0, c.width, c.height, canvas(c.width / 2, c.height / 2)) : c;
    v.width = small.width; v.height = small.height; v.getContext('2d').drawImage(small, 0, 0);
    v.parentElement.classList.toggle('many', many);
    v.setAttribute('aria-label', many ? t('Eight passport photos on one 4×6 inch sheet') : t('The sample passport photo'));
    const out = await fit(() => c, c.width, c.height, {}), blob = await withDpi(out.blob, 300);
    if (mine !== turn) return;
    file = blob; $('pp-save').disabled = false;
    say('pp-ok', many ? t('8 photos on a 4×6 inch sheet, {size}', {size: size(blob.size)}) : t('35×45 mm at 300 dpi, {size}', {size: size(blob.size)}));
  };
  for (const r of document.querySelectorAll('[name=pp-bg],[name=pp-as]')) r.onchange = () => draw().catch(e => trouble('pp-ok', e));
  $('pp-save').onclick = () => file && save(file, `sample-passport-${picked('pp-as') === 'sheet' ? 'sheet' : 'photo'}.jpg`);
  try { [photo, person] = await Promise.all([load('sample.jpg'), load('samples/person.webp')]); await draw(); } catch (e) { trouble('pp-ok', e); }
}

/* Three papers, one PDF, in the order they're put. */
export function merge(zone) {
  const list = $('mg-list'), calm = matchMedia('(prefers-reduced-motion:reduce)').matches;
  let made, busy;
  const names = () => [...list.children].map(li => li.dataset.file);
  const mark = () => [...list.children].forEach((li, i, all) => {
    li.querySelector('i').textContent = i + 1;
    const [back, on] = li.querySelectorAll('button'); back.disabled = busy || i === 0; on.disabled = busy || i === all.length - 1;
  });
  const undone = () => { made = null; $('mg-save').hidden = true; zone.classList.remove('shown'); say('mg-ok', t('Order: {names}', {names: [...list.children].map(li => li.querySelector('b').textContent).join(', ')}), 'files'); };
  list.onclick = e => {
    const b = e.target.closest('button'), li = b?.closest('li');
    if (!li) return;
    const was = new Map([...list.children].map(x => [x, x.getBoundingClientRect()])), on = b.dataset.go === '1', other = on ? li.nextElementSibling : li.previousElementSibling;
    if (!other) return;
    on ? other.after(li) : other.before(li);
    mark(); undone();
    if (!calm) for (const [x, r] of was) { const n = x.getBoundingClientRect(); if (n.left !== r.left || n.top !== r.top) x.animate([{translate: `${r.left - n.left}px ${r.top - n.top}px`}, {translate: '0 0'}], {duration: 320, easing: 'cubic-bezier(.3,1.2,.5,1)'}); }
    (b.disabled ? li.querySelector('button:not(:disabled)') : b).focus();
  };
  $('mg-run').onclick = async () => {
    if (busy) return;
    busy = true; $('mg-run').disabled = true; mark();
    try {
      say('mg-ok', t('Getting the PDF tool, first time only'), 'loader-circle');
      const {merge, openPdf} = await import('./pdfs.js'), order = names();
      const pdfs = await Promise.all(order.map(async n => openPdf(await sample(`samples/${n}.pdf`, `${n}.pdf`, 'application/pdf'))));
      made = await merge(pdfs);
      const check = await openPdf(new File([made], 'merged.pdf')), views = [];
      for (let i = 0; i < check.pages; i++) views.push(await check.draw(i, 420));
      $('mg-pages').replaceChildren(...views);
      zone.classList.add('shown'); $('mg-save').hidden = false;
      say('mg-ok', t('One PDF, {n} pages, {size}', {n: check.pages, size: size(made.size)}));
      for (const p of [...pdfs, check]) p.close?.();
    } catch (e) { trouble('mg-ok', e); } finally { busy = false; $('mg-run').disabled = false; mark(); }
  };
  $('mg-save').onclick = () => made && save(made, 'merged-sample.pdf');
  mark();
}

/* One file against one notice, then put right. */
export async function exam(zone) {
  const [prep, rules, words] = await Promise.all([import('./prepare.js'), json('rules.json'), json('en.json')]);
  let file, info, mine = 0, made;
  const first = () => rules.exams.find(e => e.app === $('ex-body').value), all = () => rules.files[first().files].filter(r => r.id === 'photo' || r.id === 'signature'), rule = () => all().find(r => r.id === $('ex-file-kind').value);
  const kb = r => r.kb[0] ? t(words.kbRange, {min: r.kb[0], max: r.kb[1]}) : t(words.kbMax, {max: r.kb[1]});
  const value = {
    size: (r, i) => `${size(i.size)}, ${t(words.needs, {rule: kb(r)})}`,
    format: (r, i) => `${i.type.toUpperCase()}, ${t(words.needs, {rule: r.format.toUpperCase()})}`,
    pixels: (r, i) => `${px(i.w, i.h)}, ${r.px.preferred ? t(words.prefers, {rule: px(...r.px.min)}) : t(words.needs, {rule: r.px.max ? t(words.pxRange, {min: r.px.min[0], max: r.px.max[0]}) : t(words.pxMin, {w: r.px.min[0], h: r.px.min[1]})})}`,
    damaged: (r, i) => i.damaged ? words.damaged : words.whole,
    sideways: (r, i) => i.turn > 1 ? words.sideways : words.upright,
    name: r => t('Should be named {name}', {name: r.named}),
  };
  const MARK = {pass: 'check', fail: 'x', risk: 'triangle-alert', note: 'eye'};
  const kinds = () => { const was = $('ex-file-kind').value; $('ex-file-kind').replaceChildren(...all().map(r => el('option', {value: r.id}, words.files[r.id]))); if (all().some(r => r.id === was)) $('ex-file-kind').value = was; };
  const judge = async (blob, turn) => {
    const read = await prep.measure(blob);
    if (turn !== mine) return;
    info = read;
    const lines = prep.report(rule(), info), ok = prep.good(lines), bad = lines.filter(l => l.state === 'fail').length, e = first();
    $('ex-lines').replaceChildren(...lines.map(l => el('li', {className: l.state}, icon(MARK[l.state]), el('b', {}, words.checks[l.what]), el('span', {}, value[l.what]?.(rule(), info) || words[l.state]), el('em', {}, l.state === 'pass' ? words.pass : l.state === 'note' ? words.note : l.state === 'risk' ? words.risk : words.fail))));
    $('ex-pic').src = link('exam', blob);
    say('ex-ok', ok ? words.ready : bad === 1 ? words.problem : bad ? t(words.problems, {n: bad}) : words.maybe, ok ? 'check' : 'triangle-alert');
    $('ex-fix').hidden = ok || !prep.wayToFix(rule(), info, lines); $('ex-save').hidden = !(made && ok);
    zone.classList.toggle('passed', ok);
    $('ex-source').replaceChildren(t('Compared with '), el('a', {href: e.notice.url, target: '_blank', rel: 'noopener'}, e.notice.title), `. ${e.verified.confirmed ? t(words.confirmed, {date: day(e.verified.confirmed)}) : t(words.unconfirmed, {date: day(e.verified.read)})}`);
    $('ex-eye').replaceChildren(el('b', {}, words.eye), ` ${rule().must.map(k => words.eyes[k]).join(words.stop)}.`);
    $('ex-all').href = `exams.html#${e.id}`;
  };
  const day = d => new Date(d + 'T00:00Z').toLocaleDateString('en-IN', {timeZone: 'UTC', day: 'numeric', month: 'short', year: 'numeric'});
  const samples = {};
  const start = async () => {
    const turn = ++mine; made = null;
    $('ex-fix').hidden = $('ex-save').hidden = true; zone.classList.remove('passed'); say('ex-ok', words.checking, 'loader-circle');
    try {
      const kind = $('ex-file-kind').value;
      if (!file) {
        samples[kind] ||= kind === 'photo' ? await sample('sample.jpg', 'photo.jpg', 'image/jpeg') : await (async () => { const p = await open(await sample('sign-paper.webp', 's.webp', 'image/webp')); return new File([await toBlob(p.canvas, TYPES.jpg, .92)], 'signature.jpg', {type: 'image/jpeg'}); })();
        if (turn !== mine) return;
        $('ex-name').textContent = kind === 'photo' ? t('Sample photo') : t('Sample signature');
      } else $('ex-name').textContent = file.name;
      await judge(file || samples[kind], turn);
    } catch (e) { if (turn === mine) trouble('ex-ok', e); }
  };
  $('ex-fix').onclick = async () => {
    const r = rule(), way = r.id === 'signature' ? 'ink' : 'picture', turn = mine, from = file || samples[r.id];
    $('ex-fix').disabled = true; say('ex-ok', words.fixing, 'loader-circle');
    try {
      const photo = await prep.load(from, way), out = await prep.makePicture(r, {way, photo, view: prep.middle(photo), area: [[0, 0], [1, 0], [1, 1], [0, 1]], clean: true, strength: .5}, () => turn !== mine);
      if (!out || turn !== mine) return;
      made = new File([out.blob], `${r.named || r.id}.jpg`, {type: out.blob.type});
      await judge(made, turn);
    } catch (e) { trouble('ex-ok', e); } finally { $('ex-fix').disabled = false; }
  };
  $('ex-save').onclick = () => made && save(made, made.name);
  $('ex-body').onchange = () => { kinds(); start(); };
  $('ex-file-kind').onchange = () => { file = null; start(); };
  own(zone, 'ex', ([f]) => { file = f; start(); });
  kinds(); await start();
}

/* What this page has really asked for, counted by the browser itself. */
export function privacy(zone) {
  const seen = () => {
    const all = performance.getEntriesByType('resource').filter(r => /^https?:/.test(r.name)), other = all.filter(r => new URL(r.name).origin !== location.origin).length;
    $('pv-mine').textContent = all.length - other + 1; $('pv-other').textContent = other;
    zone.classList.toggle('offline', !navigator.onLine);
  };
  new PerformanceObserver(seen).observe({type: 'resource'});
  addEventListener('online', seen); addEventListener('offline', seen);
  seen();
}
