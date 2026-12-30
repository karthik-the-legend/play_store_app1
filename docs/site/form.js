// The settings fields the workspaces share, and opening a workspace from the exam check with its rule filled in.
import {$, count, el, handBack, icon, json, Notice, size, t} from './ui.js';
export {handedOver} from './ui.js';

export const number = id => { const v = $(id)?.value.trim(); return v ? Number(v.replace(/[^\d.]/g, '')) || 0 : 0; };
/** A KB field as bytes. Limits use 1,000 and minimums 1,024, so a file suits sites that count either way. */
export const limits = () => ({max: number('kb') ? number('kb') * 1000 : Infinity, min: number('min') * 1024});

export function wire(change) {
  for (const box of document.querySelectorAll('.chips')) {
    const input = $(box.dataset.target), mark = () => { for (const b of box.children) b.setAttribute('aria-pressed', b.dataset.value === input.value.trim()); };
    box.addEventListener('click', e => { const b = e.target.closest('button'); if (b) { input.value = b.dataset.value; mark(); change('kb'); } });
    input.addEventListener('input', mark);
    input.addEventListener('formkit', mark);
    mark();
  }
  // Digits only, so a stray letter can't quietly turn a limit off.
  $('panel').addEventListener('input', e => { if (e.target.inputMode === 'numeric' && /\D/.test(e.target.value)) e.target.value = e.target.value.replace(/\D/g, ''); }, true);
  $('panel').addEventListener('input', e => change(e.target.id || e.target.name));
  $('panel').addEventListener('submit', e => e.preventDefault());
}
const fields = () => [...$('panel').querySelectorAll('input,select')].filter(n => n.type !== 'file');
/** "Reset settings" goes back to how the page opened. "Start another" is offered once a file is saved. */
export function afterwards({reset, fresh}) {
  $('defaults').onclick = () => { $('panel').reset(); for (const n of fields()) if (n.type === 'text') n.dispatchEvent(new Event('formkit')); reset(); };
  $('save').addEventListener('click', () => { $('another').hidden = false; });
  $('another').onclick = () => { $('another').hidden = true; fresh(); wrong(); outcome(null); $('stage').scrollIntoView({block: 'nearest'}); $('choose')?.focus({preventScroll: true}); };
}
/** What a page about one job starts with, such as {"kb": 20}. */
export const preset = JSON.parse(document.querySelector('.desk')?.dataset.set || '{}');
export const put = (id, value) => { $(id).value = value ?? ''; $(id).dispatchEvent(new Event('formkit')); };
export const wrong = e => { if (e && !(e instanceof Notice)) console.error(e); $('wrong').textContent = !e ? '' : e instanceof Notice ? e.message : t('Something went wrong with this file. Try another one.'); };

/** What the finished file is, beside the download button. */
/** [from] is the size before. The number counts down from it once, then from whatever was last on screen. */
let was = {};
export function outcome(blob, dims, max, min, from = 0) {
  $('another').hidden = true;
  if (!blob) { $('outcome').replaceChildren(); $('save').disabled = true; return; }
  const ok = max < Infinity ? t('Under your {n} KB limit', {n: max / 1000}) : t('Ready');
  const start = was.from === from ? was.now : from;
  was = {from, now: blob.size};
  $('outcome').replaceChildren(count(el('b'), start, blob.size), dims ? el('span', {}, dims) : '', el('em', {}, icon('check'), !min ? ok : max < Infinity ? t('Between {a} and {b} KB', {a: Math.round(min / 1024), b: max / 1000}) : t('At least {n} KB', {n: Math.round(min / 1024)})));
  $('save').disabled = false;
}

/** ?for=ibps-clerk-2026/photo fills in that rule. The numbers come only from rules.json. */
export async function ruleFor() {
  const want = new URLSearchParams(location.search).get('for');
  if (!want) return null;
  const [id, file] = want.split('/');
  const [rules, words] = await Promise.all([json('rules.json'), json('en.json')]);
  const exam = rules.exams.find(e => e.id === id), rule = exam && rules.files[exam.files].find(f => f.id === file);
  if (!rule) return null;
  if (rule.kb[0]) document.querySelector('[data-more]')?.setAttribute('open', '');
  $('rule').hidden = false;
  $('rule').append(icon('file-check'), el('p', {}, el('b', {}, t('Set for {exam}: {file}', {exam: exam.name, file: words.titles[rule.title] || words.files[file]})), ' ', el('a', {href: exam.notice.url, target: '_blank', rel: 'noopener'}, exam.notice.title)), el('a', {href: `exams.html#${want}`}, t('Check the finished file')));
  handBack(want);
  // The exam page opened this tab and hands over the file directly, so nothing is stored or uploaded.
  return {...rule, max: rule.kb[1] - (rule.below ? 1 : 0), min: rule.kb[0]};
}
/** Four corners to drag over a picture, by hand or with the arrow keys. rect keeps them square. */
export function corners(box, picture, points, {rect, change}) {
  const names = [t('Top left corner'), t('Top right corner'), t('Bottom right corner'), t('Bottom left corner')];
  const line = document.createElementNS('http://www.w3.org/2000/svg', 'svg'), shape = document.createElementNS('http://www.w3.org/2000/svg', 'path');
  line.setAttribute('viewBox', '0 0 100 100'); line.setAttribute('preserveAspectRatio', 'none'); line.append(shape);
  const move = (i, x, y) => {
    x = Math.min(1, Math.max(0, x)); y = Math.min(1, Math.max(0, y));
    if (rect) {
      const o = points[(i + 2) % 4];
      x = i === 0 || i === 3 ? Math.min(x, o[0] - .05) : Math.max(x, o[0] + .05); y = i < 2 ? Math.min(y, o[1] - .05) : Math.max(y, o[1] + .05);
      points[i === 0 ? 3 : i === 3 ? 0 : i === 1 ? 2 : 1][0] = x; points[i === 0 ? 1 : i === 1 ? 0 : i === 2 ? 3 : 2][1] = y;
    }
    points[i] = [x, y]; paint();
  };
  const dots = points.map((_, i) => {
    const b = el('button', {type: 'button', className: 'dot', ariaLabel: names[i]});
    b.onpointerdown = e => { b.setPointerCapture(e.pointerId); e.preventDefault(); b.focus(); b.onpointermove = m => { const r = box.getBoundingClientRect(); move(i, (m.clientX - r.left) / r.width, (m.clientY - r.top) / r.height); }; };
    b.onpointerup = b.onpointercancel = () => { if (b.onpointermove) { b.onpointermove = null; change(points); } };
    b.onkeydown = e => { const k = {ArrowLeft: [-1, 0], ArrowRight: [1, 0], ArrowUp: [0, -1], ArrowDown: [0, 1]}[e.key]; if (k) { e.preventDefault(); const s = e.shiftKey ? .05 : .01; move(i, points[i][0] + k[0] * s, points[i][1] + k[1] * s); change(points); } };
    return b;
  });
  function paint() {
    points.forEach(([x, y], i) => { dots[i].style.left = x * 100 + '%'; dots[i].style.top = y * 100 + '%'; });
    const p = points.map(([x, y]) => `${x * 100} ${y * 100}`).join('L');
    shape.setAttribute('d', `M0 0H100V100H0ZM${p}Z`);
  }
  paint();
  box.replaceChildren(picture, line, ...dots);
}
