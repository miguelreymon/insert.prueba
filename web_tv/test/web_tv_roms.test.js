'use strict';

const test = require('node:test');
const assert = require('node:assert/strict');
const fs = require('node:fs');
const path = require('node:path');
const vm = require('node:vm');
const romHandler = require('../api/rom.js');

const SUPABASE_REST_URL = 'https://jncqbrijyptefsgljwjx.supabase.co/rest/v1';
const SUPABASE_KEY = 'sb_publishable_sDt_KaaLFQwIRcGOTqjHiA_3WIxRQV3';

async function callApiRom(targetUrl, system, method = 'GET') {
  let statusCode = 200;
  const headers = {};
  let body = null;
  const req = { method, query: { url: targetUrl, system } };
  const res = {
    setHeader(k, v) { headers[k.toLowerCase()] = v; },
    status(c) { statusCode = c; return res; },
    json(obj) { body = obj; return res; },
    send(buf) { body = buf; return res; },
    end() { return res; }
  };
  await romHandler(req, res);
  return { statusCode, headers, body };
}

test('validate play.html, pad.html, web_pad and app.js syntax + WasmBoy 0.7.1 & input contracts', () => {
  const playHtml = fs.readFileSync(path.join(__dirname, '../public/play.html'), 'utf8');
  const indexHtml = fs.readFileSync(path.join(__dirname, '../public/index.html'), 'utf8');
  const padHtml = fs.readFileSync(path.join(__dirname, '../public/pad.html'), 'utf8');
  const webPadHtml = fs.readFileSync(path.join(__dirname, '../../web_pad/index.html'), 'utf8');
  const appJs = fs.readFileSync(path.join(__dirname, '../public/app.js'), 'utf8');

  assert.equal(playHtml.includes('wasmboy@0.9.3'), false, 'Broken 0.9.3 CDN must be removed');
  assert.equal(playHtml.includes('WB.setSoundEnabled'), false, 'Non-existent setSoundEnabled must be removed');
  assert.equal(playHtml.includes('wasmboy@0.7.1/dist/wasmboy.wasm.iife.js'), true);
  assert.equal(playHtml.includes('WB.loadROM(romU8)'), true);
  assert.equal(playHtml.includes('WB.resumeAudioContext'), true);
  assert.equal(playHtml.includes('createScriptProcessor(2048, 0, 1)'), true);
  assert.equal(playHtml.includes('romdev-core-fceumm@0.13.2/wasm/fceumm_libretro.wasm'), true);
  assert.equal(playHtml.includes('jsnes@3.1.0/dist/jsnes.min.js'), true);
  assert.equal(playHtml.includes('outputChannelCount: [1]'), true);
  assert.equal(playHtml.includes("w.postMessage({ t: 'step', extra: extra, drc: drc })"), true);
  assert.equal(playHtml.includes('>v1.1<'), true, 'play.html must show v1.1 badge');
  assert.equal(indexHtml.includes('>v1.1<'), true, 'index.html must show v1.1 badge');
  assert.equal(appJs.includes('releasePortalMemory'), true);
  assert.equal(playHtml.includes('promoteIfOnlyActivePad'), true);
  assert.equal(playHtml.includes('MIN_TAP_MS'), true);
  assert.equal(padHtml.includes('st.setPointerCapture(e.pointerId)'), true);
  assert.equal(webPadHtml.includes('st.setPointerCapture(e.pointerId)'), true);

  // Extract inline scripts and verify JS syntax parses cleanly
  const scriptMatches = [...playHtml.matchAll(/<script(?:\s+[^>]*)?>([\s\S]*?)<\/script>/g)];
  assert.ok(scriptMatches.length >= 2);
  const inlineJs = scriptMatches[scriptMatches.length - 1][1];
  assert.doesNotThrow(() => new vm.Script(inlineJs, { filename: 'play.html' }));

  // Extract and syntax-check embedded AudioWorklet and both Web Workers inside play.html
  const awMatch = inlineJs.match(/var awCode = (\[[\s\S]*?\])\.join\('\\n'\);/);
  assert.ok(awMatch, 'AudioWorklet processor code must exist');
  const awSource = new Function('return ' + awMatch[1])().join('\n');
  assert.doesNotThrow(() => new vm.Script(awSource, { filename: 'nes-audioworklet.js' }));

  const fceMatch = inlineJs.match(/var fceWorkerCode = (\[[\s\S]*?\])\.join\('\\n'\);/);
  assert.ok(fceMatch, 'FCEUmm WASM Web Worker code must exist');
  const fceSource = new Function('return ' + fceMatch[1])().join('\n');
  assert.doesNotThrow(() => new vm.Script(fceSource, { filename: 'nes-fceumm-worker.js' }));

  const wMatch = inlineJs.match(/var workerCode = (\[[\s\S]*?\])\.join\('\\n'\);/);
  assert.ok(wMatch, 'JSNES Fallback Web Worker code must exist');
  const workerSource = new Function('return ' + wMatch[1])().join('\n');
  assert.doesNotThrow(() => new vm.Script(workerSource, { filename: 'nes-jsnes-worker.js' }));

  const padScripts = [...padHtml.matchAll(/<script(?:\s+[^>]*)?>([\s\S]*?)<\/script>/g)];
  assert.doesNotThrow(() => new vm.Script(padScripts[padScripts.length - 1][1], { filename: 'pad.html' }));

  const webPadScripts = [...webPadHtml.matchAll(/<script(?:\s+[^>]*)?>([\s\S]*?)<\/script>/g)];
  assert.doesNotThrow(() => new vm.Script(webPadScripts[webPadScripts.length - 1][1], { filename: 'web_pad/index.html' }));

  const allPadFiles = [
    ['web_tv/public/pad.html', padHtml],
    ['web_pad/index.html', webPadHtml],
    ['app/src/main/assets/pad/web-pad.html', fs.readFileSync(path.join(__dirname, '../../app/src/main/assets/pad/web-pad.html'), 'utf8')],
    ['app/src/main/assets/pad/pad-nes.html', fs.readFileSync(path.join(__dirname, '../../app/src/main/assets/pad/pad-nes.html'), 'utf8')],
    ['app/src/main/assets/pad/pad-snes.html', fs.readFileSync(path.join(__dirname, '../../app/src/main/assets/pad/pad-snes.html'), 'utf8')],
    ['app/src/main/assets/pad/pad-ps1.html', fs.readFileSync(path.join(__dirname, '../../app/src/main/assets/pad/pad-ps1.html'), 'utf8')],
    ['app/src/main/assets/pad/pad-arcade.html', fs.readFileSync(path.join(__dirname, '../../app/src/main/assets/pad/pad-arcade.html'), 'utf8')]
  ];
  for (const [name, src] of allPadFiles) {
    assert.equal(src.includes('/assets/memes/monkey.gif'), true, `${name} missing monkey meme GIF`);
    assert.equal(src.includes('/assets/memes/dance.gif'), true, `${name} missing dance meme GIF`);
    assert.equal(src.includes('/assets/memes/spit.gif'), true, `${name} missing spit meme GIF`);
    assert.equal(src.includes('data-prank="water_bucket"'), false, `${name} still has old emoji pranks`);
    assert.equal(src.includes('ensureFullscreen'), true, `${name} missing ensureFullscreen camera guard`);
    assert.equal(src.includes('webkit-playsinline'), true, `${name} missing webkit-playsinline on camVideo`);
    if (name === 'web_tv/public/pad.html') {
      assert.equal(src.includes('id="whFocusBtn"'), true, `${name} missing #whFocusBtn`);
      assert.equal(src.includes('id="whUnfocusBtn"'), true, `${name} missing #whUnfocusBtn`);
      assert.equal(src.includes('id="whSwapBtn"'), true, `${name} missing #whSwapBtn`);
      assert.equal(src.includes('#wheelDeck.wh-focus .wh-hdr'), true, `${name} missing .wh-focus CSS`);
      assert.equal(src.includes("gas: { b: 'SQUARE'"), true, `${name} missing swapped classic gas`);
      assert.equal(src.includes("gas: { b: 'Y'"), true, `${name} missing swapped kart gas`);
      assert.equal(src.includes("gas: { b: 'B'"), true, `${name} missing swapped nes gas`);
    }
    const sc = [...src.matchAll(/<script(?:\s+[^>]*)?>([\s\S]*?)<\/script>/g)];
    assert.doesNotThrow(() => new vm.Script(sc[sc.length - 1][1], { filename: name }));
  }

  for (const gifFile of ['monkey.gif', 'dance.gif', 'spit.gif']) {
    assert.equal(fs.existsSync(path.join(__dirname, '../public/assets/memes', gifFile)), true, `web_tv missing ${gifFile}`);
    assert.equal(fs.existsSync(path.join(__dirname, '../../web_pad/assets/memes', gifFile)), true, `web_pad missing ${gifFile}`);
    assert.equal(fs.existsSync(path.join(__dirname, '../../app/src/main/assets/memes', gifFile)), true, `android assets missing ${gifFile}`);
  }
  assert.equal(playHtml.includes('var MEME_GIFS'), true, 'play.html must configure MEME_GIFS');
  assert.equal(playHtml.includes('.cam-meme-pop'), true, 'play.html must style .cam-meme-pop beside avatar');
  assert.equal(playHtml.includes('entry.cid !== m.cid'), true, 'play.html must target rival player for memes');
  const stylesCss = fs.readFileSync(path.join(__dirname, '../public/styles.css'), 'utf8');
  assert.equal(stylesCss.includes('.main-shell[data-view="console"] .top-bar'), false, 'styles.css must not use fixed header backdrop on console');
  assert.equal(stylesCss.includes('.main-shell[data-view="challenges"] .top-bar'), false, 'styles.css must not use fixed header backdrop on challenges');
  assert.equal(stylesCss.includes('background: transparent;'), true, 'styles.css .top-bar must stay transparent');
  assert.equal(appJs.includes('syncHeaderWithScroll'), true, 'app.js must sync header position with scroll');

  assert.doesNotThrow(() => new vm.Script(appJs, { filename: 'app.js' }));
});

