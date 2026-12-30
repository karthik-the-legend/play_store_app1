// The exam workspace: pick a notice, then prepare every file it asks for in one place. Every number comes from
// rules.json, which a test keeps the same as the app's own rules. Files stay in this tab's memory and nowhere else.
import {corners} from './form.js';
import {good, load, makePdf, makePicture, measure, middle, paint, quarterTurn, region, report, target, wayToFix} from './prepare.js';
import {$, el, handedOver, here, icon, intake, json, later, Notice, openWith, save, size, t, zip} from './ui.js';

const TYPES = {jpg: 'JPG', png: 'PNG', pdf: 'PDF', webp: 'WebP', gif: 'GIF', heic: 'HEIC', avif: 'AVIF', bmp: 'BMP'};
const MARK = {pass: 'check', fail: 'x', risk: 'triangle-alert', note: 'eye'};
const CHIP = {pending: null, checking: 'loader-circle', fix: 'x', review: 'eye', passed: 'check', live: 'camera', saved: 'download'};
// Past these a cheap phone may run out of memory drawing the picture. The check itself still works.
const PREVIEW_BYTES = 40e6, PREVIEW_PIXELS = 60e6, YEAR = 366 * 864e5;
let rules, words, exam, docId;
/** Everything done so far, for every exam, so moving between documents or exams loses nothing. */
const store = new Map(), added = new Map();
const say = (key, values) => t(words[key], values);
const out = (href, text) => el('a', {href, target: '_blank', rel: 'noopener'}, text);

/* What the notice says, in words. */
function kbRule({kb: [min, max], below}) { return min ? say('kbRange', {min, max}) : say(below ? 'kbBelow' : 'kbMax', {max}); }
function pxRule({px}) {
  if (!px) return '';
  const [w, h] = px.min;
  if (!px.max) return say('pxMin', {w, h});
  if (px.max[0] === w && px.max[1] === h) return say('pxExact', {w, h});
  return say('pxRange', {min: w, max: px.max[0]});
}
function when(date) {
  const [y, m, d] = date.split('-').map(Number);
  return new Date(Date.UTC(y, m - 1, d || 1)).toLocaleDateString('en-IN', {timeZone: 'UTC', year: 'numeric', month: 'short', ...(d && {day: 'numeric'})});
}
function groupName(e) { return words.groups[e.group] || e.group; }
const title = r => r.copy ? say('extra', {n: r.copy}) : words.titles[r.title] || words.files[r.id];
const verified = e => e.verified.confirmed ? say('confirmed', {date: when(e.verified.confirmed)}) : say('unconfirmed', {date: when(e.verified.read)});

/* One entry per document of one exam. */
const docs = e => [...rules.files[e.files], ...(added.get(e.id) || [])];
function entry(e, r) {
  const key = `${e.id}/${r.id}`;
  if (!store.has(key)) store.set(key, {key, exam: e, rule: r, ticks: new Set()});
  return store.get(key);
}
/** The file that would be uploaded: the corrected one if there is one, else the one that was chosen. */
const now = d => d.made || d.found;
const ready = d => !!now(d) && good(now(d).lines);
const reviewed = d => d.rule.must.every(k => d.ticks.has(k));
function status(d) {
  if (d.busy) return 'checking';
  if (d.trouble) return 'fix';
  if (!d.found) return 'pending';
  if (!ready(d)) return 'fix';
  // "Saved" waits for the review: a saved file nobody has looked at isn't done.
  if (!reviewed(d)) return 'review';
  return d.saved ? 'saved' : 'passed';
}
const chip = s => el('em', {className: `chip ${s}`}, CHIP[s] ? icon(CHIP[s]) : '', words.status[s]);

function start() {
  for (const r of document.querySelectorAll('[name=body]')) {
    r.disabled = false;
    r.onchange = () => openExam(rules.exams.find(e => e.app === r.value).id);
  }
  // A page about one exam body lists only that body's notices.
  const only = $('check').dataset.app, listed = only ? rules.exams.filter(e => e.app === only) : rules.exams;
  if ($('find')) search();
  const fromHash = () => { const [id, file] = decodeURIComponent(location.hash.slice(1)).split('/'); return listed.some(e => e.id === id) && [id, file]; };
  const first = fromHash();
  openExam(...(first || [listed[0].id]), true);
  if (first) scrollTo(0, 0);
  addEventListener('hashchange', () => { const h = fromHash(); if (h) { openExam(...h); $('check').scrollIntoView(); } });
  intake($('panel'), $('input'), ([f]) => rule() && take(f));
  handedOver(([f]) => rule() && take(f));
  // A file finished in one of the tools comes back to the document it was opened for.
  addEventListener('message', e => {
    if (e.origin !== location.origin || !(e.data?.formkitDone instanceof File)) return;
    const d = store.get(e.data.want);
    if (!d) return;
    openExam(d.exam.id, d.rule.id);
    take(e.data.formkitDone, d);
  });
  addEventListener('beforeunload', e => { if ([...store.values()].some(d => d.made && !d.saved)) e.preventDefault(); });
  $('zip').onclick = saveAll;
  $('forget').onclick = () => { for (const d of store.values()) drop(d); store.clear(); added.clear(); openExam(exam.id); ($('find') || $('panel-title')).focus(); };
  if ($('cards')) { drawExams(); drawFailures(); }
}

