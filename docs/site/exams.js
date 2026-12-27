// The exam check. Every number comes from rules.json, which a test keeps the same as the app's own rules.
import {inspect, judge} from './check.js';
import {$, el, here, icon, json, lang, local} from './ui.js';

const TYPES = {jpg: 'JPG', png: 'PNG', pdf: 'PDF', webp: 'WebP', gif: 'GIF', heic: 'HEIC', avif: 'AVIF', bmp: 'BMP'};
const MARK = {pass: 'check', fail: 'x', risk: 'triangle-alert'}, ORDER = ['size', 'format', 'pixels', 'damaged', 'sideways'];
// Past these a cheap phone may run out of memory drawing the picture. The check itself still works.
const PREVIEW_BYTES = 40e6, PREVIEW_PIXELS = 60e6;
let rules, words, exam, rule, turn = 0, shownUrl, current;
const say = (key, values = {}) => words[key].replace(/\{(\w+)\}/g, (_, k) => values[k]);
const out = (href, text) => el('a', {href, target: '_blank', rel: 'noopener'}, text);

try {
  [rules, words] = await Promise.all([json('rules.json'), json(lang + '.json')]);
  start();
} catch (e) {
  console.error(e);
  $('need').replaceChildren(el('p', {}, $('need').dataset.error));
}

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
  return new Date(Date.UTC(y, m - 1, d || 1)).toLocaleDateString(lang + '-IN', {timeZone: 'UTC', year: 'numeric', month: lang === 'hi' ? 'long' : 'short', ...(d && {day: 'numeric'})});
}
function groupName(e) { return words.groups[e.group] || e.group; }
const chosen = () => document.querySelector('[name=doc]:checked').value;

function start() {
  for (const r of document.querySelectorAll('[name=body]')) {
    r.disabled = false;
    r.nextElementSibling.textContent = groupName(rules.exams.find(e => e.app === r.value));
    r.onchange = () => { pickExam(rules.exams.find(e => e.app === r.value).id, chosen()); remember(); };
  }
  $('exam').disabled = $('go').disabled = false;
  const fromHash = () => { const [id, file] = decodeURIComponent(location.hash.slice(1)).split('/'); return rules.exams.some(e => e.id === id) && [id, file]; };
  pickExam(...(fromHash() || [rules.exams[0].id]));
  if (fromHash()) scrollTo(0, 0);
  addEventListener('hashchange', () => { const h = fromHash(); if (h) { pickExam(...h); $('check').scrollIntoView(); } });
  $('exam').onchange = () => { pickExam($('exam').value, chosen()); remember(); };
  $('go').onclick = () => $('input').click();
  $('input').onchange = () => { const f = $('input').files[0]; $('input').value = ''; if (f) check(f); };
  const zone = $('tool');
  zone.ondragover = e => { e.preventDefault(); if (rule) zone.classList.add('over'); };
  zone.ondragleave = e => { if (!zone.contains(e.relatedTarget)) zone.classList.remove('over'); };
  zone.ondrop = e => { e.preventDefault(); zone.classList.remove('over'); if (rule && e.dataTransfer.files[0]) check(e.dataTransfer.files[0]); };
  drawExams();
  drawFailures();
}
function remember() { history.replaceState(null, '', `#${exam.id}/${chosen()}`); }

function pickExam(id, file) {
  exam = rules.exams.find(e => e.id === id);
  const same = rules.exams.filter(e => e.app === exam.app);
  document.querySelector(`[name=body][value=${exam.app}]`).checked = true;
  $('exam').replaceChildren(...same.map(e => el('option', {value: e.id}, e.name)));
  $('exam').value = id;
  const files = rules.files[exam.files].map(f => [f.id, words.files[f.id]]);
  if (exam.live === 'only') files.unshift(['photo', words.livePhoto]);
  $('file').replaceChildren(...files.map(([v, name]) => el('label', {}, el('input', {type: 'radio', name: 'doc', value: v, onchange: () => { pickFile(v); remember(); }}), el('span', {}, name))));
  // Someone who came for a live-photo exam still has a signature to check, so start there.
  const has = f => files.some(o => o[0] === f);
  pickFile(file && has(file) ? file : exam.live === 'only' ? 'signature' : files[0][0]);
}

