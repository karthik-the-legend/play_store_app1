// Measures a file and judges it. Reads only the few bytes it needs, so a huge photo can't stall a cheap phone.
const bytes = async (blob, from, length) => new DataView(await blob.slice(from, from + length).arrayBuffer());
const text = (view, from, length) => { let s = ''; for (let i = from; i < Math.min(from + length, view.byteLength); i++) s += String.fromCharCode(view.getUint8(i)); return s; };

// The turn a camera notes down instead of turning the pixels. 1 means none.
function orientation(view) {
  if (text(view, 0, 4) !== 'Exif' || view.byteLength < 16) return 1;
  const little = text(view, 6, 2) === 'II', start = 6 + view.getUint32(10, little);
  if (start + 2 > view.byteLength) return 1;
  for (let i = 0, n = view.getUint16(start, little); i < n; i++) {
    const at = start + 2 + i * 12;
    if (at + 12 > view.byteLength) break;
    if (view.getUint16(at, little) === 0x0112) return view.getUint16(at + 8, little);
  }
  return 1;
}

async function jpeg(blob) {
  let at = 2, turn = 1;
  while (at + 4 <= blob.size) {
    const head = await bytes(blob, at, 9);
    if (head.getUint8(0) !== 0xFF) break;
    const marker = head.getUint8(1);
    if (marker === 0xFF) { at++; continue; }
    if (marker === 0x01 || (marker >= 0xD0 && marker <= 0xD8)) { at += 2; continue; }
    if (marker === 0xD9 || marker === 0xDA) break;
    const length = head.getUint16(2);
    if (length < 2) break;
    if (marker >= 0xC0 && marker <= 0xCF && marker !== 0xC4 && marker !== 0xC8 && marker !== 0xCC) {
      return head.byteLength < 9 ? {} : {w: head.getUint16(7), h: head.getUint16(5), turn, at};
    }
    if (marker === 0xE1 && turn === 1) turn = orientation(await bytes(blob, at + 4, Math.min(length - 2, 4096)));
    at += 2 + length;
  }
  return {};
}

// A half-copied file still has a good header, and often still opens. Only its missing end gives it away.
// Files too big to search are far over every limit anyway.
const SEARCH_BYTES = 5e6;
async function cutOff(file, from, end) {
  if (file.size > SEARCH_BYTES) return false;
  const data = new Uint8Array(await file.slice(from).arrayBuffer());
  for (let i = data.length - end.length; i >= 0; i--) if (end.every((b, k) => data[i + k] === b)) return false;
  return true;
}

export async function inspect(file) {
  const info = await identify(file);
  if (info.type === 'jpg') info.damaged = !info.w || await cutOff(file, info.at, [0xFF, 0xD9]);
  if (info.type === 'png') info.damaged = await cutOff(file, 0, [0x49, 0x45, 0x4E, 0x44]);
  return info;
}

async function identify(file) {
  const head = await bytes(file, 0, 32), start = text(head, 0, 32), info = {size: file.size, name: file.name || ''};
  if (start.startsWith('\xFF\xD8\xFF')) return {...info, type: 'jpg', ...await jpeg(file)};
  if (start.startsWith('\x89PNG') && head.byteLength >= 24) return {...info, type: 'png', w: head.getUint32(16), h: head.getUint32(20)};
  if (start.trimStart().startsWith('%PDF')) return {...info, type: 'pdf'};
  if (start.startsWith('RIFF') && start.slice(8, 12) === 'WEBP') return {...info, type: 'webp'};
  if (start.startsWith('GIF8')) return {...info, type: 'gif', w: head.getUint16(6, true), h: head.getUint16(8, true)};
  if (start.slice(4, 8) === 'ftyp') return {...info, type: /^(hei|hev|mif|msf)/.test(start.slice(8, 12)) ? 'heic' : start.slice(8, 11) === 'avi' ? 'avif' : 'other'};
  if (start.startsWith('BM')) return {...info, type: 'bmp'};
  return {...info, type: 'other'};
}

// Some sites divide by 1000 and some by 1024. Pass suits both, fail suits neither, risk depends on the site.
export function judgeSize(size, [min, max], below) {
  const low = min || 0, over = (limit) => below ? size >= limit : size > limit;
  if (size >= low * 1024 && !over(max * 1000)) return {state: 'pass'};
  if (size >= low * 1000 && !over(max * 1024)) return {state: 'risk', why: 'edge'};
  return {state: 'fail', why: size < low * 1000 ? 'small' : 'big'};
}

// A4 is 595 by 842 points, either way round. Scanners round it differently, so a couple of millimetres pass.
const isA4 = ([w, h]) => Math.abs(Math.min(w, h) - 595) <= 8 && Math.abs(Math.max(w, h) - 842) <= 8;

export function judge(rule, info) {
  const lines = [{what: 'size', ...judgeSize(info.size, rule.kb, rule.below)}];
  const rightFormat = info.type === rule.format;
  const ext = (info.name.match(/\.([a-z0-9]+)$/i) || [])[1]?.toLowerCase();
  const claims = ext === 'jpeg' ? 'jpg' : ext;
  lines.push({what: 'format', state: rightFormat ? 'pass' : 'fail', why: !rightFormat && claims === rule.format ? 'renamed' : 'format', ext});
  if (info.locked) lines.push({what: 'damaged', state: 'fail', why: 'locked'});
  if (rule.page === 'a4' && info.points && !info.damaged) lines.push({what: 'page', state: info.points.every(isA4) ? 'pass' : 'fail'});
  // The file's name is a rule only where the notice names one. A copy saved twice becomes "photo (1)", which doesn't match either.
  if (rule.named && rightFormat) lines.push({what: 'name', state: info.name.replace(/\.[^.]+$/, '').toLowerCase() === rule.named ? 'pass' : 'fail'});
  if (rule.px && info.type !== 'pdf' && !(info.damaged && !info.w)) {
    const {min, max, preferred} = rule.px, known = info.w > 0 && info.h > 0;
    const fits = known && info.w >= min[0] && info.h >= min[1] && (!max || (info.w <= max[0] && info.h <= max[1]));
    lines.push({what: 'pixels', state: fits ? 'pass' : !known ? 'risk' : preferred ? 'note' : 'fail', why: known ? preferred ? 'preferred' : 'pixels' : 'unknown'});
  }
  if (info.damaged && !info.locked) lines.push({what: 'damaged', state: 'fail', why: 'damaged'});
  else if (info.turn > 1) lines.push({what: 'sideways', state: 'risk'});
  // Problems first: that's what someone in a hurry came for.
  const order = {fail: 0, risk: 1, note: 2, pass: 3};
  return lines.sort((a, b) => order[a.state] - order[b.state]);
}
