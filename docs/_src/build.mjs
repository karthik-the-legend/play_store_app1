// Writes the website's pages into docs/. Run: node docs/_src/build.mjs
// The parts every page shares (header, footer, tool cards) are here once. GitHub Pages skips folders that start with _.
import {readFileSync, writeFileSync} from 'node:fs';

const at = f => new URL('../' + f, import.meta.url);
const rules = JSON.parse(readFileSync(at('site/rules.json'), 'utf8'));
const HOME = 'https://karthik-the-legend.github.io/play_store_app1/', PLAY = 'https://play.google.com/store/apps/details?id=app.formkit', MAIL = 'karthikks1112@gmail.com';
const icon = name => `<svg class="i" aria-hidden="true"><use href="site/icons.svg#${name}"/></svg>`;
const mark = '<svg class="mark" viewBox="32 25 44 58" aria-hidden="true"><path d="M40 29h20l12 12v34a4 4 0 0 1-4 4H40a4 4 0 0 1-4-4V33a4 4 0 0 1 4-4zM54 48v19M46 59l8 8 8-8"/></svg>';
const face = '<img src="site/face.webp" alt="" width="280" height="368" loading="lazy">', sign = '<img src="site/sign-clean.webp" alt="" width="840" height="400" loading="lazy">';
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