function pickFile(id) {
  rule = rules.files[exam.files].find(f => f.id === id);
  document.querySelector(`[name=doc][value=${id}]`).checked = true;
  turn++;
  closeResult();
  $('source').replaceChildren(out(exam.notice.url, `${exam.notice.title}, ${when(exam.notice.date)}`), el('span', {}, say('lastChecked', {date: when(rules.checked)})));
  $('live').replaceChildren(...(id === 'photo' && exam.live === 'also' ? [el('details', {}, el('summary', {}, words.liveHow), tips(exam.app))] : []));
  $('drop').hidden = !rule;
  const step = el('h2', {}, el('i', {}, '3'), words.step3);
  if (!rule) {
    $('need').replaceChildren(step, el('b', {className: 'long'}, words.liveOnlyTitle), el('p', {}, words.liveOnlyBody), tips(exam.app),
      el('button', {type: 'button', className: 'btn', onclick: () => { pickFile('signature'); remember(); $('go').focus(); }}, words.liveOnlyButton));
    return;
  }
  const px = pxRule(rule);
  $('need').replaceChildren(step,
    el('span', {}, words.asks),
    el('b', {}, `${kbRule(rule)}, ${TYPES[rule.format]}`),
    px ? el('b', {}, rule.px.preferred ? say('pxPreferred', {size: px}) : px) : '',
    rule.note ? el('p', {}, words.notes[rule.note]) : '');
  $('gotext').textContent = words.choose[id];
  $('go').textContent = words.select;
  $('input').accept = rule.format === 'pdf' ? 'application/pdf,image/*' : 'image/*';
}

function closeResult() {
  $('tool').classList.remove('done');
  $('result').replaceChildren();
  $('status').textContent = '';
  if (shownUrl) { URL.revokeObjectURL(shownUrl); shownUrl = null; }
}

async function check(file) {
  if (!rule) return;
  const mine = ++turn, forExam = exam, forRule = rule;
  current = file;
  $('status').textContent = words.checking;
  if (!file.size) return problem(words.empty);
  let info;
  try { info = await inspect(file); } catch { if (mine === turn) problem(words.unreadable); return; }
  if (mine !== turn) return;
  const url = URL.createObjectURL(file);
  const drawable = !info.damaged && !['pdf', 'heic', 'other'].includes(info.type) && file.size <= PREVIEW_BYTES && !(info.w * info.h > PREVIEW_PIXELS);
  let img = null;
  if (drawable) {
    img = el('img', {alt: words.previewAlt, decoding: 'async', src: url});
    img.onerror = () => { if (mine === turn) show(forExam, forRule, {...info, damaged: true}, null, false); };
    // WebP and the like: the header doesn't say the size simply, but the picture does.
    if (!info.w) img.onload = () => { if (mine === turn) { info.w = img.naturalWidth; info.h = img.naturalHeight; show(forExam, forRule, info, img, false); } };
  }
  if (shownUrl) URL.revokeObjectURL(shownUrl);
  shownUrl = url;
  show(forExam, forRule, info, img, true);
}

function problem(text) {
  closeResult();
  $('result').append(el('h2', {tabIndex: -1}, text), actions());
  $('tool').classList.add('done');
  $('result').firstChild.focus({preventScroll: true});
  toResult();
}
const toResult = () => { const top = $('result').getBoundingClientRect().top; if (top < 70 || top > innerHeight * .5) scrollTo({top: scrollY + top - 84, behavior: 'instant'}); };

function show(forExam, forRule, info, img, first) {
  const lines = judge(forRule, info), has = what => lines.some(l => l.what === what);
  // The two checks that are only news when they fail still get a line, so the report shows everything that was looked at.
  if (!has('damaged') && ['jpg', 'png'].includes(info.type)) lines.push({what: 'damaged', state: 'pass'});
  if (!has('sideways') && !info.damaged && info.type === 'jpg') lines.push({what: 'sideways', state: 'pass'});
  const rank = {fail: 0, risk: 1, pass: 2};
  lines.sort((a, b) => rank[a.state] - rank[b.state] || ORDER.indexOf(a.what) - ORDER.indexOf(b.what));
  const fails = lines.filter(l => l.state === 'fail').length, risks = lines.some(l => l.state === 'risk');
  const title = fails ? fails === 1 ? words.problem : say('problems', {n: fails}) : risks ? words.maybe : words.ready;
  const body = fails ? '' : risks ? words.maybeBody : words.readyBody;
  const verdict = fails ? 'fail' : risks ? 'risk' : 'pass';
  const heading = el('h2', {tabIndex: -1}, title);
  $('result').replaceChildren(
    el('div', {className: `sum ${verdict}`},
      el('div', {className: 'pic'}, img || el('span', {}, TYPES[info.type] || words.noPreview), el('i', {}, icon(MARK[verdict]))),
      el('div', {}, heading, el('p', {}, say('report', {file: words.files[forRule.id]}), el('br'), forExam.name))),
    body ? el('p', {className: 'body'}, body) : '',
    el('ul', {className: 'lines'}, ...lines.map(l => line(forRule, info, l))),
    fixer(forExam, forRule, info, lines) || '',
    eyes(forRule),
    actions());
  $('tool').classList.add('done');
  // Focus lands on the heading, which reads out the verdict. This adds the reasons.
  $('status').textContent = lines.filter(l => l.state !== 'pass').map(l => `${words.checks[l.what]}, ${words[l.state]}: ${describe(forRule, info, l).slice(0, 2).join(', ')}`).join(words.stop) || body;
  if (first) { heading.focus({preventScroll: true}); toResult(); }
}

