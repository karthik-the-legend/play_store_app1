// The working demo at the top of the homepage: the real resizer, on a sample or on your own photo.
import {$, baseName, count, icon, intake, later, Notice, px, save, size, t} from './ui.js';
import {fit, open, scaled, canvas} from './image.js';

let photo, made, turn = 0, url, last = 0;
const show = later(120, async () => {
  if (!photo) return;
  const mine = ++turn, [w, h] = document.querySelector('[name=demo-px]:checked').value.split('x').map(Number), kb = +$('demo-kb').value;
  try {
    const part = (cw, ch) => { const s = Math.max(cw / photo.canvas.width, ch / photo.canvas.height), sw = cw / s, sh = ch / s; return scaled(photo.canvas, (photo.canvas.width - sw) / 2, (photo.canvas.height - sh) / 2, sw, sh, canvas(cw, ch)); };
    const out = await fit(part, w, h, {max: kb * 1000, stop: () => mine !== turn});
    if (!out || mine !== turn) return;
    made = out.blob;
    if (url) URL.revokeObjectURL(url);
    $('demo-img').src = url = URL.createObjectURL(made);
    $('demo-img').parentElement.style.setProperty('--ratio', w / h);
    $('demo-w').textContent = `${w} px`; $('demo-h').textContent = `${h} px`;
    $('demo-after').replaceChildren(`${px(w, h)}, `, count(document.createElement('span'), last || photo.size, made.size)); last = made.size;
    const ok = t('Under your {n} KB limit', {n: kb});
    if ($('demo-ok').textContent !== ok) { $('demo-ok').className = 'ok'; $('demo-ok').replaceChildren(icon('check'), ok); }
    $('demo-save').disabled = false;
  } catch (e) { failed(e); }
});
function failed(e) {
  if (!(e instanceof Notice)) console.error(e);
  $('demo-ok').className = 'ok bad'; $('demo-ok').textContent = e instanceof Notice ? e.message : t('Something went wrong with this file. Try another one.');
}
async function take([file]) {
  try {
    photo = await open(file);
    $('demo-name').textContent = file.sample ? t('Sample photo') : file.name;
    $('demo-before').textContent = `${px(photo.w, photo.h)}, ${size(photo.size)}`;
    last = 0; show();
  } catch (e) { failed(e); }
}
$('demo-kb').oninput = () => { $('demo-limit').textContent = `${$('demo-kb').value} KB`; show(); };
for (const r of document.querySelectorAll('[name=demo-px]')) r.onchange = show;
$('demo-pick').onclick = () => $('demo-file').click();
$('demo-save').onclick = () => save(made, `${baseName(photo.name)}-formkit.jpg`);
intake($('demo'), $('demo-file'), take);
take([Object.assign(new File([await (await fetch($('demo-img').src)).blob()], 'sample.jpg', {type: 'image/jpeg'}), {sample: true})]);
