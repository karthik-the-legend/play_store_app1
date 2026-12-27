// Shared by every page: language, small DOM helpers, the menu, choosing files and saving results.
export const PLAY = 'https://play.google.com/store/apps/details?id=app.formkit';
export const lang = new URLSearchParams(location.search).get('lang') === 'hi' ? 'hi' : 'en';
export const $ = id => document.getElementById(id);
export const here = name => new URL(name, import.meta.url).href;
export const json = async name => { const r = await fetch(here(name)); if (!r.ok) throw new Error(name); return r.json(); };

// English text is the key, so the pages read normally and a missing translation falls back to English.
const words = lang === 'hi' ? await json('hi-site.json').catch(() => ({})) : {};
export const t = (text, values) => (words[text] || text).replace(/\{(\w+)\}/g, (all, k) => values && k in values ? values[k] : all);

export const el = (tag, props, ...kids) => {
  const n = document.createElement(tag);
  for (const [k, v] of Object.entries(props || {})) k in n ? n[k] = v : n.setAttribute(k, v);
  n.append(...kids.flat().filter(k => k != null && k !== ''));
  return n;
};
export const icon = name => { const x = document.createElement('template'); x.innerHTML = `<svg class="i" aria-hidden="true"><use href="${here('icons.svg')}#${name}"/></svg>`; return x.content.firstChild; };

/** Bytes as people read them. Decimals only where rounding would hide something. */
export const size = b => b >= 999500 ? `${(b / 1e6).toFixed(1)} MB` : b < 1000 ? `${b} B` : b < 9950 ? `${(b / 1000).toFixed(1)} KB` : `${Math.round(b / 1000)} KB`;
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

function translate() {
  document.documentElement.lang = 'hi';
  const walk = document.createTreeWalker(document.documentElement, NodeFilter.SHOW_TEXT);
  for (let n; (n = walk.nextNode());) {
    const text = n.data.trim().replace(/\s+/g, ' ');
    if (words[text]) n.data = n.data.replace(n.data.trim(), words[text]);
  }
  for (const a of ['alt', 'aria-label', 'placeholder', 'content']) for (const n of document.querySelectorAll(`[${a}]`)) {
    const w = words[n.getAttribute(a)];
    if (w) n.setAttribute(a, w);
  }
  for (const a of document.querySelectorAll('a[href]')) a.setAttribute('href', local(a.getAttribute('href')));
  const s = document.querySelector('.lang');
  if (s) { s.textContent = 'English'; s.lang = 'en'; s.href = location.pathname; }
  const note = document.querySelector('[data-review]');
  if (note) note.hidden = false;
}
/** The same address, keeping Hindi. */
export function local(href) {
  if (lang === 'en' || !/^(?!#|mailto:|[a-z]+:\/\/)/.test(href) || /privacy-policy|lang=/.test(href)) return href;
  const [, path, query, hash] = href.match(/^([^?#]*)(\?[^#]*)?(#.*)?$/);
  return path + (query ? query + '&' : '?') + 'lang=hi' + (hash || '');
}

if (lang === 'hi') translate();
document.documentElement.classList.add('ready');
{
  const s = document.querySelector('.lang');
  if (s) s.addEventListener('click', () => {
    const u = new URL(location.href);
    lang === 'hi' ? u.searchParams.delete('lang') : u.searchParams.set('lang', 'hi');
    s.href = u.href;
  });
  const menu = document.querySelector('.menu'), panel = document.querySelector('.top nav');
  if (menu) {
    const set = open => { menu.setAttribute('aria-expanded', open); panel.classList.toggle('open', open); };
    menu.onclick = () => set(menu.getAttribute('aria-expanded') !== 'true');
    panel.addEventListener('click', e => { if (e.target.closest('a')) set(false); });
    addEventListener('keydown', e => { if (e.key === 'Escape' && panel.classList.contains('open')) { set(false); menu.focus(); } });
    document.addEventListener('click', e => { if (!e.target.closest('.top')) set(false); });
  }
}

// A tapped card grows into the page it opens. Both ends share a view-transition-name: the card gets it here, the page has it in site.css.
{
  const name = card => { for (const c of document.querySelectorAll('.tool,.bodies a')) c.style.viewTransitionName = c === card ? 'desk' : ''; };
  document.addEventListener('click', e => { const card = e.target.closest('.tool,.bodies a'); if (card && !(e.ctrlKey || e.metaKey || e.shiftKey)) name(card); });
  // Coming back, the page shrinks into the same card. After that no card may keep the name, or the next page would grow out of the wrong one.
  addEventListener('pagereveal', e => { e.viewTransition?.ready.catch(() => {}); const done = () => name(); e.viewTransition ? e.viewTransition.finished.then(done, done) : done(); });
}

/** Wires one place to choose, drop or paste files. */
export function intake(zone, input, take) {
  const give = list => { const files = [...list]; if (files.length) take(input.multiple ? files : files.slice(0, 1)); };
  input.addEventListener('change', () => { const files = [...input.files]; input.value = ''; give(files); });
  let depth = 0;
  const over = on => zone.classList.toggle('over', on);
  zone.addEventListener('dragenter', e => { e.preventDefault(); depth++; over(true); });
  zone.addEventListener('dragover', e => e.preventDefault());
  zone.addEventListener('dragleave', () => { if (--depth <= 0) { depth = 0; over(false); } });
  zone.addEventListener('drop', e => { e.preventDefault(); depth = 0; over(false); give(e.dataTransfer.files); });
  addEventListener('paste', e => { if (e.clipboardData?.files.length) give(e.clipboardData.files); });
}

export function save(blob, name) {
  const url = URL.createObjectURL(blob);
  const a = el('a', {href: url, download: name});
  document.body.append(a); a.click(); a.remove();
  setTimeout(() => URL.revokeObjectURL(url), 60000);
}
export const baseName = name => (name || 'file').replace(/\.[^.]+$/, '').replace(/[^\p{L}\p{M}\p{N}._ -]+/gu, '').trim().slice(0, 60) || 'file';

/** Tabs that are links (#passport), so each tool has its own address and the back button works. */
export function tabs(show) {
  const links = [...document.querySelectorAll('.tabs a')], names = links.map(a => a.hash.slice(1));
  const go = () => {
    const name = names.includes(location.hash.slice(1)) ? location.hash.slice(1) : names[0];
    links.forEach((a, i) => names[i] === name ? a.setAttribute('aria-current', 'page') : a.removeAttribute('aria-current'));
    const now = links[names.indexOf(name)];
    now.parentElement.scrollTo?.({left: now.offsetLeft - 40});
    for (const n of document.querySelectorAll('[data-for]')) n.hidden = !n.dataset.for.split(' ').includes(name);
    document.title = `${now.textContent.trim()} | FormKit`;
    show(name);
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
