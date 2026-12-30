// Writes the website's pages into docs/. Run: node docs/_src/build.mjs
// The parts every page shares (header, footer, tool cards) are here once. GitHub Pages skips folders that start with _.
import {readFileSync, writeFileSync} from 'node:fs';
import {EXAM, LANDINGS} from './landings.mjs';

const at = f => new URL('../' + f, import.meta.url);
const rules = JSON.parse(readFileSync(at('site/rules.json'), 'utf8'));
const HOME = 'https://karthik-the-legend.github.io/play_store_app1/', PLAY = 'https://play.google.com/store/apps/details?id=app.formkit', MAIL = 'karthikks1112@gmail.com';
const icon = name => `<svg class="i" aria-hidden="true"><use href="site/icons.svg#${name}"/></svg>`;
const mark = '<svg class="mark" viewBox="32 25 44 58" aria-hidden="true"><path d="M40 29h20l12 12v34a4 4 0 0 1-4 4H40a4 4 0 0 1-4-4V33a4 4 0 0 1 4-4zM54 48v19M46 59l8 8 8-8"/></svg>';
const face = '<img src="site/face.webp" alt="" width="280" height="368" loading="lazy">', sign = '<img src="site/sign-clean.webp" alt="" width="840" height="400" loading="lazy">';
const art = (name, size = 200) => `<img class="pic" src="site/art/${name}.webp" alt="" width="${size}" height="${size}" loading="lazy">`;
const sheet = (cls = '') => `<i class="pg ${cls}"></i>`;

const TOOLS = {
  photo: {page: 'photo.html', title: 'Photo tools', lead: 'The right size, shape and background for any form.', tools: [
    ['resize', 'Resize Photo', 'Set exact pixels and a KB limit together.', 'scaling', `<span class="shot sized">${face}<b>413 px</b><b>531 px</b></span>`],
    ['compress', 'Compress Photo', 'Get under a KB limit and keep the best quality that fits.', 'minimize-2', '<span class="bars"><i><b>246 KB</b></i><i><b>19 KB</b></i></span>'],
    ['passport', 'Passport Size Photo', '35×45 mm, 2×2 inch or 51×51 mm, with a guide for your head.', 'id-card', `<span class="shot guide">${face}</span>`],
    ['background', 'Change Photo Background', 'White, blue, grey or any colour.', 'paint-bucket', '<span class="swaps"><img src="site/cutout.webp" alt="" loading="lazy"><img src="site/cutout.webp" alt="" loading="lazy"><img src="site/cutout.webp" alt="" loading="lazy"></span>'],
    ['sheet', '4×6 Print Sheet', 'Several copies on one sheet, at their true size.', 'layout-grid', `<span class="tiles">${face.repeat(8)}</span>`]]},
  signature: {page: 'signature.html', title: 'Signature tools', lead: 'From pen and paper to a clean, sharp file.', tools: [
    ['photo', 'Signature Maker', 'Photograph your signature. Shadows and ruled lines come out.', 'signature', `<span class="wipe"><img src="site/sign-paper.webp" alt="" loading="lazy">${sign}</span>`],
    ['remove', 'Signature Background Remover', 'Keep only the ink, on a transparent background.', 'eraser', `<span class="clear">${sign}</span>`],
    ['draw', 'Draw Signature', 'Sign with a finger, pen or mouse.', 'pen-line', '<span class="pen"><svg viewBox="0 0 300 120" aria-hidden="true"><path pathLength="1" d="M18 84c22-6 44-58 58-66 10-5 4 34-2 58 10-26 26-40 34-34 8 7-14 34-2 36 14 2 20-34 32-34 10 0-8 32 4 34 13 1 20-46 30-56 8-7 2 26-6 54 8-20 20-34 28-30 7 5-10 28 2 30 16 2 40-16 78-22"/></svg></span>']]},
  pdf: {page: 'pdf.html', title: 'PDF tools', lead: 'Certificates and marksheets, ready to attach.', tools: [
    ['compress', 'Compress PDF', 'Down to the KB limit your form sets.', 'minimize-2', `<span class="pgs press">${sheet()}${sheet('s')}</span>`],
    ['merge', 'Merge PDF', 'Several files into one, in your order.', 'files', `<span class="pgs join">${sheet()}${sheet()}${sheet()}</span>`],
    ['split', 'Split PDF', 'Keep the pages you need.', 'scissors', `<span class="pgs cut">${sheet()}${sheet('off')}${sheet()}</span>`],
    ['images', 'Image to PDF', 'Photos become A4 pages.', 'file-image', `<span class="pgs pic"><i class="pg">${face}</i></span>`],
    ['pictures', 'PDF to Images', 'Every page as a JPG or PNG.', 'images', `<span class="pgs fan">${sheet()}${sheet()}${sheet()}</span>`],
    ['scan', 'Scan Documents', 'Photograph a page. It comes out flat and white.', 'scan-line', `<span class="pgs scan">${sheet()}</span>`]]},
};

