import {$, baseName, el, icon, intake, later, Notice, px, save, size, t, tabs, zip} from './ui.js';
import {canvas, finest, open, scaled, toBlob, TYPES} from './image.js';
import {afterwards, corners, handedOver, limits, number, outcome, preset, put, ruleFor, wire, wrong} from './form.js';
import {compress, each, fromPictures, keep, merge, openPdf} from './pdfs.js';

const PICTURES = {accept: 'image/*', many: true, title: t('Drop photos here'), text: t('JPG, PNG or WebP. You can add several.')};
const ONE = {accept: 'application/pdf', title: t('Drop a PDF here'), text: t('One PDF file')};
const JOBS = {
  compress: {...ONE, run: t('Compress PDF')},
  merge: {...ONE, many: true, title: t('Drop PDFs here'), text: t('Two or more PDF files'), run: t('Merge PDFs')},
  split: {...ONE, run: t('Save these pages')},
  images: {...PICTURES, run: t('Make the PDF')},
  pictures: {...ONE, run: t('Save as images')},
  scan: {...PICTURES, title: t('Photograph a page'), text: t('Use the camera, or choose photos you already have'), run: t('Make the PDF')},
};
// Each job keeps its own files, so switching tabs loses nothing.
const kept = Object.fromEntries(Object.keys(JOBS).map(k => [k, {items: [], picked: new Set(), at: 0}]));
let tool, now, made, turn = 0, ruled, url;
const chosen = n => document.querySelector(`[name=${n}]:checked`).value;

function reset() { made = null; turn++; outcome(null); $('run').hidden = false; $('save').hidden = true; $('progress').hidden = true; $('run').classList.remove('going'); $('stage').classList.remove('going'); $('run').disabled = !ready(); $('stage').querySelector('.finish')?.remove(); }
const ready = () => tool === 'merge' ? now.items.length > 1 : tool === 'split' || tool === 'pictures' ? now.items.length && now.picked.size : now.items.length > 0;

async function take(files) {
  wrong();
  const job = JOBS[tool], mine = now, busy = el('p', {className: 'hint', role: 'status'}, t('Opening your file'));
  $('stage').append(busy);
  if (!job.many) mine.items = [];
  try {
    for (const file of files) {
      if (job.accept === 'image/*') {
        const photo = await open(file, tool === 'scan' ? 3000 : 2600), item = {name: file.name, size: file.size, photo, canvas: photo.canvas, turns: 0};
        if (tool === 'scan') { const {findCorners} = await import('./page.js'); item.found = findCorners(photo.canvas); item.corners = item.found || [[.05, .05], [.95, .05], [.95, .95], [.05, .95]]; mine.at = mine.items.length; }
        mine.items.push(item);
      } else {
        const pdf = await openPdf(file);
        mine.items.push({name: file.name, size: file.size, pdf});
        if (tool === 'split' || tool === 'pictures') { mine.picked = new Set(Array.from({length: pdf.pages}, (_, i) => i)); mine.thumbs = null; }
      }
    }
  } catch (e) { wrong(e); } finally { busy.remove(); }
  if (mine === now) { reset(); show(); }
}

const button = (name, label, onclick, disabled) => el('button', {type: 'button', className: 'tap', ariaLabel: label, title: label, onclick, disabled: !!disabled}, icon(name));
const more = () => el('button', {type: 'button', className: 'plain', onclick: () => tool === 'scan' && matchMedia('(pointer:coarse)').matches ? $('camera').click() : $('file').click()}, icon(JOBS[tool].many ? 'plus' : 'file-text'), JOBS[tool].many ? tool === 'scan' ? t('Add a page') : t('Add more') : t('Change file'));

async function thumb(item) {
  if (item.thumb) return item.thumb;
  const c = item.pdf ? await item.pdf.draw(0, 260) : (s => scaled(item.canvas, 0, 0, item.canvas.width, item.canvas.height, canvas(item.canvas.width * s, item.canvas.height * s)))(260 / Math.max(item.canvas.width, item.canvas.height));
  return item.thumb = c;
}