/* 1. Find the exam. */
function search() {
  const box = $('find'), list = $('found');
  const texts = rules.exams.map(e => [e, `${e.name} ${groupName(e)} ${e.find} ${e.notice.number || ''} ${e.notice.title}`.toLowerCase()]);
  const choose = e => { box.value = ''; look(); openExam(e.id); $('notices-title').focus(); };
  const look = () => {
    const want = box.value.toLowerCase().split(/\s+/).filter(Boolean), hits = want.length ? texts.filter(([, s]) => want.every(w => s.includes(w))).map(([e]) => e) : [];
    list.hidden = !want.length;
    list.replaceChildren(...hits.map(e => el('li', {}, el('button', {type: 'button', onclick: () => choose(e)}, el('b', {}, e.name), el('span', {}, e.notice.number || e.notice.title)))),
      ...(want.length && !hits.length ? [el('li', {className: 'none'}, words.noExam, ' ', el('a', {href: 'photo.html#resize'}, words.noExamLink))] : []));
    $('found-count').textContent = want.length ? say(hits.length === 1 ? 'foundOne' : 'found', {n: hits.length}) : '';
    return hits;
  };
  box.disabled = false;
  box.oninput = look;
  box.onkeydown = e => {
    if (e.key === 'Enter') { e.preventDefault(); const [first] = look(); if (first) choose(first); }
    if (e.key === 'Escape') { box.value = ''; look(); }
    if (e.key === 'ArrowDown') { const b = list.querySelector('button'); if (b) { e.preventDefault(); b.focus(); } }
  };
}

function openExam(id, file, quiet) {
  exam = rules.exams.find(e => e.id === id);
  const body = document.querySelector(`[name=body][value=${exam.app}]`);
  if (body) body.checked = true;
  drawNotices();
  const ids = [...docs(exam).map(r => r.id), 'live'];
  // Links made before the workspace called a live photo "photo".
  if (file === 'photo' && !ids.includes('photo')) file = 'live';
  const next = docs(exam).find(r => r.need === 'all' && !ready(entry(exam, r))) || docs(exam)[0];
  openDoc(ids.includes(file) ? file : next.id, quiet);
}

/* 2. Which notice. */
function drawNotices() {
  const same = rules.exams.filter(e => e.app === exam.app);
  $('notices').replaceChildren(...same.map(e => el('div', {className: 'notice'},
    el('label', {}, el('input', {type: 'radio', name: 'exam', value: e.id, checked: e === exam, onchange: () => { openExam(e.id); document.querySelector('[name=exam]:checked').focus(); }}),
      el('span', {}, el('b', {}, e.name), el('small', {}, `${e.notice.number ? e.notice.number + ', ' : ''}${say('published', {date: when(e.notice.date)})}`))),
    e !== exam ? '' : el('p', {className: e.verified.confirmed ? 'known' : 'unsure'}, icon(e.verified.confirmed ? 'check' : 'triangle-alert'), el('span', {}, verified(e), ' ', out(e.notice.url, words.openNotice))),
    e === exam && Date.now() - Date.parse(e.notice.date) > YEAR ? el('p', {className: 'unsure'}, icon('triangle-alert'), el('span', {}, words.oldNotice)) : '')));
}