const nav = [['./', 'Home'], ['photo.html', 'Photo tools'], ['signature.html', 'Signature tools'], ['pdf.html', 'PDF tools'], ['exams.html', 'Exam requirements'], ['about.html', 'About']];
// The phone menu. A <dialog>, so the browser keeps focus inside it and Escape closes it.
const drawer = file => `<dialog class="drawer" aria-label="Menu">
  <header><a class="brand" href="./"><span>${mark}</span>FormKit</a><button class="tap" type="button" data-close aria-label="Close">${icon('x')}</button></header>
  <nav aria-label="Main"><a href="./"${file === 'index.html' ? ' aria-current="page"' : ''}>Home</a>
  ${Object.values(TOOLS).map(g => `<details${g.page === file ? ' open' : ''}><summary>${g.title}</summary>${g.tools.map(([id, name, , ico]) => `<a href="${g.page}#${id}">${icon(ico)}${name}</a>`).join('')}</details>`).join('\n  ')}
  <a href="exams.html"${file === 'exams.html' ? ' aria-current="page"' : ''}>Exam requirements</a><a href="about.html"${file === 'about.html' ? ' aria-current="page"' : ''}>About</a></nav>
  <footer><a class="btn" href="${PLAY}" target="_blank" rel="noopener">${icon('smartphone')}Download Android App</a></footer>
</dialog>`;
// The modules each script imports, named in the page so they load together and not one after another.
const imports = (f, seen = new Set()) => { for (const m of readFileSync(at('site/' + f), 'utf8').matchAll(/^(?:import|export) [^;]*?from '\.\/([\w-]+\.js)'/gm)) if (!seen.has(m[1])) { seen.add(m[1]); imports(m[1], seen); } return seen; };
const MODULES = Object.fromEntries([['photo', 'photo.js'], ['signature', 'signature.js'], ['pdf', 'pdf.js'], ['exam', 'exams.js']].map(([k, f]) => [k, [...imports(f)].filter(x => x !== 'ui.js')]));
const LAYOUT = '_layouts/default.html';
// Facts about a page for search engines, taken from what the page itself says.
const facts = (url, {data = [], faq, crumbs}) => {
  const all = [...data];
  if (crumbs) all.push({'@type': 'BreadcrumbList', itemListElement: crumbs.map(([name, href], i) => ({'@type': 'ListItem', position: i + 1, name, item: HOME + (href === './' ? '' : href)}))});
  if (faq) all.push({'@type': 'FAQPage', mainEntity: faq.map(([q, a]) => ({'@type': 'Question', name: q, acceptedAnswer: {'@type': 'Answer', text: a.replace(/<[^>]+>/g, '')}}))});
  return all.length ? `<script type="application/ld+json">${JSON.stringify({'@context': 'https://schema.org', '@graph': all}).replace(/</g, '\\u003c')}</script>\n` : '';
};
const written = [];
function page(file, {title, text, css, first, soon = [], scripts, body, wasm, work, ...about}) {
  if (file.endsWith('.html') && !file.startsWith('_')) written.push(file);
  const url = HOME + (file === 'index.html' ? '' : file);
  let out = `<!doctype html>
<!-- Written by docs/_src/build.mjs. Change it there. -->
<html lang="en">
<head>
<meta charset="utf-8">
<meta http-equiv="Content-Security-Policy" content="default-src 'none'; script-src 'self'${wasm ? " 'wasm-unsafe-eval'" : ''}; worker-src 'self'; style-src 'self' 'unsafe-inline'; img-src 'self' blob: data:; font-src 'self'; connect-src 'self'${wasm ? ' blob:' : ''}; base-uri 'none'; form-action 'none'">
<meta name="viewport" content="width=device-width,initial-scale=1">
<title>${title}</title>
<meta name="description" content="${text}">
<meta name="color-scheme" content="light dark">
<meta name="theme-color" content="#ffffff" media="(prefers-color-scheme: light)">
<meta name="theme-color" content="#0c0f18" media="(prefers-color-scheme: dark)">
<link rel="canonical" href="${url}">
<meta property="og:title" content="${title}">
<meta property="og:description" content="${text}">
<meta property="og:type" content="website">
<meta property="og:url" content="${url}">
<meta property="og:image" content="${HOME}store-assets/feature-graphic-1024x500.png">
<link rel="icon" href="site/icon.png">
<link rel="preload" href="site/jakarta.woff2" as="font" type="font/woff2" crossorigin>
<link rel="preload" href="site/inter.woff2" as="font" type="font/woff2" crossorigin>
<style>@media(prefers-reduced-motion:no-preference){@view-transition{navigation:auto}}</style>
<link rel="stylesheet" href="site/site.css">
${css ? `<link rel="stylesheet" href="site/${css}">\n` : ''}${first ? `<link rel="preload" href="${first}" as="image" fetchpriority="high">\n` : ''}${facts(url, about)}${soon.map(s => `<link rel="modulepreload" href="site/${s}">\n`).join('')}${scripts.map(s => `<script type="module" src="site/${s}"></script>`).join('\n')}
</head>
<body${work ? ' class="working"' : ''}>
<a class="skip" href="#main">Skip to the page</a>
<header class="top"><div class="in">
  <a class="brand" href="./"><span>${mark}</span>FormKit</a>
  <nav aria-label="Main">${nav.map(([h, n]) => `<a href="${h}"${h === file || (h === './' && file === 'index.html') ? ' aria-current="page"' : ''}>${n}</a>`).join('')}</nav>
  <a class="btn small" href="${PLAY}" target="_blank" rel="noopener">Download App</a>
  <button class="menu" type="button" aria-haspopup="dialog" aria-expanded="false" aria-label="Menu">${icon('menu')}</button>
</div></header>
${drawer(file)}
<noscript><p class="noscript">This page needs JavaScript, because your files are prepared in this browser and not on a server. Turn it on, then reload the page.</p></noscript>
<main id="main">
${body}
</main>
<footer><div class="in">
  <div class="foot">
    <div><a class="brand" href="./"><span>${mark}</span>FormKit</a><p>Photos, signatures and PDFs, ready for any form.</p></div>
    <div><h2>Common jobs</h2><ul>${LANDINGS.filter(l => !l.app).map(l => `<li><a href="${l.file}">${l.h1}</a></li>`).join('')}</ul></div>
    <div><h2>Exams</h2><ul>${LANDINGS.filter(l => l.app).map(l => `<li><a href="${l.file}">${l.h1}</a></li>`).join('')}</ul></div>
    <div><h2>Product</h2><ul><li><a href="photo.html">Photo tools</a></li><li><a href="signature.html">Signature tools</a></li><li><a href="pdf.html">PDF tools</a></li><li><a href="exams.html">Exam requirements</a></li></ul></div>
    <div><h2>FormKit</h2><ul><li><a href="about.html">About Us</a></li><li><a href="mailto:${MAIL}">Contact</a></li><li><a href="mailto:${MAIL}?subject=FormKit%20website%3A%20a%20problem">Report a problem</a></li><li><a href="https://github.com/karthik-the-legend/play_store_app1" target="_blank" rel="noopener">Source code</a></li></ul></div>
    <div><h2>Legal and app</h2><ul><li><a href="privacy-policy">Privacy Policy</a></li><li><a href="terms.html">Terms and Conditions</a></li><li><a href="${PLAY}" target="_blank" rel="noopener">Google Play Store</a></li></ul></div>
  </div>
  <p>FormKit is an independent utility platform and is not affiliated with any examination authority.</p>
  <p>Rules change every year; always compare with your official notice.</p>
</div></footer>
</body>
</html>
`;
  // The privacy policy is Markdown, so GitHub Pages fills in its words and its title.
  if (file === LAYOUT) out = out.replace(/<title>[\s\S]*?og:image[^>]*>/, '<meta name="color-scheme" content="light dark">\n{% seo %}');
  writeFileSync(at(file), out);
}

const card = (group, [id, name, text, ico, art]) => `<a class="tool ${group} ${id}" href="${TOOLS[group].page}#${id}">
  <span class="art" aria-hidden="true">${art}</span>
  <span class="what">${icon(ico)}<b>${name}</b><span>${text}</span><em>Open tool ${icon('arrow-right')}</em></span></a>`;