function show() {
  const work = $('work');
  $('drop').hidden = now.items.length > 0; work.hidden = !now.items.length;
  $('run').disabled = !ready() || !!made;
  if (!now.items.length) return;
  if (tool === 'split' || tool === 'pictures') return grid(work);
  if (tool === 'scan') return scanner(work);
  if (tool === 'compress') {
    const {pdf} = now.items[0], pic = el('div', {className: 'leaf'});
    work.replaceChildren(el('div', {className: 'single'}, pic, el('div', {}, el('h2', {}, pdf.name), el('p', {}, `${pages(pdf.pages)}, ${size(pdf.size)}`), more())));
    pdf.draw(0, 700).then(c => pic.replaceChildren(c), wrong);
    return;
  }
  const list = el('ol', {className: 'items'}, ...now.items.map((item, i) => {
    const pic = el('span', {className: 'mini'});
    thumb(item).then(c => pic.replaceChildren(c), wrong);
    const go = to => { const [x] = now.items.splice(i, 1); now.items.splice(to, 0, x); reset(); show(); work.querySelectorAll('li')[to].querySelector(`button:nth-of-type(${to < i ? 1 : 2}):enabled, button:enabled`).focus(); };
    const li = el('li', {draggable: true}, pic, el('div', {}, el('b', {}, item.name), el('span', {}, item.pdf ? `${pages(item.pdf.pages)}, ${size(item.size)}` : `${px(item.photo.w, item.photo.h)}, ${size(item.size)}`)),
      button('arrow-up', t('Move {name} up', {name: item.name}), () => go(i - 1), !i), button('arrow-down', t('Move {name} down', {name: item.name}), () => go(i + 1), i === now.items.length - 1),
      button('trash-2', t('Remove {name}', {name: item.name}), () => { item.pdf?.close(); now.items.splice(i, 1); reset(); show(); }));
    li.ondragstart = e => { e.dataTransfer.setData('text/x-row', i); e.dataTransfer.effectAllowed = 'move'; li.classList.add('held'); };
    li.ondragend = () => li.classList.remove('held');
    li.ondragover = e => { if (e.dataTransfer.types.includes('text/x-row')) e.preventDefault(); };
    li.ondrop = e => { const from = e.dataTransfer.getData('text/x-row'); if (from === '') return; e.preventDefault(); e.stopPropagation(); const [x] = now.items.splice(+from, 1); now.items.splice(i, 0, x); reset(); show(); };
    return li;
  }));
  work.replaceChildren(list, more());
}
const pages = n => n === 1 ? t('1 page') : t('{n} pages', {n});

/* Page picking: tick the pages or type them, whichever is quicker. */
function grid(work) {
  const {pdf} = now.items[0], field = $(tool === 'split' ? 'pages' : 'pages2');
  if (!now.thumbs) {
    const seen = new IntersectionObserver(list => { for (const e of list) if (e.isIntersecting) { seen.unobserve(e.target); pdf.draw(+e.target.dataset.i, 300).then(c => e.target.replaceChildren(c), wrong); } }, {rootMargin: '300px'});
    now.thumbs = el('div', {className: 'grid'}, ...Array.from({length: pdf.pages}, (_, i) => {
      const pic = el('span', {className: 'leaf', 'data-i': i}); seen.observe(pic);
      const box = el('input', {type: 'checkbox', ariaLabel: t('Page {n}', {n: i + 1})});
      box.onchange = () => { box.checked ? now.picked.add(i) : now.picked.delete(i); field.value = written([...now.picked]); reset(); };
      return el('label', {}, box, pic, el('b', {}, String(i + 1)));
    }));
  }
  field.value = written([...now.picked]); tick();
  work.replaceChildren(el('div', {className: 'under'}, el('p', {}, el('b', {}, pdf.name), ` ${pages(pdf.pages)}, ${size(pdf.size)}`), more()), now.thumbs);
}
const tick = () => now.thumbs?.querySelectorAll('input').forEach((b, i) => { b.checked = now.picked.has(i); });
function written(list) {
  const out = []; list = [...list].sort((a, b) => a - b);
  for (let i = 0; i < list.length;) { let j = i; while (list[j + 1] === list[j] + 1) j++; out.push(i === j ? list[i] + 1 : `${list[i] + 1}-${list[j] + 1}`); i = j + 1; }
  return out.join(', ');
}
/** "1-3, 5, 8-" the way people type pages, in the order typed. */
export function parsePages(text, count) {
  const out = new Set();
  for (const part of text.split(/[,;]/).map(s => s.replace(/\s/g, '').replace(/[–—]/g, '-')).filter(Boolean)) {
    const m = part.match(/^(\d*)(-?)(\d*)$/);
    if (!m || (!m[1] && !m[3])) throw new Notice(t('“{text}” isn’t a page number.', {text: part}));
    const a = m[1] ? +m[1] : 1, b = m[2] ? m[3] ? +m[3] : count : a;
    if (a < 1 || b > count || a > count) throw new Notice(t('This PDF has {n} pages.', {n: count}));
    if (b < a) throw new Notice(t('“{text}” isn’t a page number.', {text: part}));
    for (let i = a; i <= b; i++) out.add(i - 1);
  }
  return out;
}