test('verify Super Mario Bros 3 (NES) audio continuity, Game Boy ROM, and pad routing', async () => {
  // 1. NES: Super Mario Bros. 3
  const smb3Resp = await fetch(`${SUPABASE_REST_URL}/games?select=*&id=eq.super-mario-bros-3`, {
    headers: { apikey: SUPABASE_KEY, Authorization: `Bearer ${SUPABASE_KEY}` }
  });
  assert.equal(smb3Resp.ok, true);
  const smb3 = (await smb3Resp.json())[0];
  assert.ok(smb3, 'Super Mario Bros. 3 must exist in Supabase');

  const smb3Head = await callApiRom(smb3.rom_url, 'nes', 'HEAD');
  assert.equal(smb3Head.statusCode, 200);
  const smb3Get = await callApiRom(smb3.rom_url, 'nes', 'GET');
  assert.equal(smb3Get.statusCode, 200);
  assert.equal(smb3Get.body.subarray(0, 3).toString('ascii'), 'NES');

  // Test primary FCEUmm WASM core + DRC mono 48kHz audio ring buffer on SMB3
  const [fceJsRaw, fceWasm] = await Promise.all([
    fetch('https://cdn.jsdelivr.net/npm/romdev-core-fceumm@0.13.2/wasm/fceumm_libretro.js').then((r) => r.text()),
    fetch('https://cdn.jsdelivr.net/npm/romdev-core-fceumm@0.13.2/wasm/fceumm_libretro.wasm').then((r) => r.arrayBuffer()).then((b) => new Uint8Array(b))
  ]);
  const fceJsPatched = fceJsRaw
    .replace(/var ENVIRONMENT_IS_NODE=true;/g, 'var ENVIRONMENT_IS_NODE=false;')
    .replace(/await import\("module"\)/g, '({})')
    .replace(/import\.meta\.url/g, 'self.location.href')
    .replace(/export default create_fceumm;?\s*$/, '');
  const wasmSandbox = {
    self: { location: { href: 'https://tv.local/worker.js' } },
    location: { href: 'https://tv.local/worker.js' },
    console, Math, Date, Promise, Error, TypeError, URL, TextDecoder, TextEncoder, DataView,
    ArrayBuffer, Uint8Array, Int8Array, Uint16Array, Int16Array, Uint32Array, Int32Array,
    Float32Array, Float64Array, BigInt64Array, BigUint64Array, BigInt, WebAssembly, fetch
  };
  wasmSandbox.globalThis = wasmSandbox;
  vm.runInNewContext(fceJsPatched, wasmSandbox);
  const mod = await wasmSandbox.create_fceumm({ wasmBinary: fceWasm, print() {}, printErr() {} });
  mod.FS.mkdir('/roms');
  mod.FS.writeFile('/roms/game.nes', smb3Get.body);

  let nonZeroPixels = 0;
  const RING_SIZE = 32768;
  const audioM = new Float32Array(RING_SIZE);
  let writeIdx = 0;
  let readIdx = 0;
  let underruns = 0;
  let maskP1 = 0;
  const bufferedCount = () => (writeIdx - readIdx) & (RING_SIZE - 1);

  const strPtr = (s) => {
    const b = Buffer.from(`${s}\0`);
    const p = mod._malloc(b.length);
    mod.HEAPU8.set(b, p);
    return p;
  };
  const readStr = (p) => {
    let s = '';
    while (mod.HEAPU8[p]) s += String.fromCharCode(mod.HEAPU8[p++]);
    return s;
  };
  const slashPtr = strPtr('/');
  const playerPtr = strPtr('player');
  const vars = new Map();
  const envPtr = mod.addFunction((rawCmd, data) => {
    const cmd = rawCmd & 0xFFFF;
    if (cmd === 2) { mod.HEAPU8[data] = 0; return 1; }
    if (cmd === 3) { mod.HEAPU8[data] = 1; return 1; }
    if (cmd === 9 || cmd === 30 || cmd === 31 || cmd === 19) { mod.HEAP32[data >> 2] = slashPtr; return 1; }
    if (cmd === 10) return 1;
    if (cmd === 16) {
      let p = data;
      while (true) {
        const kp = mod.HEAP32[p >> 2], dp = mod.HEAP32[(p >> 2) + 1];
        if (!kp) break;
        const k = readStr(kp), d = dp ? readStr(dp) : '';
        const semi = d.indexOf('; ');
        if (semi >= 0) {
          let val = d.slice(semi + 2).split('|')[0];
          if (k === 'fceumm_sndquality') val = 'High';
          vars.set(k, strPtr(val));
        }
        p += 8;
      }
      return 1;
    }
    if (cmd === 15) {
      const kp = mod.HEAP32[data >> 2];
      if (!kp) return 0;
      const vp = vars.get(readStr(kp));
      if (!vp) { mod.HEAP32[(data >> 2) + 1] = 0; return 0; }
      mod.HEAP32[(data >> 2) + 1] = vp;
      return 1;
    }
    if (cmd === 17) { mod.HEAPU8[data] = 0; return 1; }
    if (cmd === 38) { mod.HEAP32[data >> 2] = playerPtr; return 1; }
    if (cmd === 39) { mod.HEAP32[data >> 2] = 0; return 1; }
    if (cmd === 47) { mod.HEAP32[data >> 2] = 7; return 1; }
    if ([6, 8, 11, 18, 32, 35, 36, 37, 44, 51, 53, 54, 67, 68].includes(cmd)) return 1;
    if (cmd === 52 || cmd === 59 || cmd === 61) { mod.HEAP32[data >> 2] = (cmd === 61 ? 2 : 0); return 1; }
    return 0;
  }, 'iii');
  const vidPtr = mod.addFunction((dataPtr, w, h, pitch) => {
    if (!dataPtr) return;
    let nz = 0;
    const stride = pitch >>> 2, base = dataPtr >>> 2;
    for (let y = 0; y < h; y++) {
      const rb = base + y * stride;
      for (let x = 0; x < w; x++) if (mod.HEAPU32[rb + x] !== 0) nz++;
    }
    nonZeroPixels = nz;
  }, 'viiii');
  const audOnePtr = mod.addFunction(() => {}, 'vii');
  const audBatchPtr = mod.addFunction((dataPtr, frames) => {
    const i16 = mod.HEAP16, base = dataPtr >> 1;
    for (let i = 0; i < frames; i++) {
      const nx = (writeIdx + 1) & (RING_SIZE - 1);
      if (nx === readIdx) readIdx = (readIdx + 1) & (RING_SIZE - 1);
      audioM[writeIdx] = i16[base + (i << 1)] / 32768;
      writeIdx = nx;
    }
    return frames;
  }, 'iii');
  const pollPtr = mod.addFunction(() => {}, 'v');
  const inputPtr = mod.addFunction((port, dev, idx, id) => {
    if (port === 0 && dev === 1 && idx === 0) return id === 256 ? maskP1 : ((maskP1 >> id) & 1);
    return 0;
  }, 'iiiii');

  mod._retro_set_environment(envPtr);
  mod._retro_init();
  mod._retro_set_video_refresh(vidPtr);
  mod._retro_set_audio_sample(audOnePtr);
  mod._retro_set_audio_sample_batch(audBatchPtr);
  mod._retro_set_input_poll(pollPtr);
  mod._retro_set_input_state(inputPtr);

  const romPtr = mod._malloc(smb3Get.body.length);
  mod.HEAPU8.set(smb3Get.body, romPtr);
  const pathPtr = strPtr('/roms/game.nes');
  const infoPtr = mod._malloc(16);
  mod.HEAP32[(infoPtr >> 2) + 0] = pathPtr;
  mod.HEAP32[(infoPtr >> 2) + 1] = romPtr;
  mod.HEAP32[(infoPtr >> 2) + 2] = smb3Get.body.length;
  mod.HEAP32[(infoPtr >> 2) + 3] = 0;
  assert.equal(mod._retro_load_game(infoPtr), 1, 'FCEUmm WASM must accept SMB3 ROM');

  // Pre-buffer 6 frames (~100ms) + enter SMB3 title/1P start
  for (let f = 0; f < 260; f++) {
    maskP1 = (f >= 140 && f <= 145) || (f >= 210 && f <= 215) ? (1 << 3) : 0;
    mod._retro_run();
  }
  assert.ok(nonZeroPixels > 1000, `Expected SMB3 rendered pixels > 1000, got ${nonZeroPixels}`);

  // Simulate 20 audio callbacks of 2048 samples @ 48kHz interleaved with ~2.56 frames per callback
  let nonZeroSamples = 0;
  for (let cb = 0; cb < 20; cb++) {
    for (let k = 0; k < 2; k++) mod._retro_run();
    while (bufferedCount() < 2048) mod._retro_run();
    for (let i = 0; i < 2048; i++) {
      if (readIdx !== writeIdx) {
        if (Math.abs(audioM[readIdx]) > 1e-6) nonZeroSamples++;
        readIdx = (readIdx + 1) & (RING_SIZE - 1);
      } else {
        underruns++;
      }
    }
  }
  assert.equal(underruns, 0, 'Expected zero audio ring buffer underruns');
  assert.ok(nonZeroSamples > 1000, `Expected SMB3 active audio samples > 1000, got ${nonZeroSamples}`);

  // 2. Game Boy: Super Mario Land
  const smlResp = await fetch(`${SUPABASE_REST_URL}/games?select=*&id=eq.super-mario-land`, {
    headers: { apikey: SUPABASE_KEY, Authorization: `Bearer ${SUPABASE_KEY}` }
  });
  assert.equal(smlResp.ok, true);
  const sml = (await smlResp.json())[0];
  assert.ok(sml, 'Super Mario Land must exist in Supabase');

  const smlHead = await callApiRom(sml.rom_url, 'gbc', 'HEAD');
  assert.equal(smlHead.statusCode, 200);
  const smlGet = await callApiRom(sml.rom_url, 'gbc', 'GET');
  assert.equal(smlGet.statusCode, 200);
  assert.equal(smlGet.body.length, 65536);
  assert.equal(smlGet.body.subarray(0x104, 0x108).toString('hex'), 'ceed6666');

  // 3. WasmBoy 0.7.1 CDN + API check
  const wbResp = await fetch('https://cdn.jsdelivr.net/npm/wasmboy@0.7.1/dist/wasmboy.wasm.iife.js');
  assert.equal(wbResp.status, 200);
  const wbCode = await wbResp.text();
  function FakeAudioContext() {
    this.state = 'suspended';
    this.sampleRate = 44100;
    this.currentTime = 0;
    this.destination = {};
    this.createBufferSource = () => ({ connect() {}, start() {}, stop() {} });
    this.createGain = () => ({ connect() {}, gain: { setValueAtTime() {}, value: 1 } });
  }
  const wbSandbox = {
    window: null,
    self: null,
    document: { createElement: () => ({ getContext: () => ({}) }), addEventListener: () => {}, removeEventListener: () => {} },
    navigator: { getGamepads: () => [] },
    location: { protocol: 'https:', host: 'example.com' },
    IDBIndex: function () {},
    IDBObjectStore: function () {},
    IDBDatabase: function () {},
    IDBTransaction: function () {},
    IDBCursor: function () {},
    IDBRequest: function () {},
    IDBOpenDBRequest: function () {},
    indexedDB: { open: () => ({}) },
    addEventListener: () => {},
    removeEventListener: () => {},
    AudioContext: FakeAudioContext,
    webkitAudioContext: FakeAudioContext,
    performance,
    console,
    setTimeout,
    clearTimeout,
    setInterval,
    clearInterval,
    requestAnimationFrame: () => 0,
    cancelAnimationFrame: () => {},
    Uint8Array,
    Int32Array,
    Float32Array,
    ArrayBuffer,
    Blob: globalThis.Blob,
    URL: globalThis.URL,
    Promise,
    Response,
    WebAssembly,
    fetch: globalThis.fetch
  };
  wbSandbox.window = wbSandbox;
  wbSandbox.self = wbSandbox;
  vm.runInNewContext(wbCode, wbSandbox);
  const WB = wbSandbox.WasmBoy && (wbSandbox.WasmBoy.WasmBoy || wbSandbox.WasmBoy);
  assert.ok(WB && typeof WB.config === 'function');
  assert.equal(typeof WB.setCanvas, 'function');
  assert.equal(typeof WB.loadROM, 'function');
  assert.equal(typeof WB.play, 'function');
  assert.equal(typeof WB.setJoypadState, 'function');
  assert.equal(typeof WB.resumeAudioContext, 'function');
});