const bodies = [...new Map(rules.exams.map(e => [e.app, rules.exams.filter(x => x.app === e.app)])).values()];
const names = list => list.map(e => { const n = e.name.replace(e.group + ' ', '').replace(/^RRB (?!2)/, '').replace(/ 2026(-27)?$/, ''); return n === 'exams' ? 'All 2026-27 exams' : n; }).join(', ');
const checked = new Date(rules.checked + 'T00:00Z').toLocaleDateString('en-IN', {timeZone: 'UTC', day: 'numeric', month: 'long', year: 'numeric'});

page(LAYOUT, {title: '', text: '', scripts: ['ui.js'], body: '<div class="doc">{{ content }}</div>'});

const links = g => `<ul class="links ${g}">${TOOLS[g].tools.map(([id, name, text, ico]) => `<li><a href="${TOOLS[g].page}#${id}">${icon(ico)}<b>${name}</b><span>${text}</span></a></li>`).join('')}</ul>`;
const ask = (q, a) => `<details><summary>${q}</summary><p>${a}</p></details>`;

const homeFaq = [
  ['Are my files uploaded anywhere?', 'No. The tools run in your browser, on your own device. This website has no server that could receive a file.'],
  ['Will the form definitely accept my file?', 'Nobody can promise that. FormKit checks size, format and pixels, but the exam body can still refuse a photo for another reason.'],
  ['Why does a form ask for a smallest size?', 'A very small file often looks blurry. FormKit reaches the smallest size with better quality or more pixels. It never adds blank data to make a file heavier.'],
  ['Which files can I use?', 'JPG, PNG and WebP pictures, and PDF files. HEIC photos open only in browsers that support them.'],
  ['Does it cost anything?', 'No. Every tool on this website is free, without an account or a watermark.'],
];
const asks = [['“Photo up to 20 KB”', 'resize-photo-to-20kb.html'], ['“Photo up to 50 KB”', 'resize-photo-to-50kb.html'], ['“Photo up to 100 KB”', 'resize-photo-to-100kb.html'], ['“PDF up to 200 KB”', 'compress-pdf-to-200kb.html'], ['“PDF up to 500 KB”', 'compress-pdf-to-500kb.html'], ['“Passport size photograph”', 'passport-size-photo-maker.html'], ['“Signature on a clear background”', 'signature-background-remover.html']];
const go = (href, text) => `<a class="go" href="${href}">${text}${icon('arrow-right')}</a>`;
const okLine = (id, text) => `<p class="ok" id="${id}" role="status">${text}</p>`;
const upload = (id, text, accept) => `<button class="btn line" type="button" id="${id}-pick">${icon('upload')}${text}</button><input type="file" id="${id}-file" accept="${accept}" hidden>`;
const seg = (name, legend, list, cls = '') => `<fieldset class="pick ${cls}"><legend>${legend}</legend>${list.map(([v, l], i) => `<label><input type="radio" name="${name}" value="${v}"${i ? '' : ' checked'}><span>${l}</span></label>`).join('')}</fieldset>`;
const paper = (n, name, i) => `<li data-file="${n}"><span class="sheet3d"><img src="site/samples/${n}.webp" alt="" width="300" height="424" loading="lazy"><i>${i}</i></span><b>${name}</b><span class="turns"><button class="tap back" type="button" data-go="-1" aria-label="Move ${name} earlier">${icon('arrow-right')}</button><button class="tap" type="button" data-go="1" aria-label="Move ${name} later">${icon('arrow-right')}</button></span></li>`;

