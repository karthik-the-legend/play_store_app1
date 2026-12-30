// The homepage's first screen: a photo really being fitted to the limit that was picked. The demonstrations further down are in demos.js.
import {$, baseName, count, el, here, icon, intake, later, Notice, openWith, px, save, size, t} from './ui.js';
import {canvas, finest, fit, open} from './image.js';

const picked = n => document.querySelector(`[name=${n}]:checked`)?.value;
let photo, made, turn = 0, urls = {}, last = 0;
const limit = () => Number(picked('limit') || $('limit-own').value.replace(/\D/g, '')) || 0;
const keep = (which, blob) => { if (urls[which]) URL.revokeObjectURL(urls[which]); return urls[which] = URL.createObjectURL(blob); };

/** The scale under the photo: how heavy it was, how heavy it is, and where the limit sits. */
function weigh(kb) {
  const most = Math.max(photo.size, kb * 1000) * 1.06, g = $('gauge').style;
  g.setProperty('--was', photo.size / most); g.setProperty('--now', (made?.size || 0) / most); g.setProperty('--max', kb * 1000 / most);
}
/** An older result is never offered for a newer choice. */
const stale = () => { turn++; made = null; $('hero-save').disabled = true; $('hero').classList.remove('fits'); };
const change = () => { stale(); show(); };
const show = later(90, async () => {
  const kb = limit();
  if (!photo || !kb) return;
  const mine = ++turn, stop = () => mine !== turn, shape = picked('shape'), c = photo.canvas;
  try {
    const [w, h] = shape === 'same' ? [c.width, c.height] : shape.split('x').map(Number);
    const part = (cw, ch) => { const s = Math.max(cw / c.width, ch / c.height), sw = cw / s, sh = ch / s; return finest(c, (c.width - sw) / 2, (c.height - sh) / 2, sw, sh, canvas(cw, ch), true); };
    const out = await fit(part, w, h, {max: kb * 1000, exact: shape !== 'same', pick: true, stop});
    if (!out || stop()) return;
    made = out.blob;
    const next = $('hero-after'); next.src = keep('after', made); await next.decode().catch(() => {});
    if (stop()) return;
    $('fit').style.setProperty('--ratio', w / h);
    $('hero-limit').textContent = $('box-limit').textContent = `${kb} KB`;
    count($('now'), last || photo.size, made.size); last = made.size;
    $('now-px').textContent = `${px(out.w, out.h)} px`;
    weigh(kb); told(t('Fits under {n} KB', {n: kb}));
    $('hero').classList.add('fits'); $('hero-save').disabled = false;
  } catch (e) { if (!stop()) failed(e); }
});
function told(text, bad) {
  const p = $('hero-ok');
  if (p.textContent === text) return;
  p.classList.toggle('bad', !!bad); p.replaceChildren(icon(bad ? 'triangle-alert' : 'check'), text);
}
function failed(e) {
  if (!(e instanceof Notice)) console.error(e);
  made = null; $('hero-save').disabled = true; $('hero').classList.remove('fits');
  told(e instanceof Notice ? e.message : t('Something went wrong with this file. Try another one.'), true);
}
async function take([file]) {
  stale();
  try {
    const next = await open(file);
    photo = next; last = 0;
    $('hero-before').src = keep('before', file);
    $('was').textContent = size(photo.size); $('was-px').textContent = `${px(photo.w, photo.h)} px`;
    $('hero-name').textContent = file.sample ? t('Sample photo') : file.name;
    change();
  } catch (e) { failed(e); }
}
for (const r of document.querySelectorAll('[name=limit],[name=shape]')) r.onchange = () => { if (r.name === 'limit') $('limit-own').value = ''; change(); };
$('limit-own').oninput = () => {
  const box = $('limit-own'); if (/\D/.test(box.value)) box.value = box.value.replace(/\D/g, '');
  const same = document.querySelector(`[name=limit][value="${box.value || 50}"]`);
  for (const r of document.querySelectorAll('[name=limit]')) r.checked = false;
  if (!box.value) same.checked = true;
  change();
};
$('hero-at').oninput = () => $('fit').style.setProperty('--at', $('hero-at').value + '%');
$('hero-pick').onclick = () => $('hero-file').click();
$('hero-save').onclick = () => made && save(made, `${baseName(photo.name)}-${limit()}kb.jpg`);
intake($('hero'), $('hero-file'), take);

/* "Choose a file": the jobs that suit it, each opening its tool with the file already in place. */
const PHOTO = [['exams.html', 'file-check', 'Check it against an exam'], ['photo.html#resize', 'scaling', 'Resize Photo'], ['photo.html#compress', 'minimize-2', 'Compress Photo'], ['photo.html#passport', 'id-card', 'Passport Size Photo'], ['photo.html#background', 'paint-bucket', 'Change Photo Background'], ['signature.html#photo', 'signature', 'Clean up a signature'], ['pdf.html#images', 'file-image', 'Image to PDF']];
const PDF = [['exams.html', 'file-check', 'Check it against an exam'], ['pdf.html#compress', 'minimize-2', 'Compress PDF'], ['pdf.html#split', 'scissors', 'Split PDF'], ['pdf.html#pictures', 'images', 'PDF to Images'], ['pdf.html#merge', 'files', 'Merge PDF']];
$('any').onclick = () => $('any-file').click();
$('any-file').onchange = () => {
  const file = $('any-file').files[0]; $('any-file').value = '';
  if (!file) return;
  const pdf = file.type === 'application/pdf' || /\.pdf$/i.test(file.name);
  $('jobs-file').textContent = `${file.name}, ${size(file.size)}`;
  $('jobs-list').replaceChildren(...(pdf ? PDF : PHOTO).map(([href, ico, name]) => el('li', {}, el('a', {href: href, onclick: e => { if (openWith(href, file)) e.preventDefault(); }}, icon(ico), el('b', {}, t(name))))));
  $('jobs').showModal();
};

// Said from here, not from the part that loads later, so it's true even if the connection goes before that part arrives.
const net = () => { $('pv-net').textContent = navigator.onLine ? t('You’re online') : t('You’re offline, and the page still works'); $('pv-net').classList.toggle('off', !navigator.onLine); };
net(); addEventListener('online', net); addEventListener('offline', net);

const begin = async part => {
  try { await (await import(`./demos.js${tries ? `?${tries}` : ''}`))[part.dataset.demo](part); } catch (e) {
    console.error(e); tries++;
    // A browser remembers a module that failed to load, so the next try asks under another address.
    const line = part.querySelector('.ok');
    if (line) { line.className = 'ok bad'; line.replaceChildren(icon('triangle-alert'), t('This part didn’t load. It will try again when you’re back online.')); }
    addEventListener('online', () => near.observe(part), {once: true});
  }
};
let tries = 0;
/* Each demonstration starts just before it scrolls into view, so the first screen never waits for them. */
const near = new IntersectionObserver(all => {
  for (const {isIntersecting, target} of all) if (isIntersecting) { near.unobserve(target); begin(target); }
}, {rootMargin: '500px'});
for (const s of document.querySelectorAll('[data-demo]')) near.observe(s);

// The page first shows a light copy of the sample. The real 93 KB file follows once everything else has loaded.
if (document.readyState !== 'complete') await new Promise(r => addEventListener('load', r, {once: true}));
if (!photo) {
  const file = await fetch(here('sample.jpg')).then(r => r.blob()).catch(() => null);
  if (file && !photo) take([Object.assign(new File([file], 'sample.jpg', {type: 'image/jpeg'}), {sample: true})]);
}
