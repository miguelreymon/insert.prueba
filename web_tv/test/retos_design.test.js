'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');

function createMockDom() {
  const listeners = new Map();

  function makeClassList(el) {
    return {
      _set() {
        return new Set(String(el.className || '').split(/\s+/).filter(Boolean));
      },
      _save(set) {
        el.className = Array.from(set).join(' ');
      },
      add(...cls) {
        const s = this._set();
        cls.forEach((c) => { if (c) s.add(c); });
        this._save(s);
      },
      remove(...cls) {
        const s = this._set();
        cls.forEach((c) => s.delete(c));
        this._save(s);
      },
      toggle(c, force) {
        const s = this._set();
        const has = s.has(c);
        const next = force === undefined ? !has : Boolean(force);
        if (next) s.add(c); else s.delete(c);
        this._save(s);
        return next;
      },
      contains(c) {
        return this._set().has(c);
      }
    };
  }

  function makeStyle() {
    const props = new Map();
    return new Proxy({}, {
      get(_t, k) {
        if (k === 'setProperty') return (p, v) => props.set(p, String(v));
        if (k === 'getPropertyValue') return (p) => props.get(p) || '';
        return props.get(String(k)) || '';
      },
      set(_t, k, v) {
        props.set(String(k), String(v));
        return true;
      }
    });
  }

  function matchSimpleSelector(el, sel) {
    sel = sel.trim();
    if (!sel || !el || el.nodeType !== 1) return false;
    // Split chained parts without combinators
    const idMatch = sel.match(/#([A-Za-z0-9_-]+)/g) || [];
    for (const m of idMatch) {
      if (el.id !== m.slice(1)) return false;
    }
    const clsMatches = sel.match(/\.([A-Za-z0-9_-]+)/g) || [];
    for (const m of clsMatches) {
      if (!el.classList.contains(m.slice(1))) return false;
    }
    const attrMatches = [...sel.matchAll(/\[([A-Za-z0-9_-]+)(?:="([^"]*)")?\]/g)];
    for (const [, attr, val] of attrMatches) {
      const actual = el.getAttribute(attr);
      if (val !== undefined) {
        if (actual !== val) return false;
      } else if (actual === null) {
        return false;
      }
    }
    const tagMatch = sel.match(/^[A-Za-z][A-Za-z0-9-]*/);
    if (tagMatch && el.tagName.toLowerCase() !== tagMatch[0].toLowerCase()) return false;
    return true;
  }

  function matchSelector(el, selectorList) {
    const groups = selectorList.split(',').map((s) => s.trim()).filter(Boolean);
    for (const group of groups) {
      const parts = group.split(/\s+/).filter(Boolean);
      if (!parts.length) continue;
      if (!matchSimpleSelector(el, parts[parts.length - 1])) continue;
      let cur = el.parentElement;
      let i = parts.length - 2;
      while (i >= 0 && cur) {
        if (matchSimpleSelector(cur, parts[i])) i--;
        cur = cur.parentElement;
      }
      if (i < 0) return true;
    }
    return false;
  }

  function createEl(tagName) {
    const el = {
      nodeType: 1,
      tagName: tagName.toUpperCase(),
      id: '',
      className: '',
      children: [],
      parentElement: null,
      _attrs: new Map(),
      _listeners: new Map(),
      _innerHTML: '',
      _textContent: '',
      value: '',
      readOnly: false,
      style: makeStyle(),
      get isConnected() { return true; },
      get dataset() {
        return new Proxy({}, {
          get(_t, k) {
            const attr = 'data-' + String(k).replace(/[A-Z]/g, (m) => '-' + m.toLowerCase());
            return el._attrs.has(attr) ? el._attrs.get(attr) : undefined;
          },
          set(_t, k, v) {
            const attr = 'data-' + String(k).replace(/[A-Z]/g, (m) => '-' + m.toLowerCase());
            el._attrs.set(attr, String(v));
            return true;
          }
        });
      },
      setAttribute(name, val) {
        const s = String(val);
        el._attrs.set(name, s);
        if (name === 'id') el.id = s;
        if (name === 'class') el.className = s;
      },
      getAttribute(name) {
        if (name === 'id') return el.id || null;
        if (name === 'class') return el.className || null;
        return el._attrs.has(name) ? el._attrs.get(name) : null;
      },
      removeAttribute(name) {
        el._attrs.delete(name);
      },
      appendChild(child) {
        child.parentElement = el;
        el.children.push(child);
        return child;
      },
      querySelector(sel) {
        for (const c of el.children) {
          if (matchSelector(c, sel)) return c;
          const deep = c.querySelector(sel);
          if (deep) return deep;
        }
        return null;
      },
      querySelectorAll(sel) {
        const out = [];
        for (const c of el.children) {
          if (matchSelector(c, sel)) out.push(c);
          out.push(...c.querySelectorAll(sel));
        }
        return out;
      },
      closest(sel) {
        let cur = el;
        while (cur && cur.nodeType === 1) {
          if (matchSelector(cur, sel)) return cur;
          cur = cur.parentElement;
        }
        return null;
      },
      getBoundingClientRect() {
        let cur = el;
        while (cur) {
          if (cur.classList.contains('hidden')) return { left: 0, top: 0, width: 0, height: 0, right: 0, bottom: 0 };
          cur = cur.parentElement;
        }
        return { left: 100, top: 100, width: 200, height: 60, right: 300, bottom: 160 };
      },
      get innerHTML() {
        return el._innerHTML;
      },
      set innerHTML(html) {
        el._innerHTML = String(html || '');
        el.children = parseHtmlFragment(el._innerHTML, el);
      },
      get textContent() {
        if (el.children.length === 0) return el._textContent;
        return el._textContent + el.children.map((c) => c.textContent).join('');
      },
      set textContent(txt) {
        el.children = [];
        el._textContent = String(txt ?? '');
      },
      addEventListener(type, fn) {
        if (!el._listeners.has(type)) el._listeners.set(type, []);
        el._listeners.get(type).push(fn);
      },
      dispatchEvent(ev) {
        if (!ev.target) ev.target = el;
        let cur = el;
        while (cur) {
          const fns = cur._listeners?.get(ev.type) || [];
          for (const fn of fns) fn.call(cur, ev);
          if (ev.type === 'click' && typeof cur.onclick === 'function') cur.onclick.call(cur, ev);
          cur = cur.parentElement;
        }
        return true;
      },
      click() {
        return el.dispatchEvent({ type: 'click', target: el, preventDefault() {} });
      },
      focus() { document.activeElement = el; },
      blur() { if (document.activeElement === el) document.activeElement = null; },
      offsetWidth: 100,
      scrollLeft: 0,
      scrollTop: 0,
      scrollWidth: 1000,
      scrollHeight: 1000,
      clientWidth: 1000,
      clientHeight: 1000
    };
    el.classList = makeClassList(el);
    return el;
  }

  function parseHtmlFragment(html, parent) {
    const voidTags = new Set(['img', 'input', 'br', 'hr', 'meta', 'link', 'path', 'circle', 'rect', 'line', 'polygon']);
    const stack = [parent];
    const roots = [];
    const tokenRe = /<!--[\s\S]*?-->|<\/([A-Za-z0-9-]+)\s*>|<([A-Za-z0-9-]+)((?:\s+[^<>]*?)?)(\/?)>|([^<]+)/g;
    let m;
    while ((m = tokenRe.exec(html)) !== null) {
      if (m[1]) {
        const tag = m[1].toLowerCase();
        for (let i = stack.length - 1; i >= 1; i--) {
          if (stack[i].tagName.toLowerCase() === tag) {
            stack.length = i;
            break;
          }
        }
      } else if (m[2]) {
        const tag = m[2].toLowerCase();
        const node = createEl(tag);
        const attrStr = m[3] || '';
        const attrRe = /([A-Za-z0-9_:-]+)(?:=(?:"([^"]*)"|'([^']*)'|([^\s"'>]+)))?/g;
        let am;
        while ((am = attrRe.exec(attrStr)) !== null) {
          node.setAttribute(am[1], am[2] ?? am[3] ?? am[4] ?? '');
        }
        const curParent = stack[stack.length - 1];
        if (curParent === parent) {
          node.parentElement = parent;
          roots.push(node);
        } else {
          curParent.appendChild(node);
        }
        if (!m[4] && !voidTags.has(tag)) stack.push(node);
      } else if (m[5]) {
        const curParent = stack[stack.length - 1];
        if (curParent && curParent !== parent) {
          curParent._textContent += m[5];
        }
      }
    }
    return roots;
  }

  const documentElement = createEl('html');
  const body = createEl('body');
  documentElement.appendChild(body);

  const document = {
    documentElement,
    body,
    activeElement: null,
    _listeners: listeners,
    createElement: (tag) => createEl(tag),
    querySelector: (sel) => documentElement.querySelector(sel),
    querySelectorAll: (sel) => documentElement.querySelectorAll(sel),
    addEventListener(type, fn) {
      if (!listeners.has(type)) listeners.set(type, []);
      listeners.get(type).push(fn);
    },
    dispatchEvent(ev) {
      const fns = listeners.get(ev.type) || [];
      fns.forEach((fn) => fn.call(document, ev));
    }
  };

  return document;
}

test('Retos reference design assets, HTML structure, CSS styling, and interactive flows', async () => {
  const publicDir = path.join(__dirname, '../public');
  const retosAssetsDir = path.join(publicDir, 'assets/retos');
  const expectedRetosFiles = [
    'bg.webp', 'killzone.webp', 'halo3.webp', 'demons.webp', 'mk8dx.webp',
    'gowr.webp', 'bloodborne.webp', 'totk.webp', 'gow.webp', 'eldenring.webp'
  ];
  for (const file of expectedRetosFiles) {
    assert.equal(fs.existsSync(path.join(retosAssetsDir, file)), true, `Missing retos asset ${file}`);
  }

  const indexHtml = fs.readFileSync(path.join(publicDir, 'index.html'), 'utf8');
  const css = fs.readFileSync(path.join(publicDir, 'styles.css'), 'utf8');
  const appJs = fs.readFileSync(path.join(publicDir, 'app.js'), 'utf8');

  assert.equal(indexHtml.includes('id="challengesView" class="tv-stage challenges-view rp hidden"'), true);
  assert.equal(indexHtml.includes('id="rpN1"'), true);
  assert.equal(indexHtml.includes('id="rpModesGrid"'), true);
  assert.equal(indexHtml.includes('id="rpTabs"'), true);
  assert.equal(indexHtml.includes('id="rpList"'), true);
  assert.equal(indexHtml.includes('id="rpSoonGrid"'), true);
  assert.equal(indexHtml.includes('id="rpd"'), true);

  assert.equal(css.includes('.rp-bg i'), true);
  assert.equal(css.includes("url('/assets/retos/bg.webp')"), true);
  assert.equal(css.includes('.card-retos'), true, 'Home card-retos CSS must remain intact');

  // Mount index.html into mock DOM and run app.js inside vm
  const document = createMockDom();
  const bodyMatch = indexHtml.match(/<body[^>]*>([\s\S]*?)<\/body>/i);
  assert.ok(bodyMatch);
  document.body.innerHTML = bodyMatch[1].replace(/<script[\s\S]*?<\/script>/g, '');

  const localStore = new Map();
  const sessionStore = new Map();
  const storageApi = (map) => ({
    getItem: (k) => (map.has(k) ? map.get(k) : null),
    setItem: (k, v) => map.set(String(k), String(v)),
    removeItem: (k) => map.delete(k)
  });

  const smb3Mock = {
    id: 'super-mario-bros-3',
    slug: 'super-mario-bros-3',
    title: 'Super Mario Bros. 3',
    emulator: 'NES',
    year: '1988',
    genre: 'Plataformas',
    rom_url: 'https://example.com/smb3.nes',
    image_url: 'https://example.com/smb3.png'
  };

  let perfNow = 0;
  let redirectUrl = '';
  const windowObj = {
    document,
    location: {
      protocol: 'https:',
      host: 'localhost',
      pathname: '/',
      href: 'https://localhost/',
      set assign(v) { redirectUrl = v; }
    },
    localStorage: storageApi(localStore),
    sessionStorage: storageApi(sessionStore),
    performance: { now: () => (perfNow += 450) },
    navigator: {},
    innerWidth: 1920,
    innerHeight: 1080,
    Image: class { set src(_) {} },
    WebSocket: class { close() {} send() {} },
    URLSearchParams,
    requestAnimationFrame(cb) {
      perfNow += 1500;
      cb(perfNow);
      return 1;
    },
    cancelAnimationFrame() {},
    setTimeout(fn, ms) {
      if (ms <= 600) fn();
      return 1;
    },
    clearTimeout() {},
    setInterval() { return 1; },
    clearInterval() {},
    fetch: async (url) => {
      const s = String(url);
      if (s.includes('/rest/v1/games')) {
        return { ok: true, status: 200, json: async () => [smb3Mock] };
      }
      if (s.includes('dashboard_data.json')) {
        return { ok: true, status: 200, json: async () => ({ consoles: [] }) };
      }
      if (s.includes('smb3.nes')) {
        return {
          ok: true,
          status: 200,
          headers: { get: () => 'application/octet-stream' },
          json: async () => ({})
        };
      }
      return { ok: false, status: 404, headers: { get: () => 'text/plain' }, json: async () => ({}) };
    }
  };
  windowObj.window = windowObj;

  vm.runInNewContext(appJs, windowObj, { filename: 'app.js' });
  await new Promise((r) => setTimeout(r, 20));

  // Unlock with PIN 12344 -> pick Universe 0 -> enter Home -> open Retos
  for (const ch of '12344') {
    document.dispatchEvent({ type: 'keydown', key: ch, preventDefault() {} });
  }
  const uni0 = document.querySelector('#universeGrid .uni-card');
  assert.ok(uni0, 'Universes must render');
  uni0.click();

  // Verify #mainTopBar sits in #mainShell outside #homeView so logo + menu stay visible on all pages
  const mainTopBar = document.querySelector('#mainTopBar');
  const mainShell = document.querySelector('#mainShell');
  assert.ok(mainTopBar, 'Global #mainTopBar must exist');
  assert.equal(mainTopBar.parentElement, mainShell, '#mainTopBar must live in #mainShell outside #homeView');
  assert.equal(mainTopBar.querySelector('.top-logo') !== null, true);
  assert.equal(mainTopBar.querySelector('#navHomeBtn') !== null, true);

  // Open NES Console/Emulator page and confirm header stays visible and #navHomeBtn returns to Home
  const nesTile = document.querySelector('#consoleCarousel .console-tile[data-console="nes"]');
  assert.ok(nesTile, 'NES console tile must exist');
  nesTile.click();
  assert.equal(document.querySelector('#consoleView').classList.contains('hidden'), false);
  assert.equal(mainShell.getAttribute('data-view'), 'console');
  assert.equal(document.querySelector('#navHomeBtn').classList.contains('active'), false);
  assert.equal(mainTopBar.getBoundingClientRect().height > 0, true, 'Header must stay visible on emulator pages');
  const consoleScroll = document.querySelector('#consoleScroll');
  consoleScroll.scrollTop = 120;
  consoleScroll.dispatchEvent({ type: 'scroll' });
  assert.equal(mainTopBar.style.transform, 'translate3d(0, -120px, 0)', 'Header must scroll away inline on console page');
  document.querySelector('#navHomeBtn').click();
  assert.equal(document.querySelector('#homeView').classList.contains('hidden'), false);
  assert.equal(document.querySelector('#navHomeBtn').classList.contains('active'), true);
  assert.equal(mainTopBar.style.transform, '', 'Header transform must reset on Home');

  const retosBtn = document.querySelector('#retosBtn');
  assert.ok(retosBtn);
  retosBtn.click();

  const challengesView = document.querySelector('#challengesView');
  assert.equal(challengesView.classList.contains('hidden'), false);
  assert.equal(challengesView.classList.contains('on'), true);
  assert.equal(mainShell.getAttribute('data-view'), 'challenges');
  assert.equal(mainTopBar.getBoundingClientRect().height > 0, true, 'Header must stay visible on Retos');
  const rpsScroll = document.querySelector('#rps');
  rpsScroll.scrollTop = 95;
  rpsScroll.dispatchEvent({ type: 'scroll' });
  assert.equal(mainTopBar.style.transform, 'translate3d(0, -95px, 0)', 'Header must scroll away inline on Retos');
  rpsScroll.scrollTop = 0;
  rpsScroll.dispatchEvent({ type: 'scroll' });
  assert.equal(mainTopBar.style.transform, '', 'Header must reappear cleanly at top of Retos');

  const modeCards = document.querySelectorAll('#rpModesGrid .rp-mode');
  assert.equal(modeCards.length, 6);
  assert.equal(modeCards[0].querySelector('h3').textContent, 'Sabotaje', 'Sabotaje must be first mode');
  assert.equal(modeCards[2].querySelector('h3').textContent, 'Speedrun', 'Speedrun must swap to third slot');

  const tabs = document.querySelectorAll('#rpTabs .rp-tab');
  assert.equal(tabs.length, 7);
  assert.equal(tabs[1].getAttribute('data-ft'), 'sab');
  assert.equal(tabs[3].getAttribute('data-ft'), 'spd');

  const activeRows = document.querySelectorAll('#rpList .rp-row');
  assert.equal(activeRows.length, 12);
  assert.equal(activeRows[0].querySelector('.rp-rt').textContent.includes('Super Mario Bros. 3'), true);
  assert.equal(document.querySelectorAll('#rpSoonGrid .rp-sc').length, 4);
  assert.equal(document.querySelector('#rpN1').textContent, '670');
  assert.equal(document.querySelector('#rpNModes').textContent, '6');

  // Filter active challenges by Sabotaje
  const sabTab = document.querySelector('#rpTabs [data-ft="sab"]');
  sabTab.click();
  assert.equal(sabTab.classList.contains('on'), true);
  assert.equal(document.querySelectorAll('#rpList .rp-row').length, 2);

  // Restore all
  document.querySelector('#rpTabs [data-ft="all"]').click();
  assert.equal(document.querySelectorAll('#rpList .rp-row').length, 12);

  // Open Sabotaje mode modal (index 0)
  document.querySelector('#rpModesGrid .rp-mode[data-m="0"]').click();
  const rpd = document.querySelector('#rpd');
  assert.equal(rpd.classList.contains('on'), true);
  assert.equal(rpd.querySelector('.rp-ph h3').textContent, 'Sabotaje');
  assert.equal(rpd.querySelectorAll('.rp-pg .rp-g').length, 6);

  // Escape closes modal first without leaving Challenges view
  document.dispatchEvent({ type: 'keydown', key: 'Escape', preventDefault() {} });
  assert.equal(rpd.classList.contains('on'), false);
  assert.equal(challengesView.classList.contains('hidden'), false);

  // Re-open Sabotaje modal & click Super Mario Bros. 3 (index 0) -> launches sabotage mode!
  document.querySelector('#rpModesGrid .rp-mode[data-m="0"]').click();
  rpd.querySelector('.rp-pg .rp-g[data-pg="0"]').click();
  await new Promise((r) => setTimeout(r, 20));

  const playCfgRaw = sessionStore.get('ic_play_cfg');
  assert.ok(playCfgRaw, 'Super Mario Bros. 3 challenge should store play cfg');
  const playCfg = JSON.parse(playCfgRaw);
  assert.equal(playCfg.title, 'Super Mario Bros. 3');
  assert.equal(playCfg.sabotage, true);
  assert.ok(redirectUrl.includes('/play.html') || redirectUrl === '');

  // Cancel launch overlay and test Premium modal fallback for N64 game inside Speedrun (index 2)
  document.querySelector('#lcCancelBtn').click();
  document.querySelector('#rpModesGrid .rp-mode[data-m="2"]').click();
  assert.equal(rpd.querySelector('.rp-ph h3').textContent, 'Speedrun');
  rpd.querySelector('.rp-pg .rp-g[data-pg="0"]').click();
  assert.equal(document.querySelector('#apkModal').classList.contains('hidden'), false);

  // Close apkModal + mode modal, click upcoming card -> opens #infoModal
  document.dispatchEvent({ type: 'keydown', key: 'Escape', preventDefault() {} });
  document.dispatchEvent({ type: 'keydown', key: 'Escape', preventDefault() {} });
  document.querySelector('#rpSoonGrid .rp-sc[data-soon="0"]').click();
  assert.equal(document.querySelector('#infoModal').classList.contains('hidden'), false);
  assert.equal(document.querySelector('#infoModalTitle').textContent.includes('MINIJUEGOS'), true);
});

test('Freemium Guest Mode, Demo vs Premium gating, QR Checkout simulation, and new 5-digit PIN login', async () => {
  const publicDir = path.join(__dirname, '../public');
  const checkoutHtml = fs.readFileSync(path.join(publicDir, 'checkout.html'), 'utf8');
  const indexHtml = fs.readFileSync(path.join(publicDir, 'index.html'), 'utf8');
  const stylesCss = fs.readFileSync(path.join(publicDir, 'styles.css'), 'utf8');
  const appJs = fs.readFileSync(path.join(publicDir, 'app.js'), 'utf8');
  const qrJs = fs.readFileSync(path.join(publicDir, 'qr.js'), 'utf8');

  // Verify removed checkout/demo buttons & Shopify copy, and left-aligned Retos rows
  assert.equal(indexHtml.includes('checkoutOpenTabBtn'), false);
  assert.equal(indexHtml.includes('checkoutQuickDemoBtn'), false);
  assert.equal(indexHtml.includes('Shopify'), false);
  assert.match(stylesCss, /\.rt-row\s*\{[^}]*text-align:\s*left;/);

  // Verify checkout.html script parses cleanly
  const chkScripts = [...checkoutHtml.matchAll(/<script(?:\s+[^>]*)?>([\s\S]*?)<\/script>/g)];
  assert.ok(chkScripts.length >= 1, 'checkout.html must include script');
  assert.doesNotThrow(() => new vm.Script(chkScripts[chkScripts.length - 1][1], { filename: 'checkout.html' }));
  assert.equal(checkoutHtml.includes('MODO SIMULACIÓN'), true);

  const document = createMockDom();
  const bodyMatch = indexHtml.match(/<body[^>]*>([\s\S]*?)<\/body>/i);
  document.body.innerHTML = bodyMatch[1].replace(/<script[\s\S]*?<\/script>/g, '');

  const localStore = new Map();
  const sessionStore = new Map();
  const storageApi = (map) => ({
    getItem: (k) => (map.has(k) ? map.get(k) : null),
    setItem: (k, v) => map.set(String(k), String(v)),
    removeItem: (k) => map.delete(k)
  });

  // Only games with is_demo: true are playable in Guest mode and sort first after Top; is_demo: false are 🔒 PREMIUM
  const mockGames = [
    { id: 'contra-nes', slug: 'contra-nes', title: 'Contra', emulator: 'NES', year: '1987', rom_url: 'https://example.com/contra.nes', is_demo: false },
    { id: 'castlevania-nes', slug: 'castlevania-nes', title: 'Castlevania', emulator: 'NES', year: '1986', rom_url: 'https://example.com/cv.nes', is_demo: false },
    { id: 'super-mario-bros-3', slug: 'super-mario-bros-3', title: 'Super Mario Bros. 3', emulator: 'NES', year: '1988', rom_url: 'https://example.com/smb3.nes', is_demo: true },
    { id: 'zelda-nes', slug: 'zelda-nes', title: 'The Legend of Zelda', emulator: 'NES', year: '1986', rom_url: 'https://example.com/zelda.nes', is_demo: true },
    { id: 'ninja-gaiden', slug: 'ninja-gaiden', title: 'Ninja Gaiden', emulator: 'NES', year: '1988', rom_url: 'https://example.com/ng.nes', is_demo: false }
  ];

  let perfNow = 0;
  let launchedUrl = '';
  let latestCheckoutBc = null;
  const windowObj = {
    document,
    TextEncoder,
    location: {
      protocol: 'https:',
      host: 'localhost',
      origin: 'https://localhost',
      pathname: '/',
      href: 'https://localhost/',
      set assign(v) { launchedUrl = v; }
    },
    localStorage: storageApi(localStore),
    sessionStorage: storageApi(sessionStore),
    performance: { now: () => (perfNow += 450) },
    navigator: {},
    innerWidth: 1920,
    innerHeight: 1080,
    Image: class { set src(_) {} },
    WebSocket: class { close() {} send() {} },
    BroadcastChannel: class {
      constructor(name) {
        this.name = name;
        this.onmessage = null;
        if (name === 'ic_checkout') latestCheckoutBc = this;
      }
      postMessage() {}
      close() {}
    },
    URLSearchParams,
    requestAnimationFrame(cb) { perfNow += 1500; cb(perfNow); return 1; },
    cancelAnimationFrame() {},
    setTimeout(fn, ms) { if (ms <= 960) fn(); return 1; },
    clearTimeout() {},
    setInterval() { return 1; },
    clearInterval() {},
    fetch: async (url) => {
      const s = String(url);
      if (s.includes('/rest/v1/games')) return { ok: true, status: 200, json: async () => mockGames };
      if (s.includes('dashboard_data.json')) return { ok: true, status: 200, json: async () => ({ consoles: [] }) };
      if (s.endsWith('.nes')) return { ok: true, status: 200, headers: { get: () => 'application/octet-stream' }, json: async () => ({}) };
      return { ok: false, status: 404, headers: { get: () => 'text/plain' }, json: async () => ({}) };
    }
  };
  windowObj.window = windowObj;

  vm.runInNewContext(qrJs, windowObj, { filename: 'qr.js' });
  vm.runInNewContext(appJs, windowObj, { filename: 'app.js' });
  await new Promise((r) => setTimeout(r, 20));

  // 1. Enter as Guest via #guestEnterBtn
  const guestBtn = document.querySelector('#guestEnterBtn');
  assert.ok(guestBtn, '#guestEnterBtn must exist on PIN screen');
  guestBtn.click();
  document.querySelector('#universeGrid .uni-card').click();

  assert.equal(document.querySelector('#heroUsername').textContent, 'Invitado');
  assert.equal(document.querySelector('#heroAccountBtn').textContent, 'Hazte Premium');
  assert.equal(sessionStore.get('ic_tv_auth'), 'guest');

  // Verify generic Premium CTA modal copy has no awkward "Crear cuenta Premium (Pase Premium)" phrasing
  document.querySelector('#heroAccountBtn').click();
  assert.equal(document.querySelector('#apkModal').classList.contains('hidden'), false);
  assert.equal(document.querySelector('#apkModalText').textContent.includes('Crear cuenta Premium (Pase Premium)'), false);
  assert.equal(document.querySelector('#checkoutOpenTabBtn'), null);
  assert.equal(document.querySelector('#checkoutQuickDemoBtn'), null);
  document.querySelector('#apkModalCloseBtn').click();

  // Verify emulator carousel uses "🔒 Premium" instead of "🔒 VIP" when a console has no demos
  const snesBadge = document.querySelector('#consoleCarousel .console-tile[data-console="snes"] .tile-web-badge');
  assert.ok(snesBadge && snesBadge.textContent.includes('Premium'), 'Emulator lock badge must read Premium');

  // 2. Open NES Hub -> demo games (is_demo: true) appear FIRST right after Top, followed by 🔒 PREMIUM games
  document.querySelector('#consoleCarousel .console-tile[data-console="nes"]').click();
  const cards = document.querySelectorAll('#hubGamesGrid .poster-card');
  assert.equal(cards.length, 5);
  assert.equal(cards[0].getAttribute('data-game-id'), 'super-mario-bros-3');
  assert.equal(cards[1].getAttribute('data-game-id'), 'zelda-nes');
  assert.equal(cards[0].querySelector('.poster-mode-pill').textContent, '▶ DEMO');
  assert.equal(cards[1].querySelector('.poster-mode-pill').textContent, '▶ DEMO');
  assert.equal(cards[2].getAttribute('data-game-id'), 'contra-nes');
  assert.equal(cards[2].querySelector('.poster-mode-pill').textContent, '🔒 PREMIUM');
  assert.equal(cards[4].querySelector('.poster-mode-pill').textContent, '🔒 PREMIUM');

  // Clicking non-demo game Contra (cards[2]) in Guest mode opens QR Checkout modal (#apkModal)
  cards[2].click();
  assert.equal(document.querySelector('#apkModal').classList.contains('hidden'), false);
  assert.equal(document.querySelector('#checkoutQrWrap').innerHTML.includes('<svg'), true, 'QR Checkout SVG must render');

  // 3. Trigger QR checkout completion via BroadcastChannel -> unlocks Premium, saves 5-digit PIN, updates badges live
  const generatedPin = '72419';
  assert.ok(latestCheckoutBc && typeof latestCheckoutBc.onmessage === 'function', 'Checkout listener must register BroadcastChannel');
  latestCheckoutBc.onmessage({
    data: {
      t: 'checkout_success',
      account: {
        pin: generatedPin,
        name: 'Jugador Demo VIP',
        email: 'demo@insertcoins.es',
        plan: 'annual',
        planLabel: 'Pase Anual'
      }
    }
  });
  const savedAccounts = JSON.parse(localStore.get('ic_accounts') || '[]');
  assert.equal(savedAccounts.length, 1);
  assert.equal(savedAccounts[0].pin, generatedPin);

  // Verify live unlock: Ninja Gaiden now shows ▶ JUGAR and hero shows user name
  assert.equal(document.querySelector('#heroUsername').textContent, 'Jugador Demo VIP');
  assert.equal(document.querySelector('#hubGamesGrid .poster-card[data-game-id="ninja-gaiden"] .poster-mode-pill').textContent, '▶ JUGAR');
  assert.equal(document.querySelector('#accountModal').classList.contains('hidden'), false);
  assert.equal(document.querySelector('#accPinDigits').textContent, generatedPin);

  // 4. Logout to PIN screen and log back in with the newly generated 5-digit PIN!
  document.querySelector('#accLogoutBtn').click();
  assert.equal(document.querySelector('#pinStep').classList.contains('hidden'), false);
  for (const ch of generatedPin) {
    document.dispatchEvent({ type: 'keydown', key: ch, preventDefault() {} });
  }
  assert.equal(document.querySelector('#universeStep').classList.contains('hidden'), false, 'Generated 5-digit PIN must unlock TV');
  assert.equal(sessionStore.get('ic_tv_auth'), generatedPin);
  assert.equal(launchedUrl, '');
});