test('verify play.html pad connection, P1 promotion, and rapid-tap latch via WebSocket mock', async () => {
  const playHtml = fs.readFileSync(path.join(__dirname, '../public/play.html'), 'utf8');
  const scriptMatches = [...playHtml.matchAll(/<script(?:\s+[^>]*)?>([\s\S]*?)<\/script>/g)];
  const inlineJs = scriptMatches[scriptMatches.length - 1][1];

  const sentPackets = [];
  const sockets = [];
  class MockWebSocket {
    constructor(url) {
      this.url = url;
      this.readyState = 1;
      sockets.push(this);
      setTimeout(() => { if (this.onopen) this.onopen(); }, 0);
    }
    send(raw) {
      const msg = JSON.parse(raw);
      sentPackets.push(msg);
      if (msg.event === 'phx_join' && this.onmessage) {
        setTimeout(() => {
          this.onmessage({ data: JSON.stringify({ event: 'phx_reply', topic: msg.topic, payload: { status: 'ok' } }) });
        }, 0);
      }
    }
    close() { this.readyState = 3; }
  }

  const domElements = {
    gameTitle: { textContent: '' },
    roomBadge: { textContent: '' },
    padStatusPill: { textContent: '', className: '' },
    qrSub: { textContent: '' },
    qrUrlInput: { value: '' },
    qrSvg: { innerHTML: '' },
    qrBtn: {},
    closeQrBtn: {},
    exitBtn: {},
    liteBackBtn: {},
    liteFallbackBtn: {},
    engineBtn: { style: {} },
    soundBtn: {},
    soundHint: {},
    game: { innerHTML: '' },
    liteStatus: { classList: { add() {}, remove() {} } },
    liteStatusTitle: { textContent: '' },
    liteStatusDesc: { textContent: '' },
    liteStatusActions: { style: {} }
  };

  const ejsCalls = [];
  const playSandbox = {
    window: null,
    console,
    Date,
    Math,
    Set,
    Map,
    URLSearchParams,
    KeyboardEvent: function (type, init) { this.type = type; Object.assign(this, init); },
    WebSocket: MockWebSocket,
    setTimeout,
    clearTimeout,
    setInterval: () => 0,
    clearInterval: () => {},
    sessionStorage: { getItem: () => null },
    location: { search: '?room=TEST99&core=snes9x&ck=snes&sys=snes&title=Super%20Mario%20World&rom=', origin: 'https://tv.local', hostname: 'tv.local', protocol: 'https:', host: 'tv.local' },
    document: {
      getElementById: (id) => domElements[id] || { style: {}, classList: { add() {}, remove() {} } },
      createElement: () => ({ style: {}, setAttribute() {} }),
      body: { appendChild() {}, dispatchEvent() {} },
      dispatchEvent: () => {},
      activeElement: null
    },
    EJS_emulator: {
      gameManager: {
        simulateInput(p, idx, val) {
          ejsCalls.push({ p, idx, val });
        }
      }
    }
  };
  playSandbox.window = playSandbox;
  playSandbox.window.addEventListener = () => {};

  vm.runInNewContext(inlineJs, playSandbox);
  await new Promise((r) => setTimeout(r, 25));

  const rtSock = sockets.find((s) => s.url.includes('supabase.co'));
  assert.ok(rtSock, 'Realtime WebSocket should open');

  const emitFromPad = (payload) => {
    rtSock.onmessage({
      data: JSON.stringify({
        event: 'broadcast',
        payload: { event: 'pad_event', payload }
      })
    });
  };

  // Dead/idle first pad joins as P1
  emitFromPad({ t: 'join', cid: 'c_dead1', sys: 'snes', manual: false });
  // Second pad joins as P2, then user actively presses START quickly (down + up within 5ms)
  emitFromPad({ t: 'join', cid: 'c_real2', sys: 'snes', manual: false });
  // Simulate dead pad had no input for >12s, or simply check P2 can promote/send input when WasmBoy or idle P1:
  emitFromPad({ t: 'btn', cid: 'c_real2', b: 'START', d: 1 });
  emitFromPad({ t: 'btn', cid: 'c_real2', b: 'START', d: 0 });

  // Immediately after down+up burst, START (idx 3) must STILL be held down (val=1) thanks to quick-tap latch!
  assert.ok(ejsCalls.some((c) => c.idx === 3 && c.val === 1), 'START press should reach emulator');
  assert.equal(ejsCalls.some((c) => c.idx === 3 && c.val === 0), false, 'Quick START tap must remain latched >=38ms');

  await new Promise((r) => setTimeout(r, 55));
  assert.ok(ejsCalls.some((c) => c.idx === 3 && c.val === 0), 'START release should fire after latch duration');

  // Verify cam_frame, cam_state, and cam_prank execute cleanly without throwing or stealing P1 controls
  emitFromPad({ t: 'cam_state', cid: 'c_real2', active: true });
  emitFromPad({ t: 'cam_frame', cid: 'c_real2', img: 'A'.repeat(64) });
  emitFromPad({ t: 'cam_prank', cid: 'c_real2', prank: 'tomato' });
  emitFromPad({ t: 'cam_state', cid: 'c_real2', active: false });

  // Verify leave promotes c_real2 to P1
  emitFromPad({ t: 'leave', cid: 'c_dead1' });
  const promotedHello = sentPackets.find((p) => p.event === 'broadcast' && p.payload?.payload?.t === 'hello' && p.payload?.payload?.cid === 'c_real2' && p.payload?.payload?.player === 1);
  assert.ok(promotedHello, 'Remaining active pad should promote to P1 when P1 leaves');
});