/* Scanning: corners on the photo, the straightened page beside it. */
async function flat(item) {
  const {flatten, tidyPage, usable} = await import('./page.js');
  if (!usable(item.corners)) throw new Notice(t('The corners cross over. Move them to the corners of the page.'));
  let c = tidyPage(flatten(item.canvas, item.corners), chosen('look'));
  if (item.turns % 4) {
    const odd = item.turns % 2, o = canvas(odd ? c.height : c.width, odd ? c.width : c.height), g = o.getContext('2d');
    g.translate(o.width / 2, o.height / 2); g.rotate(item.turns * Math.PI / 2); g.drawImage(c, -c.width / 2, -c.height / 2); c = o;
  }
  return c;
}
function scanner(work) {
  now.at = Math.min(now.at, now.items.length - 1);
  const item = now.items[now.at], box = el('div', {className: 'crop'}), out = el('div', {className: 'leaf'});
  item.canvas.setAttribute('role', 'img'); item.canvas.setAttribute('aria-label', t('Your photo'));
  const redo = later(60, () => flat(item).then(c => { wrong(); out.replaceChildren(c); }, wrong));
  corners(box, item.canvas, item.corners, {change: p => { item.corners = p; reset(); redo(); }});
  redo();
  const strip = el('div', {className: 'strip'}, ...now.items.map((x, i) => { const b = el('button', {type: 'button', ariaLabel: t('Page {n}', {n: i + 1}), onclick: () => { now.at = i; show(); }}); if (i === now.at) b.setAttribute('aria-current', 'true'); thumb(x).then(c => b.replaceChildren(c, String(i + 1)), wrong); return b; }), more());
  work.replaceChildren(el('p', {className: 'hint'}, item.found ? t('Page found. Move a corner if it’s off.') : t('Move the corners to the corners of the page.')),
    el('div', {className: 'two'}, box, el('div', {}, out, el('div', {className: 'under'}, el('button', {type: 'button', className: 'plain', onclick: () => { item.turns++; reset(); show(); }}, icon('rotate-cw'), t('Turn')), el('button', {type: 'button', className: 'plain', onclick: () => { now.items.splice(now.at, 1); reset(); show(); }}, icon('trash-2'), t('Remove page'))))), strip);
}