/* 3. The checklist, and how far it has got. */
function drawList() {
  const list = docs(exam), needed = list.filter(r => r.need === 'all'), items = list.map(r => entry(exam, r));
  const done = needed.filter(r => ready(entry(exam, r))).length, have = items.filter(ready), looked = have.filter(reviewed).length;
  $('done').textContent = say(needed.length === 1 ? 'preparedOne' : 'prepared', {n: done, all: needed.length});
  $('bar').style.setProperty('--at', done / needed.length);
  $('aside').replaceChildren(
    el('li', {}, icon('eye'), have.length ? say('reviewCount', {n: looked, all: have.length}) : words.reviewNone),
    el('li', {}, icon('camera'), words.liveAside));
  const row = (id, name, small, s) => el('li', {}, el('button', {type: 'button', ariaCurrent: id === docId ? 'true' : 'false', onclick: () => { openDoc(id); show(); }},
    el('span', {}, el('b', {}, name), el('small', {}, small)), chip(s)));
  $('list').replaceChildren(
    ...list.map((r, i) => row(r.id, title(r), `${kbRule(r)}, ${TYPES[r.format]}${r.need === 'all' ? '' : `. ${words.ifAsked}`}`, status(items[i]))),
    row('live', words.livePhoto, exam.live === 'only' ? words.card.liveOnly : words.card.liveToo, 'live'),
    ...(list.some(r => r.id === 'documents') ? [el('li', {}, el('button', {type: 'button', className: 'more-docs', onclick: addDocument}, icon('plus'), words.addDocument))] : []));
  $('zip').hidden = have.length < 2;
  $('zip').lastChild.data = say('zip', {n: have.length});
  $('zip-note').textContent = have.length < 2 ? '' : looked < have.length ? say(have.length - looked === 1 ? 'zipReviewOne' : 'zipReview', {n: have.length - looked}) : words.zipNote;
  $('forget').hidden = ![...store.values()].some(d => d.file);
}
/** Certificates only some people need, such as for a category or a disability. */
function addDocument() {
  const base = rules.files[exam.files].find(r => r.id === 'documents'), mine = added.get(exam.id) || [], n = mine.length + 1;
  added.set(exam.id, [...mine, {...base, id: `extra-${n}`, copy: n, need: 'some', note: null}]);
  openDoc(`extra-${n}`); show();
}

/* 4 to 12. One document. */
const rule = () => docs(exam).find(r => r.id === docId);
const current = () => entry(exam, rule());
const showing = d => exam === d.exam && docId === d.rule.id;
const show = () => { const top = $('panel').getBoundingClientRect().top; if (top < 60 || top > innerHeight * .5) scrollTo({top: scrollY + top - 84, behavior: 'instant'}); $('panel-title').focus({preventScroll: true}); };

function openDoc(id, quiet) {
  docId = id;
  if (!quiet) history.replaceState(null, '', `#${exam.id}/${id}`);
  drawAll();
}
function drawAll() { drawList(); drawPanel(); }

function drawPanel() {
  const r = rule(), d = r && current();
  $('panel').classList.toggle('filled', !!d?.file);
  $('panel-title').textContent = r ? title(r) : words.livePhoto;
  if ($('panel-exam')) $('panel-exam').textContent = exam.name;
  $('panel-chip').replaceChildren(chip(r ? status(d) : 'live'));
  if (!r) { $('panel-body').replaceChildren(el('p', {}, exam.live === 'only' ? words.liveOnlyTitle : words.card.liveToo), tips(exam.app), el('p', {className: 'quiet'}, words.liveSelf), nextButton()); return; }
  $('input').accept = r.format === 'pdf' ? 'application/pdf,image/*' : 'image/*';
  $('panel-body').replaceChildren(...[
    spec(r),
    d.busy ? el('p', {className: 'busy-line'}, icon('loader-circle'), d.busy) : d.trouble && !d.found ? el('p', {className: 'wrong'}, d.trouble) : '',
    !d.file && !d.busy ? chooser(d) : '',
    d.found ? result(d) : '',
    d.work && !d.busy || d.work?.open ? editor(d) : '',
    d.stuck && !d.work ? el('p', {className: 'wrong'}, d.stuck) : '',
    d.found && ready(d) ? review(d) : '',
    d.file ? actions(d) : '',
  ].filter(Boolean));
}

/** What the notice asks for, as a short table. */
function spec(r) {
  const px = pxRule(r), row = (a, b) => b ? el('div', {}, el('dt', {}, a), el('dd', {}, b)) : '';
  const cm = r.cm && say(r.about ? 'cmAbout' : 'cm', {w: r.cm[0], h: r.cm[1]}) + (r.dpi ? `, ${r.dpi} dpi` : '');
  const notes = [r.note && words.notes[r.note], exam.notes?.[r.id] && words.notes[exam.notes[r.id]]].filter(Boolean);
  return el('div', {className: 'spec'},
    el('dl', {}, row(words.checks.size, kbRule(r)), row(words.checks.format, r.formats.map(f => TYPES[f]).join(', ')),
      row(words.checks.pixels, px && (r.px.preferred ? say('pxPreferred', {size: px}) : px)), row(words.onPaper, cm), row(words.checks.page, r.page === 'a4' && 'A4'), row(words.checks.name, r.named && `${r.named}.jpg`)),
    ...notes.map(n => el('p', {}, n)));
}