page('index.html', {
  title: 'FormKit: resize photos, signatures and PDFs for any form',
  text: 'Fit a photo, signature or PDF to the exact KB and pixels your form asks for. It runs in your browser: nothing is uploaded, no account, no watermark.',
  scripts: ['ui.js', 'home.js'], css: 'home.css', first: 'site/sample-view.webp', soon: ['image.js', 'check.js', 'pixels.js'],
  data: [{'@type': 'WebSite', name: 'FormKit', url: HOME, inLanguage: 'en'}],
  faq: homeFaq,
  body: `<section class="hero" id="hero" aria-label="Fit a photo to a limit"><div class="in">
  <div class="say">
    <h1>Get your photo under <span id="hero-limit">50 KB</span>.</h1>
    <p>Pick the limit your form gives. This photo is being resized as you choose, right here in your browser.</p>
  </div>
  <div class="dials">
    <fieldset class="pick limits"><legend>Upload limit</legend>${[20, 50, 100].map(n => `<label><input type="radio" name="limit" value="${n}"${n === 50 ? ' checked' : ''}><span>${n} KB</span></label>`).join('')}<label class="own"><span class="hide">Another limit, in KB</span><input id="limit-own" type="text" inputmode="numeric" autocomplete="off" maxlength="5" placeholder="Other"><i>KB</i></label></fieldset>
    ${seg('shape', 'Size in pixels', [['same', 'Keep mine'], ['413x531', '413×531'], ['200x230', '200×230']], 'shapes')}
  </div>
  <div class="scene">
    <div class="form3d">
      <header aria-hidden="true"><b>Application form</b><span>Sample</span></header>
      <div class="lines3d" aria-hidden="true"><i></i><i></i><i></i><i></i><i></i></div>
      <figure class="fit" id="fit"><img id="hero-before" src="site/sample-view.webp" width="560" height="737" alt="The photo before" fetchpriority="high"><img id="hero-after" src="site/sample-view.webp" width="560" height="737" alt="The photo after it was fitted"><i></i><input type="range" id="hero-at" min="0" max="100" value="50" aria-label="Compare the photo before and after"><b>Before</b><b>After</b></figure>
      <p class="boxnote" aria-hidden="true">Photo, up to <span id="box-limit">50 KB</span></p>
      <p class="signed" aria-hidden="true"><img src="site/sign-clean.webp" alt="" width="840" height="400"><span>Signature</span></p>
    </div>
    <div class="scale3d">
      <p class="who" id="hero-name">Sample photo</p>
      <dl><div><dt>Before</dt><dd id="was">93 KB</dd><dd id="was-px">560×737 px</dd></div>${icon('arrow-right')}<div class="now"><dt>After</dt><dd id="now">–</dd><dd id="now-px">&nbsp;</dd></div></dl>
      <div class="gauge" id="gauge" aria-hidden="true"><i></i><i></i><i></i></div>
      ${okLine('hero-ok', '&nbsp;')}
    </div>
  </div>
  <div class="acts"><button class="btn" type="button" id="hero-pick">${icon('upload')}Use your photo</button><input type="file" id="hero-file" accept="image/*" hidden><button class="btn line" type="button" id="hero-save" disabled>${icon('download')}Download</button>
    <p class="calm">${icon('lock')}<span>Your photo never leaves this device.</span></p></div>
</div></section>

<dialog class="sheet" id="jobs" aria-labelledby="jobs-title"><header><div><h2 id="jobs-title">What do you need?</h2><p id="jobs-file"></p></div><button class="tap" type="button" data-close aria-label="Close">${icon('x')}</button></header>
  <ul class="links" id="jobs-list"></ul></dialog>

<section class="asked" id="tools"><div class="in">
  <h2>What did your form ask for?</h2>
  <ul class="asks">${asks.map(([q, h]) => `<li>${go(h, q)}</li>`).join('')}</ul>
  <div class="papers"><p>Or start from your exam</p><ul>${bodies.map(l => `<li><a href="${EXAM[l[0].app].file}">${l[0].group}</a></li>`).join('')}</ul></div>
  <div class="papers"><p>Not sure?</p><button class="btn line" type="button" id="any">${icon('upload')}Choose a file</button><input type="file" id="any-file" accept="image/*,application/pdf" hidden></div>
</div></section>

<section class="show sign" data-demo="signature"><div class="in">
  <div class="tell"><h2>Your signature, without the paper.</h2>
    <p>Photograph it on any page. Ruled lines, shadows and grey paper come out, and the ink stays.</p></div>
  <figure class="slide" id="sg-slide"><img id="sg-before" src="site/sign-paper.webp" alt="A signature photographed on ruled paper" loading="lazy" width="840" height="400"><img id="sg-after" src="site/sign-clean.webp" alt="The same signature as clean ink" loading="lazy" width="840" height="400"><i></i><input type="range" min="0" max="100" value="50" id="sg-at" aria-label="Compare the paper with the cleaned signature"></figure>
  <div class="work3">
    <label class="range"><span>Ink strength</span><input type="range" id="sg-ink" min="0" max="100" value="50"></label>
    ${okLine('sg-ok', 'Drag across the picture to compare.')}
    <div class="acts">${upload('sg', 'Use your signature', 'image/*')}<button class="btn" type="button" id="sg-save" disabled>${icon('download')}Download PNG</button></div>
    ${go('signature.html#photo', 'Set its KB and pixels')}</div>
</div></section>

<section class="show pdfs" data-demo="compress"><div class="in">
  <div class="tell"><h2>A lighter PDF that you can still read.</h2>
    <p>Scans are often far heavier than a form allows. Try it on this one-page sample, then look closely at the words.</p></div>
  <div class="press3d"><span class="pile" aria-hidden="true"><img src="site/samples/marksheet.webp" alt="" width="300" height="424" loading="lazy"></span>
    <div class="set3"><p class="who" id="cp-name">Sample marksheet, 1 page</p>
      ${seg('cp', 'Upload limit', [['200', '200 KB'], ['100', '100 KB'], ['500', '500 KB']])}
      <div class="acts"><button class="btn" type="button" id="cp-run">${icon('minimize-2')}<span id="cp-run-text">Compress to 200 KB</span></button>${upload('cp', 'Use your PDF', 'application/pdf')}</div>
      ${okLine('cp-ok', '')}</div></div>
  <div class="loupe"><figure><canvas id="cp-before" width="884" height="495" role="img" aria-label="Part of the page before"></canvas><figcaption>Before <b id="cp-was">–</b></figcaption></figure><figure><canvas id="cp-after" width="884" height="495" role="img" aria-label="The same part after compressing"></canvas><figcaption>After <b id="cp-now">–</b></figcaption></figure></div>
  <div class="ends"><button class="btn" type="button" id="cp-save" hidden>${icon('download')}Download PDF</button>${go('pdf.html#compress', 'Open Compress PDF')}</div>
</div></section>

<section class="show pass" data-demo="passport"><div class="in">
  <div class="stand"><div class="print3d"><canvas id="pp-view" width="413" height="531" role="img" aria-label="The sample passport photo"></canvas></div></div>
  <div class="tell"><h2>Passport size, printed eight to a sheet.</h2>
    <p>Change the background, line up your face, and print at a photo shop. This one is 35×45 mm.</p>
    ${seg('pp-bg', 'Background', [['keep', 'As taken'], ['#ffffff', 'White'], ['#d8e7f5', 'Blue'], ['#e2e2e4', 'Grey']], 'inks')}
    ${seg('pp-as', 'Show', [['one', 'One photo'], ['sheet', '4×6 sheet']])}
    ${okLine('pp-ok', '&nbsp;')}
    <div class="acts"><a class="btn" href="passport-size-photo-maker.html">${icon('id-card')}Make yours</a><button class="btn line" type="button" id="pp-save" disabled>${icon('download')}Download the sample</button></div></div>
</div></section>

<section class="show join3" data-demo="merge"><div class="in">
  <div class="tell"><h2>Three papers in. One PDF out.</h2>
    <p>Put them in the order your form wants, then join them.</p></div>
  <ul class="desk3d" id="mg-list">${paper('certificate', 'Certificate', 1)}${paper('marksheet', 'Marksheet', 2)}${paper('letter', 'Letter', 3)}</ul>
  <div class="joined" aria-label="The joined PDF"><div id="mg-pages"></div></div>
  <div class="ends"><button class="btn" type="button" id="mg-run">${icon('files')}Merge into one PDF</button><button class="btn line" type="button" id="mg-save" hidden>${icon('download')}Download PDF</button>${go('pdf.html#merge', 'Merge your own files')}</div>
  ${okLine('mg-ok', 'Use the arrows to change the order.')}
</div></section>

<section class="show exam3" data-demo="exam"><div class="in">
  <div class="tell"><h2>Check it before the form does.</h2>
    <p>Pick an exam and see how a file measures up to the official notice. If something is off, correct it here.</p>
    <div class="pair"><label class="field"><span>Exam</span><select id="ex-body">${bodies.map(l => `<option value="${l[0].app}">${l[0].group}</option>`).join('')}</select></label><label class="field"><span>File</span><select id="ex-file-kind"><option value="photo">Photo</option><option value="signature">Signature</option></select></label></div>
    <div class="acts">${upload('ex', 'Check your file', 'image/*')}</div>
    <a class="go" id="ex-all" href="exams.html">Prepare every file for this exam${icon('arrow-right')}</a></div>
  <div class="slip"><header><img id="ex-pic" src="site/face.webp" alt="" width="280" height="368" loading="lazy"><div><b id="ex-name">Sample photo</b>${okLine('ex-ok', '&nbsp;')}</div></header>
    <ul id="ex-lines"></ul>
    <div class="acts"><button class="btn" type="button" id="ex-fix" hidden>${icon('file-check')}Correct it</button><button class="btn" type="button" id="ex-save" hidden>${icon('download')}Download</button></div>
    <p class="byeye" id="ex-eye"></p><p class="fine" id="ex-source"></p><p class="fine">FormKit can’t promise a form will accept a file. The exam body decides.</p></div>
</div></section>

<section class="show own" id="privacy" data-demo="privacy"><div class="in">
  <div class="tell"><h2>Turn off your internet. Then resize the photo again.</h2>
    <p>The photo tool at the top of this page keeps working, because your browser does the work. There is no server here that could receive your file.</p>
    <p class="fine">The free Android app shows Google ads, which use your phone’s advertising ID. They never get your files. <a href="privacy-policy">Read the privacy policy</a></p></div>
  <div class="meter"><p id="pv-net" role="status">You’re online</p>
    <dl><div><dt>Requests to other websites</dt><dd id="pv-other">0</dd></div><div><dt>Files loaded from this website</dt><dd id="pv-mine">–</dd></div></dl>
    <p>Counted live by your own browser since you opened this page. You can check it in the browser’s network tools.</p></div>
</div></section>

<section class="band every"><div class="in"><h2>Every tool</h2><div class="cols">${['photo', 'signature', 'pdf'].map(g => `<div class="family ${g}"><h3><a href="${TOOLS[g].page}">${TOOLS[g].title}</a></h3>${links(g)}</div>`).join('')}</div></div></section>

<section class="band tint" id="app"><div class="in split app">
  <div><img class="appicon" src="site/icon.png" alt="FormKit app icon" width="72" height="72" loading="lazy">
    <h2>FormKit for Android</h2>
    <p class="lead">The same photo, signature and PDF tools in your pocket. They work without internet.</p>
    <a class="btn" href="${PLAY}" target="_blank" rel="noopener">${icon('play')}Get it on Google Play</a>
    <p class="fine">Version 1.0.4, for Android 7 and newer. Free with ads. One payment removes them for good. The exam check is on this website only, not in this version of the app.</p></div>
  <figure class="phones"><div><img src="site/phone-home.webp" alt="The home screen of the app’s new design" width="540" height="1200" loading="lazy"><img src="site/phone-tools.webp" alt="All nine tools in the app’s new design" width="540" height="1200" loading="lazy"><img src="site/phone-check.webp" alt="A photo that passes an exam check in the app’s new design" width="540" height="1200" loading="lazy"></div><figcaption>These screens show a new design that isn’t on Google Play yet. Version 1.0.4 looks different.</figcaption></figure>
</div></section>

<section class="band" id="faq"><div class="in split faq"><h2>Questions</h2><div>${homeFaq.map(x => ask(...x)).join('')}</div></div></section>`});