/** One button that opens the right tool with this rule filled in. The file is handed straight to that tab, on this device. */
function fixer(e, r, info, lines) {
  const bad = lines.filter(l => l.state !== 'pass');
  if (!bad.length || info.damaged || info.type === 'heic' || info.type === 'other') return null;
  const small = lines.some(l => l.what === 'size' && l.why === 'small');
  let to;
  if (r.format === 'pdf') { if (info.type !== 'pdf') to = 'pdf.html?for=#images'; else if (!small) to = 'pdf.html?for=#compress'; }
  else if (info.type !== 'pdf') to = r.id === 'signature' ? 'signature.html?for=#photo' : 'photo.html?for=#resize';
  if (!to) return null;
  const file = current, address = local(to.replace('for=', `for=${e.id}/${r.id}`));
  return el('div', {className: 'fixer'}, el('a', {className: 'btn', href: address, onclick: ev => {
    const tab = open(address, '_blank');
    if (!tab) return;
    ev.preventDefault();
    const give = m => { if (m.source === tab && m.origin === location.origin && m.data === 'formkit-ready') { removeEventListener('message', give); tab.postMessage({formkit: file}, location.origin); } };
    addEventListener('message', give);
  }}, words.fixIt, icon('arrow-right')), el('p', {}, words.fixNote));
}

// Decimals where rounding would hide the reason: 50.4 KB isn't "50 KB, needs 20–50 KB, risky".
function sizeText(size, state) {
  if (size >= 1e6) return `${(size / 1e6).toFixed(1)} MB`;
  const kb = size / 1000;
  return state === 'pass' ? `${Math.round(kb)} KB` : `${Number(kb < 100 ? kb.toFixed(1) : kb.toFixed(0))} KB`;
}

/** What the file has, what the notice wants, and how to fix it. */
function describe(r, info, l) {
  const [min, max] = r.kb, format = TYPES[r.format], found = TYPES[info.type] || words.otherFormat;
  if (l.what === 'size') return [sizeText(info.size, l.state), say('needs', {rule: kbRule(r)}), l.why === 'edge' ? words.fixEdge : l.why === 'small' ? say('fixTooSmall', {min}) : say(r.below ? 'fixTooBigBelow' : 'fixTooBig', {max})];
  if (l.what === 'format') {
    if (l.state === 'pass') return [format, say('needs', {rule: format})];
    return [say('notFormat', {found, format}), say('needs', {rule: format}), l.why === 'renamed' ? say('fixRenamed', {ext: '.' + l.ext, found, format}) : say('fixFormat', {format})];
  }
  if (l.what === 'pixels') {
    const [w, h] = r.px.make, wants = say(r.px.preferred ? 'prefers' : 'needs', {rule: pxRule(r)});
    if (l.why === 'unknown') return [words.unknownPixels, wants, say('fixPixelsUnknown', {format})];
    return [say('pxExact', info), wants, say(r.px.preferred ? 'fixPreferred' : 'fixPixels', {w, h})];
  }
  if (l.what === 'sideways') return l.state === 'pass' ? [words.upright, words.uprightNeeds] : [words.sideways, words.sidewaysNeeds, words.fixSideways];
  return l.state === 'pass' ? [words.whole, words.wholeNeeds] : [words.damaged, words.damagedNeeds, words.fixDamaged];
}

function line(r, info, l) {
  const [has, wants, fix] = describe(r, info, l);
  return el('li', {className: l.state},
    el('span', {}, words.checks[l.what]),
    el('em', {}, icon(MARK[l.state]), words[l.state]),
    el('b', {}, has),
    el('small', {}, wants),
    l.state === 'pass' ? '' : el('p', {}, fix));
}

function eyes(r) {
  return el('fieldset', {className: 'eyes'},
    el('legend', {}, icon('eye'), words.eye),
    el('p', {}, words.eyeBody),
    ...r.eye.map(k => el('label', {}, el('input', {type: 'checkbox'}), words.eyes[k])));
}

function actions() {
  return el('div', {className: 'next'},
    el('button', {type: 'button', className: 'btn line', onclick: () => $('input').click()}, words.another),
    el('button', {type: 'button', className: 'plain', onclick: () => { turn++; closeResult(); document.querySelector('[name=body]:checked').focus(); }}, words.change));
}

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
      el('p', {}, say('lastChecked', {date: when(rules.checked)})),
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
    el('h4', {}, words.files[f.id]),
    el('b', {}, `${kbRule(f)}, ${TYPES[f.format]}`),
    px ? el('b', {}, f.px.preferred ? say('pxPreferred', {size: px}) : px) : '',
    el('p', {}, f.eye.map(k => words.eyes[k]).join(words.stop) + words.stop.trim()),
    f.note ? el('p', {}, words.notes[f.note]) : '',
    el('a', {href: `#${e.id}/${f.id}`, ariaLabel: `${words.card.check}: ${groupName(e)}, ${words.files[f.id]}`, onclick: ev => { ev.preventDefault(); pickExam(e.id, f.id); remember(); $('check').scrollIntoView(); $('go').focus({preventScroll: true}); }}, words.card.check));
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
      f.app ? el('a', {href: local(f.link)}, f.app) : '');
  }));
}