function chooser(d) {
  const other = [...store.values()].find(o => o !== d && o.rule.id === d.rule.id && o.file && !o.rule.copy);
  return el('div', {className: 'drop'}, el('div', {}, icon('upload'), el('b', {}, words.choose[d.rule.id] || words.choose.documents),
    el('button', {type: 'button', className: 'btn', onclick: () => $('input').click()}, words.select),
    other ? el('button', {type: 'button', className: 'btn line', onclick: () => take(other.file, d)}, say('reuse', {exam: other.exam.name})) : '',
    el('p', {}, words.askEye, ' ', d.rule.must.map(k => words.eyes[k]).join(words.stop) + words.stop.trim()),
    el('small', {}, icon('lock'), words.stays)));
}

function drop(d) {
  if (d.url) URL.revokeObjectURL(d.url);
  if (d.madeUrl) URL.revokeObjectURL(d.madeUrl);
  Object.assign(d, {file: null, found: null, made: null, work: null, trouble: null, stuck: null, busy: null, saved: false, url: null, madeUrl: null, turn: (d.turn || 0) + 1});
  d.ticks.clear();
}

/** Measures a chosen file. It's kept for this document, so nothing has to be chosen twice. */
async function take(file, d = current()) {
  drop(d);
  const mine = d.turn, stop = () => d.turn !== mine;
  Object.assign(d, {file, busy: words.checking});
  if (showing(d)) drawAll(); else drawList();
  try {
    if (!file.size) throw new Notice(words.empty);
    const info = await measure(file);
    if (stop()) return;
    d.url = URL.createObjectURL(file);
    // WebP and the like: the header doesn't say the size simply, but the picture does.
    if (!['pdf', 'other', 'heic'].includes(info.type) && !info.damaged && file.size <= PREVIEW_BYTES && !(info.w * info.h > PREVIEW_PIXELS)) {
      const img = await new Promise(ok => { const i = new Image(); i.onload = () => ok(i); i.onerror = () => ok(null); i.src = d.url; });
      if (stop()) return;
      if (!img) info.damaged = true; else { d.seen = true; if (!info.w) { info.w = img.naturalWidth; info.h = img.naturalHeight; } }
    } else d.seen = false;
    d.found = {info, lines: report(d.rule, info)};
  } catch (e) {
    if (stop()) return;
    if (!(e instanceof Notice)) console.error(e);
    d.trouble = e instanceof Notice ? e.message : words.unreadable;
  }
  d.busy = null;
  if (!showing(d)) return drawList();
  drawAll(); show(); speak(d);
}
function speak(d) {
  const f = now(d);
  $('status').textContent = !f ? d.trouble || '' : `${words.status[status(d)]}. ${f.lines.filter(l => l.state !== 'pass').map(l => `${words.checks[l.what]}: ${describe(d.rule, f.info, l).slice(0, 2).join(', ')}`).join(words.stop)}`;
}

/** The verdict, every check that was made, and what changed if FormKit corrected the file. */
function result(d) {
  const f = now(d), fails = f.lines.filter(l => l.state === 'fail').length, risks = f.lines.some(l => l.state === 'risk'), notes = f.lines.some(l => l.state === 'note');
  const head = fails ? fails === 1 ? words.problem : say('problems', {n: fails}) : risks ? words.maybe : d.made ? words.fixed : words.ready;
  const body = fails ? '' : risks ? words.maybeBody : notes ? words.noteBody : words.readyBody, verdict = fails ? 'fail' : risks ? 'risk' : 'pass';
  const url = d.made ? d.madeUrl : d.seen && d.url, picture = url && f.info.type !== 'pdf';
  const way = !d.work && !d.made && wayToFix(d.rule, f.info, f.lines);
  return el('section', {className: 'result', id: 'result', ariaLabel: words.result},
    el('div', {className: `sum ${verdict}`},
      el('div', {className: 'pic'}, picture ? el('img', {alt: d.made ? words.madeAlt : words.previewAlt, src: url}) : el('span', {}, TYPES[f.info.type] || words.noPreview), el('i', {}, icon(MARK[verdict]))),
      el('div', {}, el('h3', {}, head), body ? el('p', {}, body) : '', d.made ? el('p', {className: 'was'}, say('wasNow', {was: size(d.file.size), now: size(d.made.blob.size)})) : '')),
    // Right under the verdict, so the button is on screen without scrolling past every check.
    fails || risks || notes ? way ? el('div', {className: 'fixer'}, el('button', {type: 'button', className: fails || risks ? 'btn' : 'btn line', id: 'fix', onclick: () => fix(d, way)}, fails || risks ? words.fixIt : words.fixOptional, icon('arrow-right')), el('p', {}, words.fixNote))
      : !d.work && !d.made ? el('p', {className: 'quiet'}, words.cannotFix) : '' : '',
    el('ul', {className: 'lines'}, ...f.lines.map(l => line(d, f, l))),
    d.made?.notes.length ? el('p', {className: 'quiet'}, d.made.notes.join(' ')) : '');
}