/* The workspaces */
const heads = (g, more) => TOOLS[g].tools.map(([id, name, text]) => `<div data-for="${id}"><h1>${name}</h1><p>${(more || {})[id] || text}</p></div>`).join('');
const tabs = g => `<nav class="tabs" aria-label="${TOOLS[g].title}">${TOOLS[g].tools.map(([id, name, , ico]) => `<a href="#${id}">${icon(ico)}${name}</a>`).join('')}</nav>`;
const more = body => `<details class="more" data-more><summary>More settings</summary><div>${body}</div></details>`;
const panel = body => `<details class="panel" id="settings" open><summary>Settings</summary><form id="panel" aria-label="Settings">${body}
  <button class="plain" type="button" id="defaults">${icon('undo-2')}Reset settings</button></form></details>`;
const num = (id, label, unit, extra = '') => `<label class="field"><span>${label}</span><span class="unit"><input id="${id}" type="text" inputmode="numeric" autocomplete="off" ${extra}><i>${unit}</i></span></label>`;
const chips = (target, list) => `<div class="chips" data-target="${target}">${list.map(k => `<button type="button" data-value="${k}">${k} KB</button>`).join('')}<button type="button" data-value="">No limit</button></div>`;
const pick = (name, legend, list, extra = '') => `<fieldset class="pick" ${extra}><legend>${legend}</legend>${list.map(([v, l], i) => `<label><input type="radio" name="${name}" value="${v}"${i ? '' : ' checked'}><span>${l}</span></label>`).join('')}</fieldset>`;
const drop = (accept, multiple, first, second, camera, pic) => `<div class="drop" id="drop"><div>${art(pic, 112)}<b id="drop-title">${first}</b><p id="drop-text">${second}</p><button class="btn" type="button" id="choose">${icon('plus')}<span id="choose-text">Select file</span></button>${camera ? `<button class="btn line" type="button" id="snap">${icon('camera')}Use the camera</button><input type="file" id="camera" accept="image/*" capture="environment" hidden>` : ''}<input type="file" id="file" accept="${accept}"${multiple ? ' multiple' : ''} hidden><small>${icon('lock')}Your file stays on this device.</small></div></div>`;
const BENCH = {};
const banner = '<div class="rule" id="rule" hidden></div>';
const saver = run => `<div class="saver"><div id="outcome" role="status"></div>${run ? '<button class="btn" type="submit" form="panel" id="run" disabled><span id="run-text">Compress</span></button>' : ''}<button class="btn" type="button" id="save" disabled>${icon('download')}<span id="save-text">Download</span></button><button class="btn line" type="button" id="another" hidden>${icon('plus')}Start another</button></div>`;