/** Opens the finished PDF again and counts its pages, so nothing broken or short is offered for download. */
async function sound(blob, count) {
  const again = await openPdf(new File([blob], 'check.pdf', {type: 'application/pdf'}));
  try { if (again.pages !== count) throw new Error(`Finished PDF has ${again.pages} pages, not ${count}`); } finally { again.close(); }
}
async function run() {
  if (!ready()) return;
  wrong(); reset(); $('run').disabled = true; $('run').classList.add('going');
  $('stage').classList.add('going');
  const mine = ++turn, bar = $('progress'), {max, min} = limits(), first = now.items[0];
  const step = p => { if (mine === turn) { bar.hidden = false; bar.setAttribute('aria-valuenow', Math.round(p * 100)); bar.querySelector('i').style.transform = `scaleX(${Math.max(.03, p)})`; } };
  step(0);
  try {
    let blob, name, note = '', count;
    if (tool === 'compress') {
      if (max === Infinity) throw new Notice(t('Set a file size limit'));
      const done = await compress(first.pdf, max, step);
      blob = done.blob; count = first.pdf.pages; name = `${baseName(first.name)}-small.pdf`;
      note = {same: t('Already under the limit, so nothing was changed.'), photos: t('Only the photos inside were compressed. Text is as sharp as before.'), pages: t('To fit this limit, the pages were turned into pictures. Zoom in and check that small text is readable.')}[done.way];
    } else if (tool === 'merge') {
      blob = await merge(now.items.map(i => i.pdf), step); name = 'merged.pdf'; count = now.items.reduce((s, i) => s + i.pdf.pages, 0);
    } else if (tool === 'split') {
      const list = [...parsePages($('pages').value, first.pdf.pages)], base = baseName(first.name);
      if (!list.length) throw new Notice(t('Choose at least one page.'));
      if (chosen('split') === 'one' || list.length === 1) { blob = await keep(first.pdf, list); name = `${base}-pages.pdf`; count = list.length; }
      else { blob = await zip((await each(first.pdf, list, step)).map(f => ({name: `${base}-${f.n + 1}.pdf`, blob: f.blob}))); name = `${base}-pages.zip`; note = t('A ZIP with {n} PDFs', {n: list.length}); }
    } else if (tool === 'pictures') {
      const list = [...parsePages($('pages2').value, first.pdf.pages)], ext = chosen('picformat'), base = baseName(first.name), files = [];
      if (!list.length) throw new Notice(t('Choose at least one page.'));
      for (const [i, n] of list.entries()) { step(i / list.length); files.push({name: `${base}-${n + 1}.${ext}`, blob: await toBlob(await first.pdf.dpi(n, +$('dpi').value), TYPES[ext], .9)}); if (mine !== turn) return; }
      if (files.length === 1) ({blob, name} = files[0]); else { blob = await zip(files); name = `${base}-images.zip`; note = t('A ZIP with {n} images', {n: files.length}); }
    } else {
      const sources = [];
      for (const item of now.items) { const c = tool === 'scan' ? await flat(item) : item.canvas; sources.push({w: c.width, h: c.height, draw: (w, h) => { const o = canvas(w, h), g = o.getContext('2d'); g.fillStyle = '#fff'; g.fillRect(0, 0, w, h); return finest(c, 0, 0, c.width, c.height, o); }}); }
      blob = await fromPictures(sources, {paper: chosen('paper'), gap: tool === 'scan' || chosen('paper') === 'fit' ? 0 : 24, max, step});
      name = tool === 'scan' ? 'scan.pdf' : `${baseName(first.name)}.pdf`; count = sources.length;
    }
    if (mine !== turn) return;
        if (/pdf$/.test(name)) await sound(blob, count);
    made = {blob, name: ruled && /pdf$/.test(name) ? `${ruled.id}.pdf` : name};
    if (min && blob.size < min) throw new Notice(t('This PDF is {size}, under the smallest size allowed. Scan at a higher quality, or raise the limit.', {size: size(blob.size)}));
    const has = ['compress', 'images', 'scan'].includes(tool);
    $('run').hidden = true; $('save').hidden = false;
    outcome(blob, count ? pages(count) : '', has ? max : Infinity, has && number('min') ? min : 0, tool === 'compress' ? first.size : 0);
    finish(note, tool === 'compress' ? first.size : 0);
    $('save').focus({preventScroll: true});
    document.querySelector('.saver').scrollIntoView({block: 'nearest'});
  } catch (e) { if (mine === turn) { made = null; wrong(e); $('run').disabled = false; } } finally { if (mine === turn) { bar.hidden = true; $('run').classList.remove('going'); $('stage').classList.remove('going'); } }
}
function finish(note, before) {
  if (url) URL.revokeObjectURL(url);
  url = URL.createObjectURL(made.blob);
  const box = el('div', {className: 'finish'}, before ? el('p', {}, el('s', {}, size(before)), ' ', el('b', {}, size(made.blob.size))) : '', note ? el('p', {}, note) : '', made.blob.type === 'application/pdf' ? el('a', {href: url, target: '_blank', rel: 'noopener'}, t('Open it to check')) : '');
  if (box.childNodes.length) $('stage').append(box);
}

wire(id => {
  if (id === 'pages' || id === 'pages2') { try { now.picked = now.items.length ? parsePages($(id).value, now.items[0].pdf.pages) : now.picked; wrong(); tick(); } catch (e) { wrong(e); } }
  reset();
  if (id === 'look' && now.items.length) show();
});
intake($('stage'), $('file'), take);
$('camera').addEventListener('change', () => { const f = [...$('camera').files]; $('camera').value = ''; if (f.length) take(f); });
$('choose').onclick = () => $('file').click();
$('snap').onclick = () => $('camera').click();
$('panel').addEventListener('submit', () => { if (!$('run').disabled && !$('run').hidden) run(); });
$('save').onclick = () => made && save(made.blob, made.name);

ruled = await ruleFor().catch(() => null);
if (ruled) { put('kb', ruled.max); }
const start = () => put('kb', ruled ? ruled.max : tool === 'compress' ? preset.kb || 200 : '');
tabs(name => {
  tool = name; now = kept[name];
  const job = JOBS[name];
  $('file').accept = job.accept; $('file').multiple = !!job.many;
  $('drop-title').textContent = job.title; $('drop-text').textContent = job.text; $('run-text').textContent = job.run;
  $('choose-text').textContent = job.many ? t('Select files') : t('Select file');
  $('snap').hidden = name !== 'scan';
  document.querySelector('.chips [data-value=""]').hidden = name === 'compress';
  if (!ruled) start();
  wrong(); reset(); show();
});
afterwards({
  reset() { start(); if (now.items.length && (tool === 'split' || tool === 'pictures')) now.picked = new Set(Array.from({length: now.items[0].pdf.pages}, (_, i) => i)); reset(); show(); },
  fresh() { for (const i of now.items) i.pdf?.close(); now.items = []; now.picked = new Set(); now.thumbs = null; now.at = 0; reset(); show(); },
});
handedOver(files => { if (files[0].type.startsWith('image/') && JOBS[tool].accept !== 'image/*') location.hash = '#images'; setTimeout(() => take(files), 50); });