// Decimals where rounding would hide the reason: 50.4 KB isn't "50 KB, needs 20–50 KB, risky".
function sizeText(bytes, state) {
  if (bytes >= 1e6) return `${(bytes / 1e6).toFixed(1)} MB`;
  const kb = bytes / 1000;
  return state === 'pass' ? `${Math.round(kb)} KB` : `${Number(kb < 100 ? kb.toFixed(1) : kb.toFixed(0))} KB`;
}
/** What the file has, what the notice wants, and how to put it right. */
function describe(r, info, l) {
  const [min, max] = r.kb, format = TYPES[r.format], found = TYPES[info.type] || words.otherFormat, ok = l.state === 'pass';
  switch (l.what) {
    case 'size': return [sizeText(info.size, l.state), say('needs', {rule: kbRule(r)}), l.why === 'edge' ? words.fixEdge : l.why === 'small' ? say(r.format === 'pdf' ? 'fixSmallPdf' : 'fixTooSmall', {min}) : say(r.below ? 'fixTooBigBelow' : 'fixTooBig', {max})];
    case 'format': return [ok ? format : say('notFormat', {found, format}), say('needs', {rule: format}), l.why === 'renamed' ? say('fixRenamed', {ext: '.' + l.ext, found, format}) : say(info.type === 'heic' ? 'fixHeic' : 'fixFormat', {format})];
    case 'pixels': {
      const [w, h] = r.px.make, wants = say(r.px.preferred ? 'prefers' : 'needs', {rule: pxRule(r)});
      return l.why === 'unknown' ? [words.unknownPixels, wants, say('fixPixelsUnknown', {format})] : [say('pxExact', info), wants, say(r.px.preferred ? 'fixPreferred' : 'fixPixels', {w, h})];
    }
    case 'page': return [ok ? 'A4' : words.notA4, words.a4Needs, words.fixPage];
    case 'name': return [info.name || words.noName, say('needs', {rule: `${r.named}.jpg`}), say('fixName', {name: `${r.named}.jpg`})];
    case 'sideways': return ok ? [words.upright, words.uprightNeeds] : [words.sideways, words.sidewaysNeeds, words.fixSideways];
    default: return ok ? [words.whole, words.wholeNeeds] : l.why === 'locked' ? [words.locked, words.lockedNeeds, words.fixLocked] : [words.damaged, words.damagedNeeds, words.fixDamaged];
  }
}
function line(d, f, l) {
  const [has, wants, how] = describe(d.rule, f.info, l), before = d.made && d.found.lines.find(o => o.what === l.what);
  const old = before && before.state !== 'pass' && describe(d.rule, d.found.info, before)[0];
  return el('li', {className: l.state},
    el('span', {}, words.checks[l.what]),
    el('em', {}, icon(MARK[l.state]), words[l.state]),
    el('b', {}, old && old !== has ? el('s', {}, el('span', {className: 'hide'}, words.before), old) : '', has),
    el('small', {}, wants),
    l.state === 'pass' ? '' : el('p', {}, how));
}