BENCH.photo = `<div class="bench">
  ${panel(`<div data-for="passport sheet"><label class="field"><span>Photo size</span><select id="preset"><option value="35x45">35×45 mm (India, Schengen)</option><option value="50.8x50.8">2×2 inch (United States)</option><option value="51x51">51×51 mm</option></select></label></div>
    <div data-for="resize"><div class="pair">${num('w', 'Width', 'px')}${num('h', 'Height', 'px')}</div>
      <label class="tick"><input type="checkbox" id="lock" checked><span>Keep the shape of the photo</span></label></div>
    <div data-for="background passport">${pick('bg', 'Background', [['keep', 'Keep'], ['#ffffff', 'White'], ['#d8e7f5', 'Blue'], ['#e2e2e4', 'Grey'], ['custom', 'Custom'], ['clear', 'None']], 'id="bgs"')}
      <label class="field colour" id="colour" hidden><span>Your colour</span><input type="color" id="tone" value="#a9c7ea"></label></div>
    <div data-for="resize compress passport background">${num('kb', 'File size limit', 'KB')}${chips('kb', [20, 50, 100, 200])}</div>
    <div data-for="resize compress passport background">${more(`${num('min', 'Smallest size allowed, if your form has one', 'KB')}
      <div data-for="compress"><label class="tick"><input type="checkbox" id="exact"><span>Keep the same pixels, even if quality drops</span></label></div>
      <div data-for="resize compress background"><label class="field"><span>Output format</span><select id="format"><option value="jpg">JPG</option><option value="png">PNG</option><option value="webp">WebP</option></select></label></div>`)}</div>
    <div data-for="sheet"><label class="field"><span>Copies</span><select id="count"></select></label>${pick('as', 'Save as', [['jpg', 'JPG'], ['pdf', 'PDF']])}<p class="hint">Print at 100% or “actual size” on 4×6 inch paper. Set the background and position under Passport Size Photo.</p></div>`)}
  <section class="stage" id="stage" aria-label="Preview">
    ${drop('image/*', false, 'Drop a photo here', 'JPG, PNG or WebP', true, 'photo')}
    <div class="work" id="work" hidden>
      <div class="frame" id="frame" tabindex="0" role="group" aria-label="Photo position. Drag, or use the arrow keys, plus and minus."><canvas id="view"></canvas><img id="result" alt="The finished photo" hidden><svg id="head" viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true" hidden><ellipse vector-effect="non-scaling-stroke"/></svg><span class="busy" id="busy" hidden></span></div>
      <div class="under"><label class="range" id="zoombox"><span>Zoom</span><input type="range" id="zoom" min="100" max="400" value="100"></label><button class="plain" type="button" id="again">${icon('image')}Change photo</button></div>
      <dl class="compare"><div><dt>Original</dt><dd id="before"></dd></div><div><dt>Finished</dt><dd id="after"></dd></div></dl>
    </div>
    <p class="wrong" id="wrong" role="alert"></p>
  </section>
  ${saver()}
</div>`;
page('photo.html', {
  title: 'Photo tools: resize, compress, passport size and background | FormKit',
  text: 'Resize a photo to exact pixels and KB, make passport photos, change the background and print a 4×6 sheet. In your browser, with no upload.',
  scripts: ['ui.js', 'photo.js'], soon: MODULES.photo, wasm: true, work: true,
  body: `<div class="desk photo"><div class="heads">${heads('photo')}</div>${tabs('photo')}${banner}
${BENCH.photo}</div>`});

BENCH.signature = `<div class="bench">
  ${panel(`<div data-for="photo remove"><label class="range"><span>Ink strength</span><input type="range" id="ink" min="0" max="100" value="50"></label><p class="hint">Raise it if thin strokes are missing. Lower it if marks from the paper show.</p></div>
    <div data-for="draw"><label class="range"><span>Pen thickness</span><input type="range" id="nib" min="2" max="12" value="5"></label></div>
    ${pick('bg', 'Background', [['white', 'White'], ['clear', 'Transparent']])}
    <div class="pair">${num('w', 'Width', 'px', 'placeholder="Auto"')}${num('h', 'Height', 'px', 'placeholder="Auto"')}</div>
    <div>${num('kb', 'File size limit', 'KB')}${chips('kb', [20, 50, 100])}</div>
    ${more(`${num('min', 'Smallest size allowed, if your form has one', 'KB')}
    <label class="field"><span>Output format</span><select id="format"><option value="jpg">JPG</option><option value="png">PNG</option></select></label>`)}`)}
  <section class="stage" id="stage" aria-label="Preview">
    <div data-for="photo remove">${drop('image/*', false, 'Drop a photo of your signature', 'Black pen on plain white paper works best', true, 'signature')}</div>
    <div class="work" id="work" hidden><p class="hint">Move the corners so only the signature is inside.</p><div class="crop" id="crop"></div><button class="plain" type="button" id="again">${icon('image')}Change photo</button></div>
    <div data-for="draw"><div class="pad" id="pad"><canvas id="ink-pad" aria-label="Sign here with a finger, pen or mouse"></canvas><span>Sign here</span></div><div class="under"><button class="plain" type="button" id="undo" disabled>${icon('undo-2')}Undo</button><button class="plain flip" type="button" id="redo" disabled>${icon('undo-2')}Redo</button><button class="plain" type="button" id="wipe" disabled>${icon('trash-2')}Clear</button></div></div>
    <figure class="done" id="done" hidden><img id="result" alt="The finished signature"><figcaption id="after"></figcaption></figure>
    <p class="wrong" id="wrong" role="alert"></p>
  </section>
  ${saver()}
</div>`;
page('signature.html', {
  title: 'Signature tools: clean, remove background or draw | FormKit',
  text: 'Turn a photo of your signature into clean ink on white or transparent, or draw one. Set the pixels and KB your form needs. No upload.',
  scripts: ['ui.js', 'signature.js'], soon: MODULES.signature, work: true,
  body: `<div class="desk signature"><div class="heads">${heads('signature')}</div>${tabs('signature')}${banner}
${BENCH.signature}</div>`});

BENCH.pdf = `<div class="bench">
  ${panel(`<div data-for="split"><label class="field"><span>Pages to keep</span><input id="pages" type="text" inputmode="text" autocomplete="off" placeholder="1-3, 5"></label>${pick('split', 'Save as', [['one', 'One PDF'], ['each', 'A PDF for each page']])}</div>
    <div data-for="pictures"><label class="field"><span>Pages to save</span><input id="pages2" type="text" inputmode="text" autocomplete="off" placeholder="1-3, 5"></label>${pick('picformat', 'Format', [['jpg', 'JPG'], ['png', 'PNG']])}<label class="field"><span>Detail</span><select id="dpi"><option value="100">Screen, 100 dpi</option><option value="150" selected>Standard, 150 dpi</option><option value="300">Print, 300 dpi</option></select></label></div>
    <div data-for="scan">${pick('look', 'Look', [['colour', 'Clean colour'], ['bw', 'Black and white'], ['grey', 'Grey'], ['original', 'As taken']])}</div>
    <div data-for="images scan">${pick('paper', 'Page size', [['a4', 'A4'], ['fit', 'Same as picture']])}</div>
    <div data-for="compress images scan">${num('kb', 'File size limit', 'KB')}${chips('kb', [100, 200, 300, 500])}</div>
    <div data-for="merge"><p class="hint">The files join in the order shown. Use the arrows to change it.</p></div>`)}
  <section class="stage" id="stage" aria-label="Preview">
    ${drop('application/pdf', true, 'Drop a PDF here', 'One PDF file', true, 'pdf')}
    <div class="work" id="work" hidden></div>
    <div class="working-now" id="progress" role="progressbar" aria-valuemin="0" aria-valuemax="100" aria-label="Working" hidden><img src="site/art/pdf.webp" alt="" width="96" height="96"><p>Working on your file, on this device</p><i></i></div>
    <p class="wrong" id="wrong" role="alert"></p>
  </section>
  ${saver(true)}
</div>`;
page('pdf.html', {
  title: 'PDF tools: compress, merge, split, scan and convert | FormKit',
  text: 'Compress a PDF to a KB limit, merge or split files, turn photos into a PDF, and scan pages. In your browser, with no upload.',
  scripts: ['ui.js', 'pdf.js'], soon: MODULES.pdf, wasm: true, work: true,
  body: `<div class="desk pdf"><div class="heads">${heads('pdf')}</div>${tabs('pdf')}${banner}
${BENCH.pdf}</div>`});

