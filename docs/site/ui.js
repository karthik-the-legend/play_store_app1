// Shared by every page: small DOM helpers, the menu, choosing files and saving results.
export const PLAY = 'https://play.google.com/store/apps/details?id=app.formkit';
export const $ = id => document.getElementById(id);
export const here = name => new URL(name, import.meta.url).href;
export const json = async name => { const r = await fetch(here(name)); if (!r.ok) throw new Error(name); return r.json(); };

/** Fills the {blanks} in a sentence. */
export const t = (text, values) => text.replace(/\{(\w+)\}/g, (all, k) => values && k in values ? values[k] : all);

export const el = (tag, props, ...kids) => {
  const n = document.createElement(tag);
  for (const [k, v] of Object.entries(props || {})) k in n ? n[k] = v : n.setAttribute(k, v);
  n.append(...kids.flat().filter(k => k != null && k !== ''));
  return n;
};
export const icon = name => { const x = document.createElement('template'); x.innerHTML = `<svg class="i" aria-hidden="true"><use href="${here('icons.svg')}#${name}"/></svg>`; return x.content.firstChild; };

/** Bytes as people read them. Decimals only where rounding would hide something. */
export const size = b => b >= 999500 ? `${(b / 1e6).toFixed(1)}\u00a0MB` : b < 1000 ? `${b}\u00a0B` : b < 9950 ? `${(b / 1000).toFixed(1)}\u00a0KB` : `${Math.round(b / 1000)}\u00a0KB`;
/** Shows a size, counting down to it from a bigger one. Screen readers get only the real number. */
export function count(node, from, to) {
  if (!(from > to) || matchMedia('(prefers-reduced-motion:reduce)').matches) { node.textContent = size(to); return node; }
  const show = el('span', {'aria-hidden': 'true'}, size(from)), began = performance.now();
  node.replaceChildren(el('span', {className: 'hide'}, size(to)), show);
  const step = now => {
    const p = Math.min(1, Math.max(0, now - began) / 800), eased = 1 - (1 - p) ** 3;
    show.textContent = p < 1 ? size(Math.round(from * (to / from) ** eased)) : size(to);
    if (p < 1) requestAnimationFrame(step);
  };
  requestAnimationFrame(step);
  return node;
}
export const px = (w, h) => `${w}×${h}`;
export const later = (ms, run) => { let id; return (...a) => { clearTimeout(id); id = setTimeout(() => run(...a), ms); }; };
export const pause = () => new Promise(r => setTimeout(r, 0));

/** A message for the person, not a bug: shown as it is. */
export class Notice extends Error {}

document.documentElement.classList.add('ready');
{
  // Dialogs close with their X, with Escape, by choosing a link, or by tapping outside them. Focus then goes back to where it was.
  for (const d of document.querySelectorAll('dialog')) d.addEventListener('click', e => { if (e.target === d || e.target.closest('[data-close],a')) d.close(); });
  const menu = document.querySelector('.menu'), drawer = document.querySelector('.drawer');
  if (menu && drawer) {
    menu.onclick = () => { drawer.showModal(); menu.setAttribute('aria-expanded', true); };
    drawer.addEventListener('close', () => menu.setAttribute('aria-expanded', false));
    matchMedia('(min-width:1121px)').addEventListener('change', e => { if (e.matches && drawer.open) drawer.close(); });
  }
  // Settings fold away on a phone. A wide screen has room for them, so there they are always open.
  const settings = $('settings'), wide = matchMedia('(min-width:900px)');
  if (settings) wide.addEventListener('change', () => { if (wide.matches) settings.open = true; });
  // Long pages of text get a list of their headings.
  const doc = document.querySelector('.doc'), heads = doc ? [...doc.querySelectorAll('h2')] : [];
  if (heads.length > 4) {
    const toc = el('nav', {className: 'toc', ariaLabel: t('On this page')}, el('details', {open: matchMedia('(min-width:960px)').matches}, el('summary', {}, t('On this page')), el('ul', {}, ...heads.map((h, i) => { h.id ||= `part-${i + 1}`; return el('li', {}, el('a', {href: `#${h.id}`}, h.textContent)); }))));
    doc.before(el('div', {className: 'reading'}, toc)); doc.previousElementSibling.append(doc);
  }
}

/** Opens a tool in a new tab and hands it the file directly. Nothing is stored or uploaded on the way. */
export function openWith(address, file) {
  const tab = open(address, '_blank');
  if (!tab) return false;
  const give = m => { if (m.source === tab && m.origin === location.origin && m.data === 'formkit-ready') { removeEventListener('message', give); tab.postMessage({formkit: file}, location.origin); } };
  addEventListener('message', give);
  return true;
}
/** The other end: takes the file from the page that opened this one. */
export function handedOver(take) {
  if (!window.opener) return;
  addEventListener('message', e => { if (e.origin === location.origin && e.data?.formkit instanceof File) take([e.data.formkit]); });
  try { window.opener.postMessage('formkit-ready', location.origin); } catch { /* opened from another site */ }
}

// A tapped card grows into the page it opens. Both ends share a view-transition-name: the card gets it here, the page has it in site.css.
{
  const name = card => { for (const c of document.querySelectorAll('.asks a,.papers li a')) c.style.viewTransitionName = c === card ? 'desk' : ''; };
  document.addEventListener('click', e => { const card = e.target.closest('.asks a,.papers li a'); if (card && !(e.ctrlKey || e.metaKey || e.shiftKey)) name(card); });
  // Coming back, the page shrinks into the same card. After that no card may keep the name, or the next page would grow out of the wrong one.
  addEventListener('pagereveal', e => { e.viewTransition?.ready.catch(() => {}); const done = () => name(); e.viewTransition ? e.viewTransition.finished.then(done, done) : done(); });
}