/* 8. Correcting the file that's already here. */
async function fix(d, way) {
  const mine = ++d.turn, stop = () => d.turn !== mine;
  d.trouble = d.stuck = null; d.busy = words.fixing;
  drawAll();
  try {
    const wrongs = d.found.lines.filter(l => l.state === 'fail' || l.state === 'risk');
    // Only the name is wrong: the picture isn't touched.
    if (wrongs.length === 1 && wrongs[0].what === 'name') await finished(d, {blob: d.file, renamed: true}, stop);
    else if (way === 'pdf') await finished(d, await makePdf(d.rule, d.file, d.found.info, p => { const n = $('panel-body').querySelector('.busy-line'); if (n && showing(d)) n.lastChild.data = `${words.fixing} (${Math.round(p * 100)}%)`; }), stop);
    else {
      const photo = await load(d.file, way);
      if (stop()) return;
      d.work = {way, photo, view: middle(photo), area: [[0, 0], [1, 0], [1, 1], [0, 1]], clean: way === 'ink', strength: .5, open: true};
      return await remake(d, true);
    }
  } catch (e) { if (!stop()) failed(d, e); }
  if (stop()) return;
  d.busy = null;
  if (showing(d)) { drawAll(); show(); speak(d); } else drawList();
}
function failed(d, e) {
  if (!(e instanceof Notice)) console.error(e);
  d.busy = null; d.trouble = null;
  d.stuck = e instanceof Notice ? e.message : words.unreadable;
}
/** Makes the picture again after a change, then swaps in the new result without rebuilding the controls under the person's finger. */
async function remake(d, first) {
  const mine = ++d.turn, stop = () => d.turn !== mine;
  d.stuck = null;
  try { const made = await makePicture(d.rule, d.work, stop); if (!made || stop()) return; await finished(d, made, stop); }
  catch (e) { if (stop()) return; if (d.madeUrl) URL.revokeObjectURL(d.madeUrl); d.made = d.madeUrl = null; failed(d, e); }
  if (stop()) return;
  d.busy = null;
  if (!showing(d)) return drawList();
  if (first) { drawAll(); show(); } else refresh(d);
  speak(d);
}
const EXT = {'image/jpeg': 'jpg', 'image/png': 'png', 'application/pdf': 'pdf'};
const fileName = d => `${d.rule.copy ? `certificate-${d.rule.copy + 1}` : words.names[d.rule.title] || d.rule.id}.${d.rule.format}`;
/** The new file is measured from scratch, by the same check a stranger's file gets, and only that decides whether it passes. */
async function finished(d, made, stop) {
  const file = new File([made.blob], fileName(d), {type: made.blob.type}), info = await measure(file);
  if (stop()) return;
  if (d.madeUrl) URL.revokeObjectURL(d.madeUrl);
  d.madeUrl = URL.createObjectURL(file); d.saved = false;
  const notes = [made.enlarged && words.enlarged, made.renamed && words.renamed, made.moved && words.moved, made.way === 'photos' && words.wayPhotos, made.way === 'pages' && words.wayPages, made.way === 'photo' && words.wayPhoto].filter(Boolean);
  d.made = {blob: file, info, lines: report(d.rule, info), notes};
  // Whatever was ticked was about the old picture.
  d.ticks.clear();
}
/** Everything except the editor. */
function refresh(d) {
  drawList();
  $('panel-chip').replaceChildren(chip(status(d)));
  $('result')?.replaceWith(result(d));
  $('stuck').textContent = d.stuck || '';
  $('panel-body').querySelector('.eyes')?.remove();
  $('panel-body').querySelector('.next')?.remove();
  if (ready(d)) $('panel-body').append(review(d));
  $('panel-body').append(actions(d));
}

function editor(d) {
  const w = d.work, soon = later(260, () => remake(d)), change = () => { d.turn++; soon(); };
  const range = (label, value, min, max, set) => el('label', {className: 'range'}, el('span', {}, label), el('input', {type: 'range', min, max, value, oninput: e => { set(+e.target.value); change(); }}));
  const stuck = el('p', {className: 'wrong', id: 'stuck', role: 'alert'}, d.stuck || '');
  if (w.way === 'ink') {
    const box = el('div', {className: 'crop'}), strength = range(words.strength, w.strength * 100, 0, 100, v => { w.strength = v / 100; });
    w.photo.canvas.setAttribute('role', 'img'); w.photo.canvas.setAttribute('aria-label', words.previewAlt);
    corners(box, w.photo.canvas, w.area, {rect: true, change: p => { w.area = p; change(); }});
    strength.hidden = !w.clean;
    return el('section', {className: 'editor', ariaLabel: words.adjust}, el('h3', {}, words.adjust), el('p', {}, words.adjustInk), box, strength,
      el('label', {className: 'tick'}, el('input', {type: 'checkbox', checked: w.clean, onchange: e => { w.clean = e.target.checked; strength.hidden = !w.clean; change(); }}), words.cleanPaper), stuck);
  }
  const shape = () => target(d.rule) || [w.photo.canvas.width, w.photo.canvas.height];
  const view = el('canvas', {role: 'img', ariaLabel: words.previewAlt}), frame = el('div', {className: 'frame', tabIndex: 0, role: 'group', ariaLabel: words.frame}, view);
  const draw = () => { const [a, b] = shape(), k = Math.min(1, 700 / Math.max(a, b)), c = paint(w.photo, w.view, Math.round(a * k), Math.round(b * k), true); view.width = c.width; view.height = c.height; view.getContext('2d').drawImage(c, 0, 0); frame.style.setProperty('--ratio', a / b); };
  const nudge = (dx, dy) => { const [, , wide] = region(w.photo, w.view, ...shape()), k = wide / frame.clientWidth; w.view.x -= dx * k; w.view.y -= dy * k; draw(); change(); };
  frame.onpointerdown = e => { frame.setPointerCapture(e.pointerId); let at = [e.clientX, e.clientY]; frame.onpointermove = m => { nudge(m.clientX - at[0], m.clientY - at[1]); at = [m.clientX, m.clientY]; }; };
  frame.onpointerup = frame.onpointercancel = () => { frame.onpointermove = null; };
  frame.onkeydown = e => { const k = {ArrowLeft: [-8, 0], ArrowRight: [8, 0], ArrowUp: [0, -8], ArrowDown: [0, 8]}[e.key]; if (k) { e.preventDefault(); nudge(...k); } };
  draw();
  const key = `${d.exam.id}/${d.rule.id}`;
  return el('section', {className: 'editor', ariaLabel: words.adjust}, el('h3', {}, words.adjust), el('p', {}, words.adjustPhoto), frame,
    range(words.zoom, w.view.zoom * 100, 100, 400, v => { w.view.zoom = v / 100; draw(); }),
    el('div', {className: 'under'}, el('button', {type: 'button', className: 'plain', onclick: () => { quarterTurn(w.photo); w.view = middle(w.photo); draw(); change(); }}, icon('rotate-cw'), words.turnIt),
      d.rule.id === 'photo' ? el('a', {className: 'plain', href: `photo.html?for=${key}#background`, onclick: e => { if (openWith(`photo.html?for=${key}#background`, d.file)) e.preventDefault(); }}, icon('paint-bucket'), words.background) : ''), stuck);
}