const nav = [['./', 'Home'], ['photo.html', 'Photo Tools'], ['signature.html', 'Signature Tools'], ['pdf.html', 'PDF Tools'], ['exams.html', 'Exam Requirements'], ['about.html', 'About']];
const LAYOUT = '_layouts/default.html';
function page(file, {title, text, css = '', scripts, body, wasm, work}) {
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
<meta name="theme-color" content="#ffffff">
<link rel="canonical" href="${url}">
<meta property="og:title" content="${title}">
<meta property="og:description" content="${text}">
<meta property="og:type" content="website">
<meta property="og:url" content="${url}">
<meta property="og:image" content="${HOME}store-assets/feature-graphic-1024x500.png">
<link rel="alternate" hreflang="en" href="${url}">
<link rel="alternate" hreflang="hi" href="${url}?lang=hi">
<link rel="icon" href="site/icon.png">
<link rel="preload" href="site/anek-bold.woff2" as="font" type="font/woff2" crossorigin>
<style>@media(prefers-reduced-motion:no-preference){@view-transition{navigation:auto}}</style>
<link rel="stylesheet" href="site/site.css">
${scripts.map(s => `<script type="module" src="site/${s}"></script>`).join('\n')}
</head>
<body${work ? ' class="working"' : ''}>
<a class="skip" href="#main">Skip to the page</a>
<header class="top"><div class="in">
  <a class="brand" href="./"><span>${mark}</span>FormKit</a>
  <nav aria-label="Main">${nav.map(([h, n]) => `<a href="${h}"${h === file || (h === './' && file === 'index.html') ? ' aria-current="page"' : ''}>${n}</a>`).join('')}</nav>
  <a class="lang" href="?lang=hi" lang="hi">हिन्दी</a>
  <a class="btn small" href="${PLAY}" target="_blank" rel="noopener">Download App</a>
  <button class="menu" type="button" aria-expanded="false" aria-label="Menu">${icon('menu')}</button>
</div></header>
<main id="main">
${body}
</main>
<footer><div class="in">
  <div class="foot">
    <div><a class="brand" href="./"><span>${mark}</span>FormKit</a><p>Photos, signatures and PDFs, ready for any form.</p></div>
    <div><h2>Product</h2><ul><li><a href="photo.html">Photo Tools</a></li><li><a href="signature.html">Signature Tools</a></li><li><a href="pdf.html">PDF Tools</a></li><li><a href="exams.html">Exam Requirements</a></li></ul></div>
    <div><h2>FormKit</h2><ul><li><a href="about.html">About Us</a></li><li><a href="mailto:${MAIL}">Contact</a></li><li><a href="mailto:${MAIL}?subject=FormKit%20website%3A%20a%20problem">Report a problem</a></li><li><a href="https://github.com/karthik-the-legend/play_store_app1" target="_blank" rel="noopener">Source code</a></li></ul></div>
    <div><h2>Legal and app</h2><ul><li><a href="privacy-policy">Privacy Policy</a></li><li><a href="terms.html">Terms and Conditions</a></li><li><a href="${PLAY}" target="_blank" rel="noopener">Google Play Store</a></li></ul></div>
  </div>
  <p>FormKit is an independent utility platform and is not affiliated with any examination authority.</p>
  <p>Rules change every year; always compare with your official notice.</p>
  <p data-review hidden>The Hindi on this site has not been checked by a translator yet. If something is unclear, use the English page.</p>
</div></footer>
</body>
</html>
`;
  // The privacy policy is Markdown, so GitHub Pages fills in its words and its title. It has no Hindi version.
  if (file === LAYOUT) out = out.replace(/<title>[\s\S]*?hreflang="hi"[^>]*>/, '<meta name="theme-color" content="#ffffff">\n{% seo %}').replace(/\n  <a class="lang".*/, '').replace(/\n  <p data-review.*/, '');
  writeFileSync(at(file), out);
}

const card = (group, [id, name, text, ico, art]) => `<a class="tool ${group} ${id}" href="${TOOLS[group].page}#${id}">
  <span class="art" aria-hidden="true">${art}</span>
  <span class="what">${icon(ico)}<b>${name}</b><span>${text}</span><em>Open tool ${icon('arrow-right')}</em></span></a>`;
const bodies = [...new Map(rules.exams.map(e => [e.app, rules.exams.filter(x => x.app === e.app)])).values()];
const names = list => list.map(e => { const n = e.name.replace(e.group + ' ', '').replace(/^RRB (?!2)/, '').replace(/ 2026(-27)?$/, ''); return n === 'exams' ? 'All 2026-27 exams' : n; }).join(', ');
const checked = new Date(rules.checked + 'T00:00Z').toLocaleDateString('en-IN', {timeZone: 'UTC', day: 'numeric', month: 'long', year: 'numeric'});

page(LAYOUT, {title: '', text: '', scripts: ['ui.js'], body: '<div class="doc">{{ content }}</div>'});

page('index.html', {
  title: 'FormKit: photos, signatures and PDFs, ready for any form',
  text: 'Resize photos, clean up signatures, compress PDFs and check exam upload rules. Everything runs on your own device. No account and no watermark.',
  scripts: ['ui.js', 'home.js'],
  body: `<section class="hero"><div class="in">
  <div class="say">
    <h1>Every file. Exactly the way forms need it.</h1>
    <p>Resize photos, prepare signatures, compress PDFs and check official exam upload requirements, all with simple tools designed to make form filling easier.</p>
    <div class="acts"><a class="btn" href="#tools">Explore Tools</a><a class="btn line" href="${PLAY}" target="_blank" rel="noopener">${icon('smartphone')}Download Android App</a></div>
  </div>
  <section class="demo" id="demo" aria-label="Try it: resize a photo">
    <header><b id="demo-name">Sample photo</b><button class="btn line small" type="button" id="demo-pick">${icon('upload')}Use your photo</button><input type="file" id="demo-file" accept="image/*" hidden></header>
    <div class="body">
      <div class="view"><span class="shot sized"><img id="demo-img" src="site/sample.jpg" width="560" height="737" alt="The photo being resized"><b id="demo-w">413 px</b><b id="demo-h">531 px</b></span></div>
      <div class="set">
        <fieldset class="pick"><legend>Pixels</legend><label><input type="radio" name="demo-px" value="413x531" checked><span>413×531</span></label><label><input type="radio" name="demo-px" value="200x230"><span>200×230</span></label></fieldset>
        <label class="range"><span>File size limit</span><output id="demo-limit">50 KB</output><input type="range" id="demo-kb" min="10" max="100" step="5" value="50"></label>
        <dl><div><dt>Before</dt><dd id="demo-before">560×737, 93 KB</dd></div><div><dt>After</dt><dd id="demo-after">413×531</dd></div></dl>
        <p class="ok" id="demo-ok" role="status">&nbsp;</p>
        <button class="btn" type="button" id="demo-save" disabled>${icon('download')}Download</button>
      </div>
    </div>
  </section>
</div></section>

<section class="facts" aria-label="Good to know"><ul class="in">
  <li>${icon('user-x')}No account required</li>
  <li>${icon('stamp')}No watermark</li>
  <li>${icon('wifi-off')}The Android app works offline</li>
  <li>${icon('lock')}Files stay on your device</li>
  <li>${icon('hand')}Simple and accessible</li>
</ul></section>

<section class="band" id="tools"><div class="in">
  <h2>Pick the job. The settings are ready.</h2>
  <p class="lead">Fourteen tools that open in your browser. Nothing to install.</p>
  ${Object.entries(TOOLS).map(([g, {title, lead, page, tools}]) => `<section class="family ${g}">
    <header><h3>${title}</h3><p>${lead}</p></header>
    <div class="cards">${tools.map(x => card(g, x)).join('\n')}</div>
  </section>`).join('\n')}
</div></section>

<section class="band tint" id="how"><div class="in">
  <h2>How it works</h2>
  <ol class="steps">
    <li><b>01</b><h3>Choose your tool</h3><p>Pick the photo, signature or PDF job you need done.</p></li>
    <li><b>02</b><h3>Select your file</h3><p>Choose or drop it in, then enter the size your form asks for.</p></li>
    <li><b>03</b><h3>Download it</h3><p>See the finished size first, then save your prepared file.</p></li>
  </ol>
</div></section>

<section class="band" id="exams"><div class="in">
  <div class="split"><div><h2>Will the exam form accept your file?</h2>
    <p class="lead">Check a photo, signature or certificate against the official notice before you upload it. ${rules.exams.length} exam forms, each linked to its notice.</p></div>
    <p class="stampline">${icon('file-check')}<span>Rules last checked</span> <b>${checked}</b></p></div>
  <ul class="bodies">${bodies.map(l => `<li><a href="exams.html#${l[0].id}"><b>${l[0].group}</b><span>${names(l)}</span><em>${l[0].live === 'only' ? 'Photo taken live' : 'Photo and signature'}</em>${icon('arrow-right')}</a></li>`).join('')}</ul>
</div></section>

<section class="band night" id="privacy"><div class="in split">
  <div><h2>Your files stay yours.</h2>
    <p class="lead">The tools come to your file, so your file never has to travel.</p>
    <ul class="ticks">
      <li>${icon('check')}Every tool on this website works inside your browser.</li>
      <li>${icon('check')}The exam check never uploads your file.</li>
      <li>${icon('check')}The Android app’s tools work offline.</li>
      <li>${icon('check')}No account and no watermark.</li>
      <li>${icon('check')}No cookies or trackers on this website.</li>
    </ul>
    <p class="fine">The free Android app shows Google ads, which use your phone’s advertising ID. They never get your files. <a href="privacy-policy">Read the privacy policy</a></p></div>
  <div class="local" role="img" aria-label="A photo goes into FormKit and comes out resized, all inside your own device. Nothing goes to a server.">
    <div class="device"><span class="tag">Your device</span>
      <div class="flow"><span class="shot">${face}<b>2.4 MB</b></span><span class="through"><i></i><span>${mark}</span><i></i></span><span class="shot out">${face}<b>48 KB</b></span></div></div>
    <div class="nowhere"><i></i><span>${icon('x')}No upload</span><i></i></div>
    <div class="cloud">Internet</div>
  </div>
</div></section>

<section class="band" id="app"><div class="in split app">
  <div><img class="appicon" src="site/icon.png" alt="FormKit app icon" width="72" height="72" loading="lazy">
    <h2>FormKit for Android</h2>
    <p class="lead">The same photo, signature and PDF tools in your pocket. They work without internet.</p>
    <ul class="ticks"><li>${icon('check')}KB limits, exact pixels and passport sizes</li><li>${icon('check')}White, blue or grey backgrounds and 4×6 print sheets</li><li>${icon('check')}Signatures lifted from paper, or signed with a finger</li><li>${icon('check')}Scan, compress, merge and split PDFs</li></ul>
    <a class="btn" href="${PLAY}" target="_blank" rel="noopener">${icon('play')}Get it on Google Play</a>
    <p class="fine">Version 1.0.4, for Android 7 and newer. Free with ads. One payment removes them for good. The exam check is on this website only, not in this version of the app.</p></div>
  <div class="phones"><img src="site/phone-home.webp" alt="The app’s home screen, with photo, signature and PDF tools" width="540" height="1200" loading="lazy"><img src="site/phone-resize.webp" alt="A photo in the app, taken from 246 KB to 19 KB" width="540" height="1200" loading="lazy"><img src="site/phone-signature.webp" alt="A cleaned signature in the app, 19 KB" width="540" height="1200" loading="lazy"></div>
</div></section>`});

/* The workspaces */
const heads = (g, more) => TOOLS[g].tools.map(([id, name, text]) => `<div data-for="${id}"><h1>${name}</h1><p>${(more || {})[id] || text}</p></div>`).join('');
const tabs = g => `<nav class="tabs" aria-label="${TOOLS[g].title}">${TOOLS[g].tools.map(([id, name, , ico]) => `<a href="#${id}">${icon(ico)}${name}</a>`).join('')}</nav>`;
const num = (id, label, unit, extra = '') => `<label class="field"><span>${label}</span><span class="unit"><input id="${id}" type="text" inputmode="numeric" autocomplete="off" ${extra}><i>${unit}</i></span></label>`;
const chips = (target, list) => `<div class="chips" data-target="${target}">${list.map(k => `<button type="button" data-value="${k}">${k} KB</button>`).join('')}<button type="button" data-value="">No limit</button></div>`;
const pick = (name, legend, list, extra = '') => `<fieldset class="pick" ${extra}><legend>${legend}</legend>${list.map(([v, l], i) => `<label><input type="radio" name="${name}" value="${v}"${i ? '' : ' checked'}><span>${l}</span></label>`).join('')}</fieldset>`;
const drop = (accept, multiple, first, second, camera) => `<div class="drop" id="drop"><div>${icon('upload')}<b id="drop-title">${first}</b><p id="drop-text">${second}</p><button class="btn" type="button" id="choose">${icon('plus')}<span id="choose-text">Select file</span></button>${camera ? `<button class="btn line" type="button" id="snap">${icon('camera')}Use the camera</button><input type="file" id="camera" accept="image/*" capture="environment" hidden>` : ''}<input type="file" id="file" accept="${accept}"${multiple ? ' multiple' : ''} hidden><small>${icon('lock')}Your file stays on this device.</small></div></div>`;
const banner = '<div class="rule" id="rule" hidden></div>';
const saver = `<div class="saver"><div id="outcome" role="status"></div><button class="btn" type="button" id="save" disabled>${icon('download')}<span id="save-text">Download</span></button></div>`;

page('photo.html', {
  title: 'Photo tools: resize, compress, passport size and background | FormKit',
  text: 'Resize a photo to exact pixels and KB, make passport photos, change the background and print a 4×6 sheet. In your browser, with no upload.',
  scripts: ['ui.js', 'photo.js'], wasm: true, work: true,
  body: `<div class="desk photo"><div class="heads">${heads('photo')}</div>${tabs('photo')}${banner}
<div class="bench">
  <form class="panel" id="panel" aria-label="Settings">
    <div data-for="passport sheet"><label class="field"><span>Photo size</span><select id="preset"><option value="35x45">35×45 mm (India, Schengen)</option><option value="50.8x50.8">2×2 inch (United States)</option><option value="51x51">51×51 mm</option></select></label></div>
    <div data-for="resize"><div class="pair">${num('w', 'Width', 'px')}${num('h', 'Height', 'px')}</div>
      <label class="tick"><input type="checkbox" id="lock" checked><span>Keep the shape of the photo</span></label></div>
    <div data-for="background passport">${pick('bg', 'Background', [['keep', 'Keep'], ['#ffffff', 'White'], ['#d8e7f5', 'Blue'], ['#e2e2e4', 'Grey'], ['custom', 'Custom'], ['clear', 'None']], 'id="bgs"')}
      <label class="field colour" id="colour" hidden><span>Your colour</span><input type="color" id="tone" value="#a9c7ea"></label></div>
    <div data-for="resize compress passport background">${num('kb', 'File size limit', 'KB')}${chips('kb', [20, 50, 100, 200])}
      ${num('min', 'Smallest size allowed, if your form has one', 'KB')}</div>
    <div data-for="compress"><label class="tick"><input type="checkbox" id="exact"><span>Keep the same pixels, even if quality drops</span></label></div>
    <div data-for="resize compress background"><label class="field"><span>Output format</span><select id="format"><option value="jpg">JPG</option><option value="png">PNG</option><option value="webp">WebP</option></select></label></div>
    <div data-for="sheet"><label class="field"><span>Copies</span><select id="count"></select></label>${pick('as', 'Save as', [['jpg', 'JPG'], ['pdf', 'PDF']])}<p class="hint">Print at 100% or “actual size” on 4×6 inch paper. Set the background and position under Passport Size Photo.</p></div>
  </form>
  <section class="stage" id="stage" aria-label="Preview">
    ${drop('image/*', false, 'Drop a photo here', 'JPG, PNG or WebP', true)}
    <div class="work" id="work" hidden>
      <div class="frame" id="frame" tabindex="0" role="group" aria-label="Photo position. Drag, or use the arrow keys, plus and minus."><canvas id="view"></canvas><img id="result" alt="The finished photo" hidden><svg id="head" viewBox="0 0 100 100" preserveAspectRatio="none" aria-hidden="true" hidden><ellipse vector-effect="non-scaling-stroke"/></svg><span class="busy" id="busy" hidden></span></div>
      <div class="under"><label class="range" id="zoombox"><span>Zoom</span><input type="range" id="zoom" min="100" max="400" value="100"></label><button class="plain" type="button" id="again">${icon('image')}Change photo</button></div>
      <dl class="compare"><div><dt>Original</dt><dd id="before"></dd></div><div><dt>Finished</dt><dd id="after"></dd></div></dl>
    </div>
    <p class="wrong" id="wrong" role="alert"></p>
    ${saver}
  </section>
</div></div>`});

page('signature.html', {
  title: 'Signature tools: clean, remove background or draw | FormKit',
  text: 'Turn a photo of your signature into clean ink on white or transparent, or draw one. Set the pixels and KB your form needs. No upload.',
  scripts: ['ui.js', 'signature.js'], work: true,
  body: `<div class="desk signature"><div class="heads">${heads('signature')}</div>${tabs('signature')}${banner}
<div class="bench">
  <form class="panel" id="panel" aria-label="Settings">
    <div data-for="photo remove"><label class="range"><span>Ink strength</span><input type="range" id="ink" min="0" max="100" value="50"></label><p class="hint">Raise it if thin strokes are missing. Lower it if marks from the paper show.</p></div>
    <div data-for="draw"><label class="range"><span>Pen thickness</span><input type="range" id="nib" min="2" max="12" value="5"></label></div>
    ${pick('bg', 'Background', [['white', 'White'], ['clear', 'Transparent']])}
    <div class="pair">${num('w', 'Width', 'px', 'placeholder="Auto"')}${num('h', 'Height', 'px', 'placeholder="Auto"')}</div>
    ${num('kb', 'File size limit', 'KB')}${chips('kb', [20, 50, 100])}
    ${num('min', 'Smallest size allowed, if your form has one', 'KB')}
    <label class="field"><span>Output format</span><select id="format"><option value="jpg">JPG</option><option value="png">PNG</option></select></label>
  </form>
  <section class="stage" id="stage" aria-label="Preview">
    <div data-for="photo remove">${drop('image/*', false, 'Drop a photo of your signature', 'Black pen on plain white paper works best', true)}</div>
    <div class="work" id="work" hidden><p class="hint">Move the corners so only the signature is inside.</p><div class="crop" id="crop"></div><button class="plain" type="button" id="again">${icon('image')}Change photo</button></div>
    <div data-for="draw"><div class="pad" id="pad"><canvas id="ink-pad" aria-label="Sign here with a finger, pen or mouse"></canvas><span>Sign here</span></div><div class="under"><button class="plain" type="button" id="undo" disabled>${icon('undo-2')}Undo</button><button class="plain" type="button" id="wipe" disabled>${icon('trash-2')}Clear</button></div></div>
    <figure class="done" id="done" hidden><img id="result" alt="The finished signature"><figcaption id="after"></figcaption></figure>
    <p class="wrong" id="wrong" role="alert"></p>
    ${saver}
  </section>
</div></div>`});

page('pdf.html', {
  title: 'PDF tools: compress, merge, split, scan and convert | FormKit',
  text: 'Compress a PDF to a KB limit, merge or split files, turn photos into a PDF, and scan pages. In your browser, with no upload.',
  scripts: ['ui.js', 'pdf.js'], wasm: true, work: true,
  body: `<div class="desk pdf"><div class="heads">${heads('pdf')}</div>${tabs('pdf')}${banner}
<div class="bench">
  <form class="panel" id="panel" aria-label="Settings">
    <div data-for="split"><label class="field"><span>Pages to keep</span><input id="pages" type="text" inputmode="text" autocomplete="off" placeholder="1-3, 5"></label>${pick('split', 'Save as', [['one', 'One PDF'], ['each', 'A PDF for each page']])}</div>
    <div data-for="pictures"><label class="field"><span>Pages to save</span><input id="pages2" type="text" inputmode="text" autocomplete="off" placeholder="1-3, 5"></label>${pick('picformat', 'Format', [['jpg', 'JPG'], ['png', 'PNG']])}<label class="field"><span>Detail</span><select id="dpi"><option value="100">Screen, 100 dpi</option><option value="150" selected>Standard, 150 dpi</option><option value="300">Print, 300 dpi</option></select></label></div>
    <div data-for="scan">${pick('look', 'Look', [['colour', 'Clean colour'], ['bw', 'Black and white'], ['grey', 'Grey'], ['original', 'As taken']])}</div>
    <div data-for="images scan">${pick('paper', 'Page size', [['a4', 'A4'], ['fit', 'Same as picture']])}</div>
    <div data-for="compress images scan">${num('kb', 'File size limit', 'KB')}${chips('kb', [100, 200, 300, 500])}</div>
    <div data-for="merge"><p class="hint">The files join in the order shown. Use the arrows to change it.</p></div>
    <button class="btn" type="submit" id="run" disabled><span id="run-text">Compress</span></button>
    <div class="progress" id="progress" role="progressbar" aria-valuemin="0" aria-valuemax="100" aria-label="Working" hidden><i></i></div>
  </form>
  <section class="stage" id="stage" aria-label="Preview">
    ${drop('application/pdf', true, 'Drop a PDF here', 'One PDF file', true)}
    <div class="work" id="work" hidden></div>
    <p class="wrong" id="wrong" role="alert"></p>
    ${saver}
  </section>
</div></div>`});

page('exams.html', {
  title: 'Exam photo and signature requirements, and a file check | FormKit',
  text: 'Check your photo, signature or PDF against the official IBPS, SBI, SSC, Railway, UPSC or NEET rules before you upload it. The check runs on your device.',
  scripts: ['ui.js', 'exams.js'],
  body: `<section class="check" id="check"><div class="in">
  <div class="heads"><h1>Check your file against the official rules</h1><p>Choose your exam and your file. The check runs on your device, and the file is never uploaded.</p></div>
  <div class="bench" id="tool">
    <div class="ask">
      <fieldset class="step bodies-pick" id="bodies"><legend><i>1</i>Your exam</legend>${bodies.map((l, i) => `<label><input type="radio" name="body" value="${l[0].app}"${i ? '' : ' checked'} disabled><span>${l[0].group}</span></label>`).join('')}
        <label class="field"><span>Form</span><select id="exam" disabled><option>IBPS Clerk 2026</option></select></label></fieldset>
      <fieldset class="step" id="files"><legend><i>2</i>Your document</legend><div class="pick" id="file"><label><input type="radio" name="doc" checked disabled><span>Photo</span></label></div></fieldset>
      <p class="source" id="source"></p>
    </div>
    <div class="answer">
      <div class="need" id="need" data-error="The exam rules didn’t load. Check your connection and reload the page. परीक्षा के नियम लोड नहीं हुए। इंटरनेट देखकर पेज दोबारा खोलें।"><h2><i>3</i>Your file</h2></div>
      <div class="drop" id="drop"><div>${icon('upload')}<b id="gotext">Choose your photo</b><button class="btn" type="button" id="go" disabled>Select file</button><input id="input" type="file" accept="image/*" hidden><small>${icon('lock')}Your file stays on this device.</small></div></div>
      <div id="live"></div>
      <section class="result" id="result" aria-label="Result"></section>
      <p class="hide" id="status" role="status"></p>
      <noscript><p>This page needs JavaScript to show the exam rules and check files.</p></noscript>
    </div>
  </div>
</div></section>
<section class="band tint exams" id="exams"><div class="in">
  <h2>What each exam asks for</h2>
  <p class="lead">Taken from the official notices. Rules change every year, so compare with your own notice before you upload.</p>
  <div id="cards" data-mail="${MAIL}"></div>
</div></section>
<section class="band failed" id="failed"><div class="in"><h2>Why uploads get refused</h2><ul id="failures"></ul></div></section>
<section class="band tint"><div class="in split faq"><h2>Good to know</h2><div>
  <details><summary>Will the form definitely accept my file?</summary><p>Nobody can promise that. This checks size, format and pixels, but the exam body can still refuse a photo for another reason.</p></details>
  <details><summary>My phone says 10 KB but the form says it’s too small</summary><p>Some sites count 1,000 bytes as a KB and others count 1,024. When a file passes one way and not the other, you’ll see “Risky” here.</p></details>
  <details><summary>Can the Android app do this check?</summary><p>Not in version 1.0.4. The app can set the KB, pixels and format, but the exam rules are only on this page.</p></details>
</div></div></section>`});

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
<p>The portrait is AI-generated, and the signature and form are made up.</p>
<h2>Tell us when something is wrong</h2>
<p>If a rule has changed or a tool fails, write to <a href="mailto:${MAIL}">${MAIL}</a>. The code is public on <a href="https://github.com/karthik-the-legend/play_store_app1" target="_blank" rel="noopener">GitHub</a>.</p>
<h2>Open-source parts</h2>
<p>FormKit uses PDF.js and MediaPipe (Apache 2.0), pdf-lib (MIT), Lucide icons (ISC) and the Anek typeface (Open Font Licence).</p>`);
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

// One small file with only the icons in use.
const dir = process.argv[2];
if (dir) {
  const used = new Set(['loader-circle', 'triangle-alert', 'eye', 'arrow-up', 'arrow-down', 'rotate-cw', 'trash-2', 'chevron-down', 'external-link', 'file-text', 'x', 'check', 'plus', 'download', 'move', 'image', 'arrow-right']);
  for (const m of readFileSync(new URL(import.meta.url), 'utf8').matchAll(/icon\('([\w-]+)'\)|', '([a-z][\w-]+)', [`']</g)) used.add(m[1] || m[2]);
  const symbol = n => `<symbol id="${n}" viewBox="0 0 24 24">${readFileSync(`${dir}/${n}.svg`, 'utf8').replace(/^[\s\S]*?<svg[\s\S]*?>|<\/svg>|\n\s*/g, '')}</symbol>`;
  writeFileSync(at('site/icons.svg'), `<!-- Lucide icons, ISC licence, lucide.dev -->\n<svg xmlns="http://www.w3.org/2000/svg" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round">${[...used].sort().map(symbol).join('\n')}</svg>\n`);
}