const finder = `<fieldset class="step bodies-pick" id="bodies"><legend><i>1</i>Your exam</legend>
        <div class="finder">${icon('search')}<input id="find" type="search" aria-label="Search exams" autocomplete="off" placeholder="Search, such as clerk or CGL" disabled><ul id="found" hidden></ul><p class="hide" id="found-count" role="status"></p></div>
        ${bodies.map((l, i) => `<label><input type="radio" name="body" value="${l[0].app}"${i ? '' : ' checked'} disabled><span>${l[0].group}</span></label>`).join('')}</fieldset>`;
// On a page about one exam body the file comes first, and the notice and the list sit beside it.
// How tall the parts filled in by exams.js will be, so nothing jumps when they arrive.
const room = app => ['nd', 'pd', 'ld', 'np', 'pp'].map((k, i) => `--${k}:${EXAM[app].room[i]}px`).join(';');
const examBench = first => {
  const list = `    <div class="ask">
${first}
      <fieldset class="step"><legend id="notices-title" tabindex="-1"><i>${first ? 2 : 1}</i>Your notice</legend><div id="notices"></div></fieldset>
      <section class="step" aria-labelledby="list-title"><h2 id="list-title"><i>${first ? 3 : 2}</i>Your documents</h2>
        <div class="progress"><b id="done" role="status">Loading</b><div class="bar" id="bar" aria-hidden="true"></div><ul id="aside"></ul></div>
        <ul class="todo" id="list"></ul>
        <div class="together"><button class="btn line" type="button" id="zip" hidden>${icon('download')}Save as a ZIP</button><p id="zip-note"></p><button class="plain" type="button" id="forget" hidden>${icon('trash-2')}Remove all my files</button></div>
        <p class="stay">${icon('lock')}Files stay in this tab only. Close it and they’re gone, so save what you need.</p></section>
    </div>`, panel = `    <section class="answer" id="panel" aria-labelledby="panel-title">
      <header><h2 id="panel-title" tabindex="-1">Photo</h2><span id="panel-chip"></span>${first ? '' : '<p id="panel-exam">&nbsp;</p>'}</header>
      <div id="panel-body" data-error="The exam rules didn’t load. Check your connection and reload the page."></div>
      <input id="input" type="file" accept="image/*" hidden>
      <p class="hide" id="status" role="status"></p>
    </section>`;
  return `  <div class="bench">
${first ? list + '\n' + panel : panel + '\n' + list}
  </div>`;
};
page('exams.html', {
  title: 'Prepare exam photos, signatures and certificates | FormKit',
  text: 'Pick your IBPS, SBI, SSC, Railway, UPSC or NEET notice and prepare every file it asks for in one place. Files are checked and corrected on your device.',
  scripts: ['ui.js', 'exams.js'], soon: MODULES.exam, wasm: true,
  body: `<section class="check" id="check" style="${room('ibps')}"><div class="in">
  <div class="heads"><h1>Prepare your exam documents</h1><p>Pick your notice, then check and correct every file it asks for. It all happens on your device, and nothing is uploaded.</p></div>
${examBench(finder)}
</div></section>
<section class="band tint exams" id="exams"><div class="in">
  <h2>What each exam asks for</h2>
  <p class="lead">Taken from the official notices. Rules change every year, so compare with your own notice before you upload.</p>
  <div id="cards" data-mail="${MAIL}"></div>
</div></section>
<section class="band failed" id="failed"><div class="in"><h2>Why uploads get refused</h2><ul id="failures"></ul></div></section>
<section class="band tint"><div class="in split faq"><h2>Good to know</h2><div>
  <details><summary>Will the form definitely accept my file?</summary><p>Nobody can promise that. This checks size, format and pixels, but the exam body can still refuse a photo for another reason.</p></details>
  <details><summary>My phone says 10 KB but the form says it’s too small</summary><p>Some sites count 1,000 bytes as a KB and others count 1,024. When a file passes one way and not the other, you’ll see “Check this” here.</p></details>
  <details><summary>What does “Recommended” mean?</summary><p>The notice says it prefers that pixel size. Another size isn’t against the rule, so it doesn’t count as a problem, but matching it is safest.</p></details>
  <details><summary>Where are my files kept?</summary><p>In this browser tab, while it’s open. They aren’t uploaded or stored, so save the finished ones before you close it.</p></details>
  <details><summary>Can the Android app do this check?</summary><p>Not in version 1.0.4. The app can set the KB, pixels and format, but the exam rules are only on this page.</p></details>
</div></div></section>`});