/* 11. What only a person can see. */
function review(d) {
  const tick = (k, extra) => el('label', {}, el('input', {type: 'checkbox', checked: d.ticks.has(k), onchange: e => { e.target.checked ? d.ticks.add(k) : d.ticks.delete(k); drawList(); $('panel-chip').replaceChildren(chip(status(d))); }}), el('span', {}, words.eyes[k], extra ? el('small', {}, words.recommended) : ''));
  return el('fieldset', {className: 'eyes'}, el('legend', {}, icon('eye'), words.eye), el('p', {}, words.eyeBody), ...d.rule.must.map(k => tick(k)), ...d.rule.should.map(k => tick(k, true)));
}

function actions(d) {
  const plain = (text, run) => el('button', {type: 'button', className: 'plain', onclick: run}, text);
  return el('div', {className: 'next'},
    d.found && ready(d) ? el('button', {type: 'button', className: 'btn', id: 'save', onclick: () => { save(now(d).blob || d.file, fileName(d)); d.saved = true; drawAll(); $('save').focus(); }}, icon('download'), d.saved ? words.saveAgain : say('saveFile', {name: fileName(d)})) : '',
    d.found && ready(d) ? nextButton() : '',
    d.busy ? '' : plain(words.another, () => $('input').click()),
    !d.busy && !d.work && !d.made && ready(d) && d.rule.format !== 'pdf' ? plain(words.adjust, () => fix(d, wayToFix(d.rule, d.found.info, []))) : '',
    d.made && !d.busy ? plain(words.original, () => { d.turn++; URL.revokeObjectURL(d.madeUrl); Object.assign(d, {made: null, madeUrl: null, work: null, stuck: null, saved: false}); d.ticks.clear(); drawAll(); show(); }) : '',
    d.busy ? '' : plain(words.remove, () => { drop(d); drawAll(); show(); }));
}
function nextButton() {
  const next = docs(exam).find(r => r.id !== docId && r.need === 'all' && !ready(entry(exam, r)));
  return next ? el('button', {type: 'button', className: 'btn line', onclick: () => { openDoc(next.id); show(); }}, say('nextDoc', {name: title(next)}), icon('arrow-right')) : '';
}

/* 13. Everything that passed, together. */
async function saveAll() {
  const items = docs(exam).map(r => entry(exam, r)).filter(ready);
  $('zip').disabled = true;
  try {
    save(await zip(items.map(d => ({name: fileName(d), blob: now(d).blob || d.file}))), `${exam.id}-files.zip`);
    for (const d of items) d.saved = true;
    $('status').textContent = say('zipDone', {n: items.length});
  } finally { $('zip').disabled = false; drawAll(); }
}

const newest = list => list.map(e => e.verified.confirmed || e.verified.read).sort()[0];

function tips(app) {
  const note = words.liveNotes[app];
  return el('div', {className: 'tips'}, el('ul', {}, ...rules.live[app].map(k => el('li', {}, words.tips[k]))), note ? el('p', {}, note) : '');
}