/** Wires one place to choose, drop or paste files. */
export function intake(zone, input, take, paste = true) {
  const give = list => { const files = [...list]; if (files.length) take(input.multiple ? files : files.slice(0, 1)); };
  input.addEventListener('change', () => { const files = [...input.files]; input.value = ''; give(files); });
  let depth = 0;
  const over = on => zone.classList.toggle('over', on);
  zone.addEventListener('dragenter', e => { e.preventDefault(); depth++; over(true); });
  zone.addEventListener('dragover', e => e.preventDefault());
  zone.addEventListener('dragleave', () => { if (--depth <= 0) { depth = 0; over(false); } });
  zone.addEventListener('drop', e => { e.preventDefault(); depth = 0; over(false); give(e.dataTransfer.files); });
  if (paste) addEventListener('paste', e => { if (e.clipboardData?.files.length) give(e.clipboardData.files); });
}

/** When the exam workspace opened this tab, a finished file can go straight back to its place in the checklist. */
export function handBack(want) {
  if (!window.opener) return;
  const b = el('button', {type: 'button', className: 'btn', disabled: $('save').disabled, onclick: () => { back = want; $('save').click(); back = null; }}, icon('file-check'), t('Use in my checklist'));
  $('save').before(b); $('save').classList.add('line');
  new MutationObserver(() => { b.disabled = $('save').disabled; }).observe($('save'), {attributeFilter: ['disabled']});
}
let back = null;

export function save(blob, name) {
  if (back) { window.opener.postMessage({formkitDone: new File([blob], name, {type: blob.type}), want: back}, location.origin); window.close(); return; }
  const url = URL.createObjectURL(blob);
  const a = el('a', {href: url, download: name});
  document.body.append(a); a.click(); a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 60000);
}
export const baseName = name => (name || 'file').replace(/\.[^.]+$/, '').replace(/[^\p{L}\p{M}\p{N}._ -]+/gu, '').trim().slice(0, 60) || 'file';

/** Tabs that are links (#passport), so each tool has its own address and the back button works. */
export function tabs(show) {
  const links = [...document.querySelectorAll('.tabs a')], desk = document.querySelector('.desk');
  // A page about one job has no tabs to switch.
  const names = links.length ? links.map(a => a.hash.slice(1)) : [desk.dataset.tool];
  const go = () => {
    const name = names.includes(location.hash.slice(1)) ? location.hash.slice(1) : names[0];
    links.forEach((a, i) => names[i] === name ? a.setAttribute('aria-current', 'page') : a.removeAttribute('aria-current'));
    const now = links[names.indexOf(name)];
    now?.parentElement.scrollTo?.({left: now.offsetLeft - 40});
    for (const n of document.querySelectorAll('[data-for]')) n.hidden = !n.dataset.for.split(' ').includes(name);
    desk.classList.add('tool-chosen');
    if (!desk.dataset.set) document.title = `${now.textContent.trim()} | FormKit`;
    show(name);
    dispatchEvent(new Event('formkit-tool'));
  };
  addEventListener('hashchange', go);
  for (const a of links) a.addEventListener('click', e => { e.preventDefault(); if (location.hash !== a.hash) { history.pushState(null, '', a.hash); go(); } });
  addEventListener('popstate', go);
  go();
}

const TABLE = Uint32Array.from({length: 256}, (_, n) => { for (let k = 0; k < 8; k++) n = n & 1 ? 0xEDB88320 ^ (n >>> 1) : n >>> 1; return n; });
const crc = data => { let c = ~0; for (const b of data) c = TABLE[(c ^ b) & 255] ^ (c >>> 8); return ~c >>> 0; };
/** A plain ZIP. Pictures are already compressed, so the files are only stored. */
export async function zip(files) {
  const parts = [], index = [], utf8 = new TextEncoder();
  let at = 0;
  for (const {name, blob} of files) {
    const data = new Uint8Array(await blob.arrayBuffer()), title = utf8.encode(name), sum = crc(data);
    const head = (signature, extra) => {
      const v = new DataView(new ArrayBuffer(extra ? 46 : 30));
      let o = 0; const u16 = x => { v.setUint16(o, x, true); o += 2; }, u32 = x => { v.setUint32(o, x, true); o += 4; };
      u32(signature); if (extra) u16(20); u16(20); u16(0x800); u16(0); u16(0); u16(0x21); u32(sum); u32(data.length); u32(data.length); u16(title.length); u16(0);
      if (extra) { u16(0); u16(0); u16(0); u32(0); u32(at); }
      return v.buffer;
    };
    index.push(head(0x02014b50, true), title);
    parts.push(head(0x04034b50), title, data);
    at += 30 + title.length + data.length;
  }
  const list = new Blob(index), end = new DataView(new ArrayBuffer(22));
  end.setUint32(0, 0x06054b50, true); end.setUint16(8, files.length, true); end.setUint16(10, files.length, true); end.setUint32(12, list.size, true); end.setUint32(16, at, true);
  return new Blob([...parts, list, end.buffer], {type: 'application/zip'});
}