// The pages about one job: the working tool first, then what the job needs.
const PLACE = {photo: ['Photo tools', 'photo.html'], signature: ['Signature tools', 'signature.html'], pdf: ['PDF tools', 'pdf.html'], exam: ['Exam requirements', 'exams.html']};
for (const l of LANDINGS) {
  const place = PLACE[l.group || 'exam'], crumbs = [['Home', './'], place, [l.h1, l.file]];
  const top = `<nav class="crumbs" aria-label="You are here"><ol>${crumbs.map(([n, h], i) => `<li>${i === 2 ? `<span aria-current="page">${n}</span>` : `<a href="${h}">${n}</a>`}</li>`).join('')}</ol></nav>
<div class="heads"><h1>${l.h1}</h1><p>${l.lead}</p></div>`;
  const tool = l.app ? `<section class="check body-only" id="check" data-app="${l.app}" style="${room(l.app)}"><div class="in">${top}\n${examBench('')}</div></section>`
    : `<div class="desk ${l.group}" data-set='${JSON.stringify(l.set)}'${l.tool ? ` data-tool="${l.tool}"` : ''}>${top}${l.tabs ? `<nav class="tabs" aria-label="Ways to do it">${l.tabs.map(([id, n]) => `<a href="#${id}">${icon(TOOLS[l.group].tools.find(x => x[0] === id)[3])}${n}</a>`).join('')}</nav>` : ''}${banner}\n${BENCH[l.group]}</div>`;
  page(l.file, {title: `${l.title} | FormKit`, text: l.text, scripts: ['ui.js', l.app ? 'exams.js' : l.group + '.js'], soon: MODULES[l.group || 'exam'], css: 'landing.css', wasm: l.group !== 'signature', work: true, crumbs, faq: l.faq,
    data: [{'@type': 'WebApplication', name: l.h1, url: HOME + l.file, description: l.text, applicationCategory: 'UtilitiesApplication', operatingSystem: 'Any', browserRequirements: 'Requires JavaScript', isAccessibleForFree: true, offers: {'@type': 'Offer', price: '0', priceCurrency: 'INR'}, inLanguage: 'en'}],
    body: `${tool}
<article class="after">${l.body}
<section class="asked2"><h2>Questions</h2><div>${l.faq.map(x => ask(...x)).join('')}</div></section>
<section><h2>Related tools</h2><ul class="next">${l.links.map(([h, n]) => `<li><a class="go" href="${h}">${n}${icon('arrow-right')}</a></li>`).join('')}</ul></section></article>`});
}

const doc = (file, title, text, body) => page(file, {title: `${title} | FormKit`, text, scripts: ['ui.js'], body: `<article class="doc"><h1>${title}</h1>${body}</article>`});
doc('about.html', 'About FormKit', 'Why FormKit exists, how it works, and how it keeps your files on your own device.', `
<p class="lead">Every form wants something different: 20 to 50 KB here, 140×60 pixels there. FormKit gets your photo, signature or PDF to match.</p>
<h2>Who it’s for</h2>
<p>Students, job seekers and anyone filling in an exam, college or government form, often on a phone and close to a deadline.</p>
<h2>What you can use</h2>
<ul><li><b>This website</b> has photo, signature and PDF tools, and a check against the official rules of ${rules.exams.length} exam forms.</li><li><b>The Android app</b> has the photo, signature and PDF tools, and works offline. The exam check isn’t in version 1.0.4.</li></ul>
<h2>Where the exam rules come from</h2>
<p>Each rule is copied from the exam body’s own notice, with a link to that notice and the date it was last checked. When a notice is unclear, the page says so.</p>
<h2>How your files are handled</h2>
<p>Your browser does the work on your own device. The website has no server that could receive a file, no account, and no cookies or trackers.</p>
<h2>The pictures on this site</h2>
<p>The portrait is AI-generated, the signature is made up, and the 3D pictures were made for FormKit.</p>
<h2>Tell us when something is wrong</h2>
<p>If a rule has changed or a tool fails, write to <a href="mailto:${MAIL}">${MAIL}</a>. The code is public on <a href="https://github.com/karthik-the-legend/play_store_app1" target="_blank" rel="noopener">GitHub</a>.</p>
<h2>Open-source parts</h2>
<p>FormKit uses PDF.js and MediaPipe (Apache 2.0), pdf-lib (MIT), Lucide icons (ISC), and the typefaces Plus Jakarta Sans, Inter and IBM Plex Mono (Open Font Licence). <a href="licences.txt">Read the full licences</a>.</p>`);
doc('terms.html', 'Terms and Conditions', 'The terms for using the FormKit website and its tools.', `
<p class="lead">These terms cover this website and its tools. Google Play’s terms also apply to the Android app.</p>
<h2>Using the tools</h2>
<p>The tools are free to use for your own files, or for files you have permission to work with. Don’t use them to forge a document, a photo or a signature.</p>
<h2>Check before you submit</h2>
<p>Open every finished file and compare it with your official notice before you upload it. You are responsible for what you submit.</p>
<h2>Exam rules</h2>
<p>The rules are copied with care from official notices, but they can change or contain a mistake. The official notice always decides. FormKit is not affiliated with any examination authority, and a pass here doesn’t mean a form will accept your file.</p>
<h2>No guarantee</h2>
<p>The website is provided as it is. As far as the law allows, FormKit isn’t liable for a refused application, a missed deadline or a lost file. Keep your originals.</p>
<h2>Your files</h2>
<p>Your files stay on your device and remain yours. The <a href="privacy-policy">privacy policy</a> has the details.</p>
<h2>Changes and contact</h2>
<p>New terms will appear on this page. Questions go to <a href="mailto:${MAIL}">${MAIL}</a>.</p>`);

// The addresses search engines should know. The privacy policy is built by GitHub Pages from its Markdown.
const today = new Date().toISOString().slice(0, 10);
writeFileSync(at('sitemap.xml'), `<?xml version="1.0" encoding="UTF-8"?>\n<urlset xmlns="http://www.sitemaps.org/schemas/sitemap/0.9">\n${[...written.map(f => f === 'index.html' ? '' : f), 'privacy-policy'].map(f => `<url><loc>${HOME}${f}</loc><lastmod>${today}</lastmod></url>`).join('\n')}\n</urlset>\n`);

// One small file with only the icons in use.
const dir = process.argv[2];
if (dir) {
  const used = new Set(['loader-circle', 'triangle-alert', 'eye', 'arrow-up', 'arrow-down', 'rotate-cw', 'trash-2', 'chevron-down', 'external-link', 'file-text', 'x', 'undo-2', 'lock', 'check', 'plus', 'download', 'move', 'image', 'arrow-right', 'search']);
  for (const m of readFileSync(new URL(import.meta.url), 'utf8').matchAll(/icon\('([\w-]+)'\)|', '([a-z][\w-]+)', [`']</g)) used.add(m[1] || m[2]);
  const symbol = n => `<symbol id="${n}" viewBox="0 0 24 24">${readFileSync(`${dir}/${n}.svg`, 'utf8').replace(/^[\s\S]*?<svg[\s\S]*?>|<\/svg>|\n\s*/g, '')}</symbol>`;
  writeFileSync(at('site/icons.svg'), `<!-- Lucide icons, ISC licence, lucide.dev -->\n<svg xmlns="http://www.w3.org/2000/svg" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${[...used].sort().map(symbol).join('\n')}</svg>\n`);
}