// One entry per exam body: its exams share the same rules, so five SSC cards would say the same thing five times.
function drawExams() {
  const c = words.card, bodies = new Map();
  for (const e of rules.exams) bodies.set(e.app, [...(bodies.get(e.app) || []), e]);
  $('cards').replaceChildren(...[...bodies].map(([app, exams]) => {
    const files = rules.files[exams[0].files], only = exams[0].live === 'only';
    const mail = `mailto:${$('cards').dataset.mail}?subject=${encodeURIComponent(c.mailSubject.replace('{exam}', exams[0].group))}&body=${encodeURIComponent(c.mailBody)}`;
    // Beside the live photo tips, or under the files when there are too few to fill the column.
    const notices = el('div', {className: 'from'},
      el('h4', {}, c.notices),
      el('ul', {}, ...exams.map(e => el('li', {}, out(e.notice.url, e.notice.title), ` ${when(e.notice.date)}${e.notice.where ? ', ' + c.clause.replace('{where}', e.notice.where) : ''}`))),
      el('p', {}, say('lastChecked', {date: when(newest(exams))})),
      el('a', {className: 'report', href: mail}, c.changed));
    return el('details', {id: 'rules-' + app},
      el('summary', {}, el('h3', {}, groupName(exams[0])), el('span', {}, exams.map(e => { const n = e.name.replace(exams[0].group + ' ', '').replace(/^RRB (?!2)/, ''); return n[0].toUpperCase() + n.slice(1).replaceAll(' ', '\u00a0'); }).join(', ')),
        el('em', {}, only ? c.liveShort : c.files.replace('{n}', files.length))),
      el('div', {className: 'card'},
        el('div', {}, el('ul', {className: 'files'}, ...files.map(f => fileRow(exams[0], f))), files.length < 3 ? notices : ''),
        el('div', {className: 'side'},
          el('h4', {}, c.livePhoto), el('p', {}, only ? c.liveOnly : c.liveToo), tips(app),
          files.length < 3 ? '' : notices)));
  }));
}

function fileRow(e, f) {
  const px = pxRule(f);
  return el('li', {},
    el('h4', {}, title(f)),
    el('b', {}, `${kbRule(f)}, ${TYPES[f.format]}`),
    px ? el('b', {}, f.px.preferred ? say('pxPreferred', {size: px}) : px) : '',
    el('p', {}, [...f.must.map(k => words.eyes[k]), ...f.should.map(k => `${words.eyes[k]} (${words.recommended.toLowerCase()})`)].join(words.stop) + words.stop.trim()),
    f.note ? el('p', {}, words.notes[f.note]) : '',
    el('a', {href: `#${e.id}/${f.id}`, ariaLabel: `${words.card.check}: ${groupName(e)}, ${title(f)}`, onclick: ev => { ev.preventDefault(); openExam(e.id, f.id); $('check').scrollIntoView(); $('panel-title').focus({preventScroll: true}); }}, words.card.check));
}

function drawFailures() {
  const mark = state => el('i', {className: state}, icon(MARK[state]));
  const image = (src, cls) => el('img', {src: here(src), alt: '', className: cls || '', loading: 'lazy'});
  const pictures = {
    turned: () => [image('cutout.webp', 'side-on'), image('cutout.webp')],
    blurry: () => [image('sign-paper.webp', 'blur'), image('sign-clean.webp')],
    capitals: () => [el('span', {className: 'caps'}, 'AADHYA'), image('sign-clean.webp')],
    three: () => [image('sign-clean.webp', 'one'), el('span', {className: 'three'}, image('sign-clean.webp'), image('sign-clean.webp'), image('sign-clean.webp'))],
  };
  $('failures').replaceChildren(...words.failures.map(f => {
    const [bad, good] = pictures[f.id] ? pictures[f.id]() : [f.bad, f.good].map(x => el('b', {}, x));
    return el('li', {},
      el('div', {className: 'pairing', ariaHidden: 'true'}, el('div', {className: 'no'}, bad, mark('fail')), el('div', {className: 'yes'}, good, mark('pass'))),
      f.where ? el('small', {}, f.where) : '',
      el('h3', {}, f.title),
      el('p', {}, f.fix),
      f.app ? el('a', {href: f.link}, f.app) : '');
  }));
}

try {
  [rules, words] = await Promise.all([json('rules.json'), json('en.json')]);
  start();
} catch (e) {
  console.error(e);
  $('panel-body').replaceChildren(el('p', {}, $('panel-body').dataset.error));
}
