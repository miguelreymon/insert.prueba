'use strict';

(function () {
  const SUPABASE_BASE_URL = 'https://jncqbrijyptefsgljwjx.supabase.co';
  const SUPABASE_REST_URL = `${SUPABASE_BASE_URL}/rest/v1`;
  const SUPABASE_STORAGE_PUBLIC = `${SUPABASE_BASE_URL}/storage/v1/object/public`;
  const SUPABASE_KEY = 'sb_publishable_sDt_KaaLFQwIRcGOTqjHiA_3WIxRQV3';

  // Clave única obligatoria para acceder a la versión Web TV
  const UNIQUE_PIN = '12344';

  const BROWSER_CORES = {
    nes: { core: 'fceumm', padSys: 'nes', label: 'Nintendo NES' },
    snes: { core: 'snes9x', padSys: 'snes', label: 'Super Nintendo' },
    gbc: { core: 'gambatte', padSys: 'nes', label: 'Game Boy / Color' },
    gba: { core: 'mgba', padSys: 'snes', label: 'Game Boy Advance' },
    genesis: { core: 'genesis_plus_gx', padSys: 'snes', label: 'Mega Drive' },
    ngp: { core: 'mednafen_ngp', padSys: 'nes', label: 'NeoGeo Pocket' },
    arcade: { core: 'fbneo', padSys: 'snes', label: 'Arcade' }
  };

  const UNIVERSES = [
    { name: 'Mario', subtitle: 'Castillo Peach', avatarKey: 'mario', c1: '#1F5FC4', c2: '#0C2552', ring: '#6CB4FF', accent: '#E52521' },
    { name: 'Zelda', subtitle: 'Hyrule', avatarKey: 'zelda', c1: '#1C9B66', c2: '#0B4A36', ring: '#5FE0A0', accent: '#2E8A27' },
    { name: 'Pokémon', subtitle: 'Kanto', avatarKey: 'poke', c1: '#6B5A1C', c2: '#2E2A14', ring: '#FFD84A', accent: '#FFCB05' },
    { name: 'Animal Crossing', subtitle: 'Cafetería', avatarKey: 'ac', c1: '#169660', c2: '#0B3F30', ring: '#6EE8B0', accent: '#7AC943' },
    { name: 'Donkey Kong', subtitle: 'Isla DK', avatarKey: 'dk', c1: '#7A3F1C', c2: '#3A1C12', ring: '#FFFF9A', accent: '#C9552B' },
    { name: 'Kirby', subtitle: 'Dream Land', avatarKey: 'kirby', c1: '#8A2F6A', c2: '#3F1636', ring: '#FF9AD5', accent: '#EC4899' },
    { name: 'Metroid', subtitle: 'Tallon IV', avatarKey: 'metroid', c1: '#8A3A1C', c2: '#3A1A10', ring: '#FF9A5A', accent: '#FF5722' },
    { name: 'Splatoon', subtitle: 'Inkópolis', avatarKey: 'splat', c1: '#4C2B9A', c2: '#1E1248', ring: '#B48AFF', accent: '#A855F7' },
    { name: 'Star Fox', subtitle: 'Corneria', avatarKey: 'fox', c1: '#164E9E', c2: '#0A2150', ring: '#5AA8FF', accent: '#1F8BFF' },
    { name: 'Xenoblade', subtitle: 'Aionios', avatarKey: 'xeno', c1: '#2A2A6A', c2: '#14143A', ring: '#9A8AFF', accent: '#5B6CFF' },
    { name: 'Sonic', subtitle: 'Green Hill', avatarKey: 'sonic', c1: '#1456B0', c2: '#0A2650', ring: '#5AB0FF', accent: '#1F8BFF' },
    { name: 'PlayStation', subtitle: 'Especial', avatarKey: 'ps', c1: '#1F4A9A', c2: '#0A1F4E', ring: '#7AB0FF', accent: '#1F6BFF' }
  ];
  // Fix exact DK ring tint to match DashboardModels.kt
  UNIVERSES[4].ring = '#FF9A4A';

  const SERIES_CATALOG = {
    'series:mario': {
      key: 'series:mario',
      name: 'Mario Bros',
      shortName: 'MARIO BROS',
      watermark: 'MARIO',
      makerChip: 'SAGA MULTIPLATAFORMA · NINTENDO',
      tagline: 'Todos los juegos de Mario, Luigi, Yoshi y Wario reunidos de todas las consolas.',
      charAsset: '/assets/img/series_mario.webp',
      colors: {
        s: ['#E52521', '#FF7A1A'],
        bb: '#D92121',
        g1: 'rgba(229, 37, 33, 0.30)',
        g2: 'rgba(31, 139, 255, 0.24)',
        bg: 'rgb(36, 12, 18)'
      },
      matcher: (g) => /\bmario\b|luigi|yoshi|wario/i.test(g.title || '')
    },
    'series:pokemon': {
      key: 'series:pokemon',
      name: 'Pokémon',
      shortName: 'POKÉMON',
      watermark: 'POKÉMON',
      makerChip: 'SAGA MULTIPLATAFORMA · GAME FREAK',
      tagline: 'Todas las ediciones y aventuras de Pokémon de todos los emuladores.',
      charAsset: '/assets/img/series_poke.webp',
      colors: {
        s: ['#F59E0B', '#EF4444'],
        bb: '#D97706',
        g1: 'rgba(250, 204, 21, 0.30)',
        g2: 'rgba(239, 68, 68, 0.24)',
        bg: 'rgb(34, 24, 10)'
      },
      matcher: (g) => /pok[eé]mon/i.test(g.title || '')
    },
    'series:sonic': {
      key: 'series:sonic',
      name: 'Sonic',
      shortName: 'SONIC',
      watermark: 'SONIC',
      makerChip: 'SAGA MULTIPLATAFORMA · SEGA',
      tagline: 'Todos los juegos de Sonic reunidos de consolas Sega y Nintendo.',
      charAsset: '/assets/img/series_sonic.webp',
      colors: {
        s: ['#1F8BFF', '#2563EB'],
        bb: '#1D4ED8',
        g1: 'rgba(31, 139, 255, 0.32)',
        g2: 'rgba(56, 189, 248, 0.24)',
        bg: 'rgb(10, 24, 48)'
      },
      matcher: (g) => /\bsonic\b/i.test(g.title || '')
    },
    'series:metalslug': {
      key: 'series:metalslug',
      name: 'Metal Slug',
      shortName: 'METAL SLUG',
      watermark: 'METAL SLUG',
      makerChip: 'SAGA MULTIPLATAFORMA · SNK',
      tagline: 'Toda la acción arcade de Metal Slug en Neo Geo, Arcade y portátiles.',
      charAsset: '/assets/img/series_metalslug.webp',
      colors: {
        s: ['#475569', '#F59E0B'],
        bb: '#334155',
        g1: 'rgba(245, 158, 11, 0.28)',
        g2: 'rgba(100, 116, 139, 0.28)',
        bg: 'rgb(18, 24, 34)'
      },
      matcher: (g) => /metal\s*slug/i.test(g.title || '')
    }
  };

  function getSeriesConfig(consoleKey) {
    return SERIES_CATALOG[consoleKey] || null;
  }

  function formatSystemShort(system = '') {
    const s = String(system || '').trim();
    const up = s.toUpperCase();
    if (up.includes('SUPER NINTENDO') || up === 'SNES') return 'SNES';
    if (up.includes('NINTENDO NES') || up === 'NES') return 'NES';
    if (up.includes('GAME BOY ADVANCE') || up === 'GBA') return 'GBA';
    if (up.includes('GAME BOY')) return 'GB';
    if (up.includes('NINTENDO 64') || up === 'N64') return 'N64';
    if (up.includes('NINTENDO DS') || up === 'DS' || up === 'NDS') return 'NDS';
    if (up.includes('PLAYSTATION 1') || up === 'PLAYSTATION' || up === 'PS1') return 'PS1';
    if (up.includes('DREAMCAST')) return 'DC';
    if (up.includes('ARCADE')) return 'ARCADE';
    if (up.includes('NEOGEO POCKET')) return 'NGP';
    if (up.includes('VIRTUAL BOY')) return 'VBOY';
    if (up.includes('MASTER SYSTEM')) return 'SMS';
    if (up.includes('GAME GEAR')) return 'GG';
    if (up.includes('MEGA DRIVE') || up.includes('GENESIS')) return 'MD';
    return s.slice(0, 8) || 'RETRO';
  }

  const CAROUSEL_CONSOLES = [
    // Emuladores con versión Demo (primero a la izquierda)
    { label: 'NES', iconKey: 'nes', consoleKey: 'nes' },
    { label: 'Super Nintendo', iconKey: 'snes', consoleKey: 'snes' },
    { label: 'Game Boy', iconKey: 'gb', consoleKey: 'gbc' },
    { label: 'Arcade', iconKey: 'arcade', consoleKey: 'arcade' },
    { label: 'Game Boy Advance', iconKey: 'gba', consoleKey: 'gba' },
    { label: 'Mega Drive', iconKey: 'md', consoleKey: 'genesis' },
    // Series multiplataforma entre los emuladores disponibles
    { label: 'Mario Bros', iconKey: 'series_mario', consoleKey: 'series:mario', isSeries: true },
    { label: 'Pokémon', iconKey: 'series_poke', consoleKey: 'series:pokemon', isSeries: true },
    { label: 'Sonic', iconKey: 'series_sonic', consoleKey: 'series:sonic', isSeries: true },
    { label: 'Metal Slug', iconKey: 'series_metalslug', consoleKey: 'series:metalslug', isSeries: true },
    // Emuladores Premium (después)
    { label: 'PS1', iconKey: 'psx', consoleKey: 'psx' },
    { label: 'Nintendo 64', iconKey: 'n64', consoleKey: 'n64' },
    { label: 'Nintendo DS', iconKey: 'ds', consoleKey: 'ds' },
    { label: 'Dreamcast', iconKey: 'dc', consoleKey: 'dreamcast' },
    { label: 'PS2', iconKey: 'ps2', consoleKey: 'ps2' },
    { label: 'Switch', iconKey: 'sw1', consoleKey: 'switch' },
    { label: '3DS', iconKey: '3ds', consoleKey: '3ds' },
    { label: 'Wii', iconKey: 'wii', consoleKey: 'wii' },
    { label: 'Wii U', iconKey: 'wiiu', consoleKey: 'wiiu' },
    { label: 'GameCube', iconKey: 'gc', consoleKey: 'gc' },
    { label: 'PSP', iconKey: 'psp', consoleKey: 'psp' },
    { label: 'PS Vita', iconKey: 'vita', consoleKey: 'psvita' },
    { label: 'PS3', iconKey: 'ps3', consoleKey: 'ps3' },
    { label: 'PS4', iconKey: 'ps4', consoleKey: 'ps4' },
    { label: 'PS5', iconKey: 'ps5', consoleKey: 'ps5' },
    { label: 'Xbox 360', iconKey: 'x360', consoleKey: 'xbox-360' },
    { label: 'Xbox One', iconKey: 'xone', consoleKey: 'xbox-one' }
  ];

  const DEFAULT_RECENTS = [
    { title: 'Mario Kart 8 Deluxe', consoleKey: 'switch', systemLabel: 'Switch', timeLabel: 'hace 20m', progress: 0.72, coverUrl: '/assets/cov/mk8.webp' },
    { title: 'Zelda: Breath of the Wild', consoleKey: 'switch', systemLabel: 'Switch', timeLabel: 'ayer', progress: 0.45, coverUrl: '/assets/cov/botw.webp' },
    { title: 'Super Mario Odyssey', consoleKey: 'switch', systemLabel: 'Switch', timeLabel: 'hace 3d', progress: 0.25, coverUrl: '/assets/cov/odyssey.webp' }
  ];

  const GLOBAL_CHALLENGES = [
    { imgKey: 'mario', title: 'Any% · Mundo 1', kind: 'Speedrun', color: '#E52521', meta: '2:14 · Nico', big: '2d 4h', small: '1.284 jugadores' },
    { imgKey: 'kirby', title: 'Aguanta 10 oleadas', kind: 'Survival', color: '#D6338A', meta: 'Mejor 9 · Lucía', big: '5d', small: '612 jugadores' },
    { imgKey: 'sonic', title: 'Green Hill · Zona 1', kind: 'Time attack', color: '#1F7BE0', meta: '0:41 · Dani', big: '12h', small: '894 jugadores' }
  ];

  const FRIENDS_CHALLENGES = [
    { imgKey: 'zelda', title: 'Boss Rush sin daño', kind: '1 vs 1', color: '#2E8A27', meta: 'Dani te ha retado', big: 'Aceptar', small: 'termina en 3d' },
    { imgKey: 'dk', title: 'Barriles · puntos', kind: 'Arcade', color: '#C9552B', meta: 'Tú 12k · Lucía 16k', big: '−3.500', small: 'para superarla' },
    { imgKey: 'metroid', title: 'Tallon IV · 100%', kind: 'Speedrun', color: '#E8501A', meta: 'Tú 19:40 · Nico 18:02', big: '+1:38', small: 'de diferencia' }
  ];

  const FAKE_UPCOMING_CHALLENGES = [
    {
      id: 'sf2_one_hp',
      title: 'Street Fighter II · Último Aliento',
      consoleBadge: 'SNES',
      modeBadge: '1 HP · PRÓXIMAMENTE',
      description: 'Empiezas cada asalto con la vida parpadeando en rojo y pantalla con zoom dinámico.',
      objective: 'Gana 3 combates seguidos sin recibir ni un golpe',
      coverAsset: 'res:cover_tekken_2',
      accentStart: '#EF4444',
      accentEnd: '#991B1B'
    },
    {
      id: 'smw_dark_turbo',
      title: 'Super Mario World · Velo Oscuro',
      consoleBadge: 'SNES',
      modeBadge: 'LINTERNA · PRÓXIMAMENTE',
      description: 'Recorre Donut Plains completamente a oscuras guiado solo por una linterna temblorosa.',
      objective: 'Supera el nivel en menos de 01:15',
      coverAsset: 'res:cover_super_mario_world',
      accentStart: '#2563EB',
      accentEnd: '#1E3A8A'
    },
    {
      id: 'dkc_earthquake',
      title: 'Donkey Kong · Barriles Sísmicos',
      consoleBadge: 'SNES',
      modeBadge: 'CAOS · PRÓXIMAMENTE',
      description: 'Cada barril que lanzas provoca un terremoto de pantalla y lluvia de plátanos gigantes.',
      objective: 'Completa Jungle Hijinxs sin perder a Diddy',
      coverAsset: 'res:cover_donkey_kong_country',
      accentStart: '#D97706',
      accentEnd: '#92400E'
    },
    {
      id: 'metroid_glitch',
      title: 'Super Metroid · Visor Roto CRT',
      consoleBadge: 'SNES',
      modeBadge: 'SUPERVIVENCIA · PRÓXIMAMENTE',
      description: 'La señal de video cambia aleatoriamente entre blanco y negro, espejo y estática retro.',
      objective: 'Derrota al jefe inicial con menos de 50 de energía',
      coverAsset: 'res:cover_super_metroid',
      accentStart: '#9333EA',
      accentEnd: '#581C87'
    }
  ];

  const RES_ASSET_MAP = {
    'res:arcade': '/assets/res/arcade.jpg',
    'res:arcade_disc': '/assets/res/arcade_disc.jpg',
    'res:arcade_fighter': '/assets/res/arcade_fighter.jpg',
    'res:arcade_hero': '/assets/res/arcade_hero.jpg',
    'res:arcade_metal': '/assets/res/arcade_metal.jpg',
    'res:arcade_poster': '/assets/res/arcade_poster.png',
    'res:cover_tekken_2': '/assets/res/cover_tekken_2.png',
    'res:cover_super_mario_world': '/assets/res/cover_super_mario_world.png',
    'res:cover_donkey_kong_country': '/assets/res/cover_donkey_kong_country.png',
    'res:cover_super_metroid': '/assets/res/cover_super_metroid.png',
    'res:sabotage_hero_bg': '/assets/res/sabotage_hero_bg.jpg'
  };

  const $ = (sel) => document.querySelector(sel);
  const $$ = (sel) => Array.from(document.querySelectorAll(sel));

  const savedUniverseName = localStorage.getItem('ic_universe');
  const initialUniverse = UNIVERSES.find((u) => u.name === savedUniverseName) || UNIVERSES[0];

  const state = {
    authenticated: false,
    pinCode: '',
    pinLockedInput: false,
    universe: initialUniverse,
    themeDark: localStorage.getItem('ic_dark') === '1',
    palette: Math.min(3, Math.max(0, Number(localStorage.getItem('ic_palette') ?? 3))),
    brightness: Math.min(1.2, Math.max(0.4, Number(localStorage.getItem('ic_bright') ?? 0.82))),
    activeView: 'home',
    retosTab: 'global',
    chRankTab: 'global',
    dashboardData: null,
    consolesByKey: new Map(),
    games: [],
    supabaseConnected: null,
    consoleFilterMode: 'all',
    consoleSearchQuery: '',
    visibleLimit: 24,
    currentConsoleKey: null,
    topFeatIdx: 0,
    topFeatGames: [],
    selectedGame: null,
    roomCode: '',
    padSys: 'snes',
    players: new Map(),
    focusedEl: null
  };

  let retosAutoTimer = null;
  let topFeatTimer = null;
  let loaderTimer = null;
  let clockTimer = null;
  let countAnimRaf = null;
  let searchDebounce = null;
  let launchCancelled = false;

  // ==================== HELPERS ====================
  function escapeHtml(str) {
    return String(str || '')
      .replace(/&/g, '&amp;')
      .replace(/</g, '&lt;')
      .replace(/>/g, '&gt;')
      .replace(/"/g, '&quot;')
      .replace(/'/g, '&#39;');
  }

  function cleanStr(val, fallback = '') {
    if (val === null || val === undefined) return fallback;
    const s = String(val).trim();
    return !s || s.toLowerCase() === 'null' ? fallback : s;
  }

  function resolveAssetUrl(raw) {
    if (!raw) return '';
    if (RES_ASSET_MAP[raw]) return RES_ASSET_MAP[raw];
    if (/^https?:\/\//i.test(raw)) return raw;
    return `/assets/${raw.replace(/^\/+/, '')}`;
  }

  function consoleIconUrl(iconKey) {
    if (!iconKey) return '/assets/img/all.webp';
    return `/assets/img/${iconKey}.webp`;
  }

  function normalizeMatchTitle(raw) {
    return String(raw || '')
      .trim()
      .toLowerCase()
      .normalize('NFD')
      .replace(/[\u0300-\u036f]/g, '')
      .replace(/\./g, '')
      .replace(/ō/g, 'o')
      .replace(/ū/g, 'u')
      .replace(/[^a-z0-9\s]/g, ' ')
      .replace(/\s+/g, ' ')
      .trim();
  }

  function mapSystem(emulatorRaw = '') {
    const up = String(emulatorRaw || '').trim().toUpperCase();
    if (['NES', 'NINTENDO NES', 'FC', 'FAMICOM', 'NINTENDO ENTERTAINMENT SYSTEM'].includes(up)) return { system: 'Nintendo NES', key: 'nes' };
    if (['SNES', 'SUPER NINTENDO', 'SFC', 'SUPER FAMICOM', 'SUPER NINTENDO ENTERTAINMENT SYSTEM'].includes(up)) return { system: 'Super Nintendo', key: 'snes' };
    if (['PSP', 'PLAYSTATION PORTABLE', 'SONY PSP', 'PPSSPP'].includes(up)) return { system: 'PSP', key: 'psp' };
    if (['DREAMCAST', 'SEGA DREAMCAST', 'DC', 'FLYCAST'].includes(up)) return { system: 'Dreamcast', key: 'dreamcast' };
    if (['PS', 'PS1', 'PSX', 'PLAYSTATION', 'PLAYSTATION 1', 'SONY PLAYSTATION'].includes(up)) return { system: 'PlayStation 1', key: 'psx' };
    if (['N64', 'NINTENDO 64'].includes(up)) return { system: 'Nintendo 64', key: 'n64' };
    if (['ARCADE', 'MAME', 'FBNEO', 'NEO GEO', 'NEOGEO', 'RECREATIVAS'].includes(up) || up.includes('ARCADE') || up.includes('MAME') || up.includes('FBNEO')) {
      return { system: 'Arcade', key: 'arcade' };
    }
    if (['NGP', 'NEOGEO POCKET', 'NEO GEO POCKET', 'NEOGEO POCKET COLOR'].includes(up)) return { system: 'NeoGeo Pocket', key: 'ngp' };
    if (['GBA', 'GAME BOY ADVANCE'].includes(up)) return { system: 'Game Boy Advance', key: 'gba' };
    if (['GB', 'GBC', 'GAME BOY', 'GAME BOY COLOR'].includes(up)) return { system: 'Game Boy', key: 'gbc' };
    if (['MEGADRIVE', 'MEGA DRIVE', 'GENESIS', 'SEGA GENESIS', 'SEGA MEGA DRIVE', 'MD'].includes(up)) return { system: 'Mega Drive', key: 'genesis' };
    if (['NDS', 'DS', 'NINTENDO DS'].includes(up)) return { system: 'Nintendo DS', key: 'ds' };
    if (['3DS', 'NINTENDO 3DS'].includes(up)) return { system: 'Nintendo 3DS', key: '3ds' };
    if (['GC', 'GAMECUBE', 'NINTENDO GAMECUBE'].includes(up)) return { system: 'GameCube', key: 'gc' };
    if (['WII', 'NINTENDO WII'].includes(up)) return { system: 'Wii', key: 'wii' };
    if (['WII U', 'WIIU'].includes(up)) return { system: 'Wii U', key: 'wiiu' };
    if (['SWITCH', 'NINTENDO SWITCH', 'SW1'].includes(up)) return { system: 'Nintendo Switch', key: 'switch' };
    if (['PS2', 'PLAYSTATION 2'].includes(up)) return { system: 'PlayStation 2', key: 'ps2' };
    if (['PS3', 'PLAYSTATION 3'].includes(up)) return { system: 'PlayStation 3', key: 'ps3' };
    if (['PS4', 'PLAYSTATION 4'].includes(up)) return { system: 'PlayStation 4', key: 'ps4' };
    if (['PS5', 'PLAYSTATION 5'].includes(up)) return { system: 'PlayStation 5', key: 'ps5' };
    if (['PSVITA', 'PS VITA', 'VITA'].includes(up)) return { system: 'PS Vita', key: 'psvita' };
    if (['XBOX 360', 'X360'].includes(up)) return { system: 'Xbox 360', key: 'xbox-360' };
    if (['XBOX ONE', 'XONE'].includes(up)) return { system: 'Xbox One', key: 'xbox-one' };
    return { system: emulatorRaw || 'Retro', key: (emulatorRaw || 'retro').toLowerCase() };
  }

  function buildStorageCandidates(storagePath = '') {
    const clean = cleanStr(storagePath).replace(/^\/+/, '').replace(/ /g, '%20');
    if (!clean) return [];
    if (/^https?:\/\//i.test(clean)) return [clean];
    const out = [`${SUPABASE_STORAGE_PUBLIC}/${clean}`];
    if (!/^games\//i.test(clean)) out.push(`${SUPABASE_STORAGE_PUBLIC}/games/${clean}`);
    if (!/^roms\//i.test(clean)) out.push(`${SUPABASE_STORAGE_PUBLIC}/roms/${clean}`);
    return [...new Set(out)];
  }

  function formatByteSize(bytes) {
    if (!bytes || bytes <= 0) return 'Desconocido';
    if (bytes >= 1024 * 1024) return `${(bytes / (1024 * 1024)).toFixed(2)} MB`;
    if (bytes >= 1024) return `${(bytes / 1024).toFixed(1)} KB`;
    return `${bytes} B`;
  }

  function findSupabaseGameMatch(title, consoleKey) {
    const cleanTitle = normalizeMatchTitle(title);
    if (!cleanTitle || !state.games.length) return null;
    const scoped = consoleKey ? state.games.filter((g) => g.consoleKey === consoleKey) : state.games;
    const pool = scoped.length ? scoped : state.games;

    return (
      pool.find((g) => normalizeMatchTitle(g.title) === cleanTitle) ||
      state.games.find((g) => normalizeMatchTitle(g.title) === cleanTitle) ||
      pool.find((g) => {
        const t = normalizeMatchTitle(g.title);
        return t.includes(cleanTitle) || cleanTitle.includes(t);
      }) ||
      null
    );
  }

  // ==================== THEME & BRIGHTNESS ====================
  function applyTheme() {
    document.body.classList.toggle('theme-dark', state.themeDark);
    document.body.classList.toggle('theme-light', !state.themeDark);
    for (let i = 0; i < 4; i++) {
      document.body.classList.toggle(`palette-${i}`, state.palette === i);
    }
    const b = state.brightness;
    const brightOverlay = b <= 1
      ? `rgba(0, 0, 0, ${((1 - b) * 0.88).toFixed(3)})`
      : `rgba(255, 255, 255, ${((b - 1) * 0.38).toFixed(3)})`;
    document.documentElement.style.setProperty('--bg-bright', b.toFixed(2));
    document.documentElement.style.setProperty('--bright-overlay', brightOverlay);

    localStorage.setItem('ic_dark', state.themeDark ? '1' : '0');
    localStorage.setItem('ic_palette', String(state.palette));
    localStorage.setItem('ic_bright', b.toFixed(2));

    $('#toggleLightBtn')?.classList.toggle('active', !state.themeDark);
    $('#toggleDarkBtn')?.classList.toggle('active', state.themeDark);
    $$('.dr-swatch').forEach((dot) => {
      dot.classList.toggle('active', Number(dot.dataset.pal) === state.palette);
    });

    if (state.activeView === 'console' && state.currentConsoleKey) {
      applyConsoleColors(state.currentConsoleKey);
    }
  }

  // ==================== INTRO PIN (ÚNICO: 12344) ====================
  function renderPinSlots() {
    const slots = $$('#pinDots .kp-slot');
    slots.forEach((slot, idx) => {
      slot.classList.toggle('filled', idx < state.pinCode.length);
    });
  }

  function resetPinUi() {
    state.pinCode = '';
    state.pinLockedInput = false;
    const kp = $('#kpCard');
    const lbl = $('#kpLabel');
    const code = $('#pinDots');
    if (kp) kp.classList.remove('ok', 'err');
    if (code) code.classList.remove('shake');
    if (lbl) lbl.textContent = 'INTRODUCE LA CLAVE DE ACCESO';
    renderPinSlots();
  }

  function submitPin(pin) {
    if (state.pinLockedInput) return;
    const kp = $('#kpCard');
    const lbl = $('#kpLabel');
    const code = $('#pinDots');

    if (pin !== UNIQUE_PIN) {
      state.pinLockedInput = true;
      kp?.classList.remove('ok');
      kp?.classList.add('err');
      if (lbl) lbl.textContent = 'CLAVE INCORRECTA';
      if (code) {
        code.classList.remove('shake');
        void code.offsetWidth;
        code.classList.add('shake');
      }
      setTimeout(() => {
        resetPinUi();
      }, 520);
      return;
    }

    state.pinLockedInput = true;
    state.authenticated = true;
    try {
      sessionStorage.setItem('ic_tv_auth', UNIQUE_PIN);
    } catch (_e) {}

    kp?.classList.remove('err');
    kp?.classList.add('ok');
    if (lbl) lbl.textContent = 'ACCESO CONCEDIDO';

    setTimeout(() => {
      state.pinLockedInput = false;
      $('#pinStep')?.classList.add('hidden');
      $('#universeStep')?.classList.remove('hidden');
      $('#introUniBg')?.classList.add('on');
      focusInitialElement();
    }, 220);
  }

  function handlePinKey(key) {
    if (state.pinLockedInput) return;
    const kp = $('#kpCard');
    const lbl = $('#kpLabel');

    if (key === 'clear') {
      resetPinUi();
      return;
    }
    if (key === 'back') {
      state.pinCode = state.pinCode.slice(0, -1);
      kp?.classList.remove('ok', 'err');
      if (lbl) lbl.textContent = 'INTRODUCE LA CLAVE DE ACCESO';
      renderPinSlots();
      return;
    }
    if (/^\d$/.test(key) && state.pinCode.length < 5) {
      state.pinCode += key;
      kp?.classList.remove('ok', 'err');
      if (lbl) lbl.textContent = 'INTRODUCE LA CLAVE DE ACCESO';
      renderPinSlots();
      if (state.pinCode.length === 5) {
        submitPin(state.pinCode);
      }
    }
  }

  function renderUniverses() {
    const grid = $('#universeGrid');
    if (!grid) return;
    grid.innerHTML = UNIVERSES.map((u, idx) => `
      <button
        type="button"
        class="uni-card"
        data-f
        data-uni="${idx}"
        style="background:linear-gradient(135deg,${u.c1},${u.c2});--ring:${u.ring}">
        <div class="uni-av-ring">
          <img src="/assets/i2/a_${u.avatarKey}.webp" alt="${escapeHtml(u.name)}">
        </div>
        <strong>${escapeHtml(u.name)}</strong>
        <span>${escapeHtml(u.subtitle)}</span>
      </button>
    `).join('');

    grid.querySelectorAll('.uni-card').forEach((btn) => {
      btn.onclick = () => {
        if (!state.authenticated) return;
        const selected = UNIVERSES[Number(btn.dataset.uni)] || UNIVERSES[0];
        state.universe = selected;
        try { localStorage.setItem('ic_universe', selected.name); } catch (_e) {}
        enterDashboard();
      };
    });
  }

  function ensureIntroGifActive(active) {
    const gifEl = $('.in-gif');
    if (!gifEl) return;
    if (active) {
      if (!gifEl.getAttribute('src')) gifEl.src = '/assets/gifbg.webp';
    } else {
      gifEl.removeAttribute('src');
    }
  }

  function lockToPinScreen() {
    state.authenticated = false;
    try {
      sessionStorage.removeItem('ic_tv_auth');
      sessionStorage.removeItem('ic_from_play');
    } catch (_e) {}
    closeAllModalsAndDrawers();
    stopAutoTimers();
    ensureIntroGifActive(true);
    $('#mainShell')?.classList.add('hidden');
    $('#introScreen')?.classList.remove('hidden', 'fading-out');
    $('#introUniBg')?.classList.remove('on');
    $('#universeStep')?.classList.add('hidden');
    $('#pinStep')?.classList.remove('hidden');
    resetPinUi();
    focusInitialElement();
  }

  function enterDashboard() {
    if (!state.authenticated) return;
    const intro = $('#introScreen');
    intro?.classList.add('fading-out');
    $('#mainShell')?.classList.remove('hidden');

    renderUniverseUI();
    updateClock();
    renderRecentGames();
    renderRetos();
    renderCarousel();
    showView('home');
    try {
      if (sessionStorage.getItem('ic_room_code')) {
        ensureRoomStarted();
      }
    } catch (_e) {}
    startRetosAutoRotate();

    if (!clockTimer) {
      clockTimer = setInterval(updateClock, 15000);
    }

    setTimeout(() => {
      if (state.authenticated) {
        intro?.classList.add('hidden');
        intro?.classList.remove('fading-out');
        ensureIntroGifActive(false);
      }
    }, 320);
  }

  // ==================== CLOCK & UNIVERSE PROFILE ====================
  function updateClock() {
    const now = new Date();
    const hh = String(now.getHours()).padStart(2, '0');
    const mm = String(now.getMinutes()).padStart(2, '0');
    const h = now.getHours();
    const greet = (h >= 6 && h <= 12) ? '¡Buenos días!' : (h >= 13 && h <= 20 ? '¡Buenas tardes!' : '¡Buenas noches!');

    const clockEl = $('#clockText');
    const greetEl = $('#greetingText');
    if (clockEl) clockEl.textContent = `${hh}:${mm}`;
    if (greetEl) greetEl.textContent = greet;
  }

  function renderUniverseUI() {
    const u = state.universe || UNIVERSES[0];
    const avatarUrl = `/assets/i2/a_${u.avatarKey}.webp`;
    const heroAvatar = $('#heroAvatarImg');
    const heroName = $('#heroUsername');
    const heroSub = $('#heroSub');
    const accAvatar = $('#accAvatarImg');
    const accName = $('#accName');
    const accUni = $('#accUniverse');

    if (heroAvatar) heroAvatar.src = avatarUrl;
    if (heroName) heroName.textContent = 'Invitado';
    if (heroSub) heroSub.textContent = `Universo ${u.name} · ${u.subtitle}`;
    if (accAvatar) accAvatar.src = avatarUrl;
    if (accName) accName.textContent = 'Invitado';
    if (accUni) accUni.textContent = `Universo ${u.name} · Clave Smart TV activa`;
  }

  // ==================== RECENT GAMES (SEGUIR JUGANDO) ====================
  function loadRecentEntries() {
    let saved = [];
    try {
      const raw = localStorage.getItem('ic_recents');
      if (raw) {
        const parsed = JSON.parse(raw);
        if (Array.isArray(parsed)) saved = parsed;
      }
    } catch (_e) {}

    const list = [];
    const seen = new Set();
    for (const item of saved) {
      if (!item || !item.title) continue;
      const key = normalizeMatchTitle(item.title);
      if (seen.has(key)) continue;
      seen.add(key);
      list.push(item);
      if (list.length >= 3) break;
    }

    for (const def of DEFAULT_RECENTS) {
      if (list.length >= 3) break;
      const key = normalizeMatchTitle(def.title);
      if (!seen.has(key)) {
        seen.add(key);
        list.push(def);
      }
    }
    return list;
  }

  function recordPlayedGame(game) {
    if (!game || !game.title) return;
    let saved = [];
    try {
      const raw = localStorage.getItem('ic_recents');
      if (raw) {
        const parsed = JSON.parse(raw);
        if (Array.isArray(parsed)) saved = parsed;
      }
    } catch (_e) {}

    const shortSys = CAROUSEL_CONSOLES.find((c) => c.consoleKey === game.consoleKey)?.label || game.system || 'Retro';
    const entry = {
      id: game.id || '',
      title: game.title,
      consoleKey: game.consoleKey || 'nes',
      systemLabel: shortSys,
      timeLabel: 'ahora',
      progress: 0.65,
      coverUrl: game.coverUrl || ''
    };
    const key = normalizeMatchTitle(entry.title);
    const filtered = saved.filter((x) => x && normalizeMatchTitle(x.title) !== key);
    const next = [entry, ...filtered].slice(0, 6);
    try { localStorage.setItem('ic_recents', JSON.stringify(next)); } catch (_e) {}
  }

  function renderRecentGames() {
    const container = $('#recentGamesList');
    if (!container) return;
    const entries = loadRecentEntries();

    container.innerHTML = entries.map((item, idx) => {
      const pct = Math.round(Math.min(1, Math.max(0.08, Number(item.progress || 0.5))) * 100);
      const cov = resolveAssetUrl(item.coverUrl || '');
      const initials = escapeHtml(item.title.slice(0, 12));
      return `
        <button type="button" class="sg-row" data-f data-recent-idx="${idx}">
          <div class="sg-cov">
            ${cov ? `<img src="${escapeHtml(cov)}" alt="${escapeHtml(item.title)}" onerror="this.remove()">` : `<span>${initials}</span>`}
          </div>
          <div class="sg-meta">
            <strong>${escapeHtml(item.title)}</strong>
            <div class="sg-sub-row">
              <span class="sg-sys-pill">${escapeHtml(item.systemLabel || 'Retro')}</span>
              <span class="sg-time">${escapeHtml(item.timeLabel || 'reciente')}</span>
            </div>
            <div class="sg-prog-track"><div class="sg-prog-fill" style="width:${pct}%"></div></div>
          </div>
          <span class="sg-go">▶</span>
        </button>
      `;
    }).join('');

    container.querySelectorAll('.sg-row').forEach((row) => {
      row.onclick = () => {
        const entry = entries[Number(row.dataset.recentIdx)];
        if (!entry) return;
        const match = (entry.id && state.games.find((g) => g.id === entry.id)) || findSupabaseGameMatch(entry.title, entry.consoleKey);
        if (match && match.webPlayable) {
          openLaunchOverlay(match);
        } else if (entry.consoleKey) {
          openConsoleHub(entry.consoleKey);
        }
      };
    });
  }

  // ==================== RETOS (HOME WIDGET + SCREEN) ====================
  function renderRetos() {
    const isGlobal = state.retosTab === 'global';
    $('#retosTabGlobal')?.classList.toggle('active', isGlobal);
    $('#retosTabAmigos')?.classList.toggle('active', !isGlobal);
    const rankLbl = $('#retosRankLabel');
    const rankNum = $('#retosRankNum');
    if (rankLbl) rankLbl.textContent = isGlobal ? 'Tu puesto' : 'En amigos';
    if (rankNum) rankNum.textContent = isGlobal ? '#12' : '#2';

    const list = isGlobal ? GLOBAL_CHALLENGES : FRIENDS_CHALLENGES;
    const container = $('#retosList');
    if (!container) return;

    container.innerHTML = list.map((c) => `
      <button type="button" class="rt-row" data-f>
        <div class="rt-row-av" style="border-color:${c.color}">
          <img src="/assets/i2/a_${c.imgKey}.webp" alt="${escapeHtml(c.title)}">
        </div>
        <div class="rt-row-mid">
          <strong>${escapeHtml(c.title)}</strong>
          <div class="rt-row-sub">
            <span class="rt-kind-pill" style="background:${c.color}">${escapeHtml(c.kind)}</span>
            <span class="rt-meta-txt">${escapeHtml(c.meta)}</span>
          </div>
        </div>
        <div class="rt-row-right">
          <b>${escapeHtml(c.big)}</b>
          <small>${escapeHtml(c.small)}</small>
        </div>
      </button>
    `).join('');

    container.querySelectorAll('.rt-row').forEach((row) => {
      row.onclick = () => showView('challenges');
    });
  }

  function startRetosAutoRotate() {
    if (retosAutoTimer) clearInterval(retosAutoTimer);
    retosAutoTimer = setInterval(() => {
      if (!state.authenticated || state.activeView !== 'home') return;
      if (isAnyOverlayOpen()) return;
      state.retosTab = state.retosTab === 'global' ? 'amigos' : 'global';
      renderRetos();
    }, 7000);
  }

  function updateChallengesRankTabs() {
    const isGlobal = state.chRankTab !== 'amigos';
    $('#chTabGlobal')?.classList.toggle('active', isGlobal);
    $('#chTabAmigos')?.classList.toggle('active', !isGlobal);
    $('#globalChallengesGrid')?.classList.toggle('hidden', !isGlobal);
    $('#friendsChallengesGrid')?.classList.toggle('hidden', isGlobal);
    const rankLbl = $('#chRankLabel');
    const rankNum = $('#chRankNum');
    if (rankLbl) rankLbl.textContent = isGlobal ? 'Tu puesto' : 'En amigos';
    if (rankNum) rankNum.textContent = isGlobal ? '#12' : '#2';
  }

  function renderChallengesScreen() {
    const recEl = $('#chRecordText');
    if (recEl) {
      let best = 0;
      try { best = Number(localStorage.getItem('ic_tv_smb3_sabotage_best') || 0); } catch (_e) {}
      recEl.textContent = best > 0
        ? `${best.toLocaleString('es-ES')} PTS`
        : 'SABOTAJES';
    }
    const smb3Cover = $('#smb3ChallengeCover');
    if (smb3Cover) {
      const smb3 = state.games.find((g) => g.id === 'super-mario-bros-3') || findSupabaseGameMatch('Super Mario Bros 3', 'nes');
      if (smb3 && smb3.coverUrl && smb3Cover.getAttribute('src') !== smb3.coverUrl) {
        smb3Cover.onerror = () => { smb3Cover.src = '/assets/res/cover_super_mario_world.png'; };
        smb3Cover.src = smb3.coverUrl;
      }
    }

    const upGrid = $('#upcomingChallengesGrid');
    if (upGrid) {
      upGrid.innerHTML = FAKE_UPCOMING_CHALLENGES.map((ch) => `
        <button type="button" class="sg-row" data-f data-up-id="${escapeHtml(ch.id)}">
          <div class="sg-cov" style="border-color:${escapeHtml(ch.accentStart)}">
            <img src="${escapeHtml(resolveAssetUrl(ch.coverAsset))}" alt="${escapeHtml(ch.title)}">
          </div>
          <div class="sg-meta">
            <strong>${escapeHtml(ch.title)}</strong>
            <div class="sg-sub-row">
              <span class="sg-sys-pill" style="background:${escapeHtml(ch.accentStart)}">${escapeHtml(ch.consoleBadge)}</span>
              <span class="sg-time">${escapeHtml(ch.objective)}</span>
            </div>
          </div>
          <span class="ch-up-lock">Pronto</span>
        </button>
      `).join('');

      upGrid.querySelectorAll('.sg-row').forEach((card) => {
        card.onclick = () => {
          const ch = FAKE_UPCOMING_CHALLENGES.find((x) => x.id === card.dataset.upId);
          if (!ch) return;
          openInfoModal(
            '/assets/img/star.webp',
            ch.title.toUpperCase(),
            `${ch.description}\n\nObjetivo oficial: ${ch.objective}.\n\nEste desafío estará disponible próximamente en la temporada.`
          );
        };
      });
    }

    const renderList = (items) => items.map((c) => `
      <div class="rt-row">
        <div class="rt-row-av" style="border-color:${c.color}">
          <img src="/assets/i2/a_${c.imgKey}.webp" alt="${escapeHtml(c.title)}">
        </div>
        <div class="rt-row-mid">
          <strong>${escapeHtml(c.title)}</strong>
          <div class="rt-row-sub">
            <span class="rt-kind-pill" style="background:${c.color}">${escapeHtml(c.kind)}</span>
            <span class="rt-meta-txt">${escapeHtml(c.meta)}</span>
          </div>
        </div>
        <div class="rt-row-right">
          <b>${escapeHtml(c.big)}</b>
          <small>${escapeHtml(c.small)}</small>
        </div>
      </div>
    `).join('');

    const gCol = $('#globalChallengesGrid');
    const fCol = $('#friendsChallengesGrid');
    if (gCol) gCol.innerHTML = renderList(GLOBAL_CHALLENGES);
    if (fCol) fCol.innerHTML = renderList(FRIENDS_CHALLENGES);
    updateChallengesRankTabs();
  }

  // ==================== CONSOLE CAROUSEL ====================
  function renderCarousel() {
    const el = $('#consoleCarousel');
    if (!el) return;
    el.innerHTML = CAROUSEL_CONSOLES.map((c) => {
      const isSeries = Boolean(c.isSeries || getSeriesConfig(c.consoleKey));
      const isWeb = !isSeries && Boolean(BROWSER_CORES[c.consoleKey]);
      const badgeHtml = isSeries
        ? '<span class="tile-web-badge tile-series-badge">Serie</span>'
        : (isWeb ? '<span class="tile-web-badge">Demo</span>' : '');
      return `
        <button type="button" class="console-tile ${isWeb ? 'playable' : ''} ${isSeries ? 'series-tile' : ''}" data-f data-console="${c.consoleKey}">
          ${badgeHtml}
          <img src="${consoleIconUrl(c.iconKey)}" alt="${escapeHtml(c.label)}" loading="lazy">
          <strong>${escapeHtml(c.label)}</strong>
        </button>
      `;
    }).join('');

    el.querySelectorAll('.console-tile').forEach((tile) => {
      tile.onclick = () => openConsoleHub(tile.dataset.console);
    });
  }

  // ==================== SUPABASE DATA & DASHBOARD JSON ====================
  async function loadDashboardData() {
    try {
      const resp = await fetch('/assets/dashboard_data.json');
      if (!resp.ok) return;
      const data = await resp.json();
      state.dashboardData = data;
      state.consolesByKey.clear();
      for (const c of data.consoles || []) {
        state.consolesByKey.set(c.k, c);
      }
    } catch (e) {
      console.warn('No se pudo cargar dashboard_data.json', e);
    }
  }

  function animateGamesCounter(target) {
    if (countAnimRaf) cancelAnimationFrame(countAnimRaf);
    const numEl = $('#totalGamesCount');
    if (!numEl) return;
    const start = performance.now();
    const duration = 520;
    const step = (now) => {
      const t = Math.min(1, (now - start) / duration);
      const eased = 1 - Math.pow(1 - t, 3);
      const val = Math.round(target * eased);
      numEl.textContent = val.toLocaleString('es-ES');
      if (t < 1) {
        countAnimRaf = requestAnimationFrame(step);
      } else {
        numEl.textContent = target.toLocaleString('es-ES');
      }
    };
    countAnimRaf = requestAnimationFrame(step);
  }

  async function loadGamesFromSupabase() {
    const dot = $('#supabaseDot');
    const numEl = $('#totalGamesCount');
    const lblEl = $('#totalGamesLabel');
    if (dot) dot.className = 'gc-dot loading';
    if (numEl) numEl.textContent = '…';
    if (lblEl) lblEl.textContent = 'CARGANDO';

    try {
      const pageSize = 1000;
      let offset = 0;
      const allRows = [];

      while (true) {
        const resp = await fetch(`${SUPABASE_REST_URL}/games?select=*`, {
          headers: {
            apikey: SUPABASE_KEY,
            Authorization: `Bearer ${SUPABASE_KEY}`,
            Accept: 'application/json',
            Range: `${offset}-${offset + pageSize - 1}`
          }
        });
        if (!resp.ok) {
          if (offset === 0) throw new Error(`HTTP ${resp.status}`);
          break;
        }
        const arr = await resp.json();
        if (!Array.isArray(arr) || arr.length === 0) break;
        allRows.push(...arr);
        if (arr.length < pageSize) break;
        offset += pageSize;
      }

      state.games = allRows.map((obj, idx) => {
        const id = cleanStr(obj.id, String(idx));
        const slug = cleanStr(obj.slug, id);
        const title = cleanStr(obj.title, slug || 'Sin título');
        const emulatorRaw = cleanStr(obj.emulator) || cleanStr(obj.platform);
        const { system, key: consoleKey } = mapSystem(emulatorRaw);
        const year = cleanStr(obj.year);
        const developer = cleanStr(obj.developer) || cleanStr(obj.publisher);
        const genre = cleanStr(obj.genre, 'Retro');
        const language = cleanStr(obj.language);

        let description = cleanStr(obj.description);
        if (!description && Array.isArray(obj.long_description)) {
          description = obj.long_description.map((x) => cleanStr(x)).filter(Boolean).join('\n\n');
        }

        const imageUrlRaw = cleanStr(obj.image_url) || cleanStr(obj.cover_url);
        const storageCoverPath = cleanStr(obj.storage_cover_path);
        const coverUrl = imageUrlRaw || buildStorageCandidates(storageCoverPath)[0] || '';

        const romUrlRaw = cleanStr(obj.rom_url);
        const storageRomPath = cleanStr(obj.storage_rom_path);
        const storageRomSize = Number(obj.storage_rom_size || 0);
        const variantUrls = Array.isArray(obj.rom_variants)
          ? obj.rom_variants
              .map((v) => cleanStr(v?.url) || cleanStr(v?.rom_url) || buildStorageCandidates(v?.storage_rom_path)[0] || '')
              .filter(Boolean)
          : [];

        const romCandidates = [
          ...buildStorageCandidates(storageRomPath),
          ...(romUrlRaw ? [romUrlRaw] : []),
          ...variantUrls
        ].filter((v, i, a) => v && a.indexOf(v) === i);

        const rawFileSize = cleanStr(obj.file_size);
        const fileSize = rawFileSize && rawFileSize !== 'Desconocido' && rawFileSize !== 'Original'
          ? rawFileSize
          : (storageRomSize > 0 ? formatByteSize(storageRomSize) : 'Desconocido');

        const browserInfo = BROWSER_CORES[consoleKey] || null;
        return {
          id,
          slug,
          title,
          system,
          consoleKey,
          year,
          developer,
          genre,
          language,
          fileSize,
          description,
          coverUrl,
          romUrl: romCandidates[0] || '',
          romCandidates,
          webPlayable: Boolean(browserInfo && romCandidates.length > 0),
          ejsCore: browserInfo ? browserInfo.core : null,
          padSys: browserInfo ? browserInfo.padSys : 'snes'
        };
      });

      state.supabaseConnected = true;
      if (dot) dot.className = 'gc-dot ok';
      if (lblEl) lblEl.textContent = 'JUEGOS';
      animateGamesCounter(state.games.length);
    } catch (err) {
      console.error('Catalog error:', err);
      state.supabaseConnected = false;
      if (dot) dot.className = 'gc-dot err';
      if (numEl) numEl.textContent = '!';
      if (lblEl) lblEl.textContent = 'REINTENTAR';
    }

    if (state.authenticated && state.activeView === 'console' && state.currentConsoleKey) {
      renderConsoleGamesGrid(state.currentConsoleKey);
    }
  }

  // ==================== VIEWS & CONSOLE HUB ====================
  function showView(viewName) {
    state.activeView = viewName;
    $('#homeView')?.classList.toggle('hidden', viewName !== 'home');
    $('#consoleView')?.classList.toggle('hidden', viewName !== 'console');
    $('#challengesView')?.classList.toggle('hidden', viewName !== 'challenges');
    $('#navHomeBtn')?.classList.toggle('active', viewName === 'home');

    if (viewName !== 'console') {
      hubImgQueueToken++;
      if (topFeatTimer) {
        clearInterval(topFeatTimer);
        topFeatTimer = null;
      }
    }
    if (viewName === 'challenges') {
      renderChallengesScreen();
    }
    focusInitialElement();
  }

  function getGamesForHub(consoleKey) {
    const seriesCfg = getSeriesConfig(consoleKey);
    if (seriesCfg) {
      return state.games
        .filter((g) => seriesCfg.matcher(g))
        .slice()
        .sort((a, b) => ((b.webPlayable ? 1 : 0) - (a.webPlayable ? 1 : 0)));
    }
    return state.games.filter((g) => g.consoleKey === consoleKey);
  }

  function applyConsoleColors(consoleKey) {
    const view = $('#consoleView');
    const bgLayer = $('#consoleBgLayer');
    if (!view || !bgLayer) return;

    const seriesCfg = getSeriesConfig(consoleKey);
    const meta = seriesCfg ? seriesCfg.colors : state.consolesByKey.get(consoleKey);
    const s1 = meta?.s?.[0] || '#FF3C4E';
    const s2 = meta?.s?.[1] || '#FF7A5C';
    const bb = meta?.bb || s1;
    const g1 = meta?.g1 || 'rgba(31, 139, 255, 0.28)';
    const g2 = meta?.g2 || 'rgba(255, 87, 34, 0.24)';

    view.style.setProperty('--con-s1', s1);
    view.style.setProperty('--con-s2', s2);
    view.style.setProperty('--con-bb', bb);

    if (state.themeDark) {
      view.style.setProperty('--cp-tx', '#FFFFFF');
      view.style.setProperty('--cp-mut', '#9AA4AD');
      view.style.setProperty('--cp-panel', 'rgba(8, 8, 12, 0.84)');
      view.style.setProperty('--cp-border', 'rgba(255, 255, 255, 0.12)');
      view.style.setProperty('--cp-num-fill', '#0F0F16');

      const baseBg = meta?.bg || 'rgb(15, 23, 42)';
      const bgCss = baseBg.includes('gradient')
        ? baseBg
        : `linear-gradient(180deg, ${baseBg} 0%, #07090E 100%)`;
      bgLayer.style.background = `
        radial-gradient(circle at 82% 20%, ${g1} 0%, transparent 55%),
        radial-gradient(circle at 18% 45%, ${g2} 0%, transparent 55%),
        ${bgCss}
      `;
    } else {
      view.style.setProperty('--cp-tx', '#1D1F26');
      view.style.setProperty('--cp-mut', '#4B5565');
      view.style.setProperty('--cp-panel', 'rgba(255, 255, 255, 0.86)');
      view.style.setProperty('--cp-border', 'rgba(16, 24, 40, 0.12)');
      view.style.setProperty('--cp-num-fill', '#FFFFFF');

      bgLayer.style.background = `
        radial-gradient(circle at 82% 18%, ${g1} 0%, transparent 52%),
        radial-gradient(circle at 18% 44%, ${g2} 0%, transparent 52%),
        linear-gradient(180deg, #F3F6FB 0%, #E3EAF5 100%)
      `;
    }
  }

  function renderConsoleRail(activeKey) {
    const rail = $('#consoleRail');
    if (!rail) return;
    rail.innerHTML = `
      <button type="button" class="rail-btn" data-f data-rail-home="1" title="Volver al Home" aria-label="Home">
        <img src="/assets/img/homei.webp" alt="Home">
      </button>
    ` + CAROUSEL_CONSOLES.map((c) => `
      <button
        type="button"
        class="rail-btn ${c.consoleKey === activeKey ? 'active' : ''}"
        data-f
        data-rail-console="${c.consoleKey}"
        title="${escapeHtml(c.label)}"
        aria-label="${escapeHtml(c.label)}">
        <img src="${consoleIconUrl(c.iconKey)}" alt="${escapeHtml(c.label)}">
      </button>
    `).join('');

    rail.querySelector('[data-rail-home]')?.addEventListener('click', () => {
      state.currentConsoleKey = null;
      showView('home');
    });
    rail.querySelectorAll('[data-rail-console]').forEach((btn) => {
      btn.addEventListener('click', () => openConsoleHub(btn.dataset.railConsole));
    });
  }

  function renderTopFeatured() {
    const games = state.topFeatGames;
    const section = $('#hubTopSection');
    if (!section) return;
    if (!games || games.length === 0) {
      section.classList.add('hidden');
      return;
    }
    section.classList.remove('hidden');

    const activeIdx = state.topFeatIdx % games.length;
    const seriesCfg = getSeriesConfig(state.currentConsoleKey);
    const meta = state.consolesByKey.get(state.currentConsoleKey);
    const shortName = seriesCfg?.shortName || meta?.sh || state.currentConsoleKey?.toUpperCase() || 'TOP';

    const rowsEl = $('#hubTopListRows');
    if (rowsEl) {
      rowsEl.innerHTML = games.map((tg, idx) => {
        const isActive = idx === activeIdx;
        const cov = resolveAssetUrl(tg.i_asset || tg.i || '');
        return `
          <button type="button" class="cp-top-row ${isActive ? 'active' : ''}" data-f data-top-idx="${idx}">
            <div class="cp-top-thumb">
              ${cov ? `<img src="${escapeHtml(cov)}" alt="${escapeHtml(tg.t)}" onerror="this.remove()">` : ''}
            </div>
            <div class="cp-top-meta">
              <div class="cp-top-rank">#${idx + 1} EN ${escapeHtml(shortName)}</div>
              <div class="cp-top-title">${escapeHtml(tg.t)}</div>
              <div class="cp-top-sub">${escapeHtml([tg.y, tg.g].filter(Boolean).join(' · '))}</div>
            </div>
            ${isActive ? '<div class="cp-top-pb"><div class="cp-top-pb-fill"></div></div>' : ''}
          </button>
        `;
      }).join('');

      rowsEl.querySelectorAll('.cp-top-row').forEach((row) => {
        row.onclick = () => {
          const clickedIdx = Number(row.dataset.topIdx);
          if (clickedIdx === state.topFeatIdx) {
            triggerFeaturedGameLaunch(games[clickedIdx]);
          } else {
            state.topFeatIdx = clickedIdx;
            renderTopFeatured();
            resetTopFeatAutoTimer();
          }
        };
      });
    }

    const activeGame = games[activeIdx];
    const shotUrl = resolveAssetUrl(activeGame.h_asset || activeGame.h || activeGame.i_asset || activeGame.i || '');
    const blurUrl = resolveAssetUrl(activeGame.i_asset || activeGame.i || activeGame.h_asset || activeGame.h || '');

    const featBlur = $('#hubFeatBlur');
    const featShot = $('#hubFeatShot');
    if (featBlur) featBlur.src = blurUrl;
    if (featShot) {
      featShot.style.display = shotUrl ? 'block' : 'none';
      featShot.src = shotUrl;
    }

    const rankPill = $('#hubFeatRankPill');
    const genrePill = $('#hubFeatGenrePill');
    const featTitle = $('#hubFeatTitle');
    const featSub = $('#hubFeatSub');
    const featSyn = $('#hubFeatSynopsis');
    const featCard = $('#hubFeatCard');

    if (rankPill) rankPill.textContent = `#${activeIdx + 1} EN ${shortName}`;
    if (genrePill) genrePill.textContent = (activeGame.o || activeGame.g || 'CLÁSICO').toUpperCase();
    if (featTitle) featTitle.textContent = activeGame.t || '';
    if (featSub) featSub.textContent = [activeGame.y, activeGame.d].filter(Boolean).join(' · ');
    if (featSyn) featSyn.textContent = activeGame.s || '';
    if (featCard) {
      featCard.onclick = () => triggerFeaturedGameLaunch(activeGame);
    }
  }

  function resetTopFeatAutoTimer() {
    if (topFeatTimer) clearInterval(topFeatTimer);
    if (!state.topFeatGames || state.topFeatGames.length <= 1) return;
    topFeatTimer = setInterval(() => {
      if (!state.authenticated || state.activeView !== 'console') return;
      if (isAnyOverlayOpen()) return;
      state.topFeatIdx = (state.topFeatIdx + 1) % state.topFeatGames.length;
      renderTopFeatured();
    }, 7000);
  }

  function triggerFeaturedGameLaunch(topGame) {
    if (!topGame) return;
    const match = (topGame.id && state.games.find((g) => g.id === topGame.id))
      || findSupabaseGameMatch(topGame.t, getSeriesConfig(state.currentConsoleKey) ? null : state.currentConsoleKey);
    if (match && match.webPlayable) {
      openLaunchOverlay(match);
    } else if (match) {
      openApkNotice(match.system, match.title);
    } else {
      const seriesCfg = getSeriesConfig(state.currentConsoleKey);
      const meta = state.consolesByKey.get(state.currentConsoleKey);
      openApkNotice(seriesCfg?.name || meta?.n || state.currentConsoleKey || 'Consola', topGame.t);
    }
  }

  const coverPreloadCache = new Map(); // url -> 'ok' | 'err'
  let hubImgQueueToken = 0;

  function preloadCoverUrl(url) {
    if (!url) return Promise.resolve('err');
    const cached = coverPreloadCache.get(url);
    if (cached) return Promise.resolve(cached);
    return new Promise((resolve) => {
      const img = new Image();
      img.decoding = 'async';
      img.onload = () => {
        coverPreloadCache.set(url, 'ok');
        resolve('ok');
      };
      img.onerror = () => {
        coverPreloadCache.set(url, 'err');
        resolve('err');
      };
      img.src = url;
    });
  }

  async function runOrderedCoverQueue(consoleKey, fullList, token) {
    // 1) Wait for TOP BIBLIOTECA & TOP hero images to get first priority on network
    const priorityImgs = [
      $('#hubConsoleIcon'),
      $('#hubCharImg'),
      $('#hubFeatShot'),
      ...$$('#hubTopListRows img'),
      ...$$('#hubTopLibGrid img')
    ].filter((el) => el && el.getAttribute('src') && !el.complete);

    if (priorityImgs.length > 0) {
      await Promise.race([
        Promise.all(priorityImgs.map((el) => new Promise((res) => {
          el.addEventListener('load', res, { once: true });
          el.addEventListener('error', res, { once: true });
        }))),
        new Promise((res) => setTimeout(res, 220))
      ]);
    }
    if (token !== hubImgQueueToken || !state.authenticated || state.activeView !== 'console' || state.currentConsoleKey !== consoleKey) {
      return;
    }

    // Also silently warm TOP 4 shots in order so switching featured games feels instant
    for (const tg of (state.topFeatGames || [])) {
      if (token !== hubImgQueueToken) return;
      const u = resolveAssetUrl(tg.h_asset || tg.h || tg.i_asset || tg.i || '');
      if (u && !coverPreloadCache.has(u)) preloadCoverUrl(u);
    }

    // 2) Sequentially load rendered grid cards in strict top-to-bottom DOM order (3 concurrent workers)
    const pendingImgs = $$('#hubGamesGrid img[data-cover-src]');
    let nextIdx = 0;
    const workerCount = 3;

    async function hydrateWorker() {
      while (nextIdx < pendingImgs.length) {
        if (token !== hubImgQueueToken || !state.authenticated || state.activeView !== 'console') return;
        const imgEl = pendingImgs[nextIdx++];
        if (!imgEl || !imgEl.isConnected) continue;
        const url = imgEl.getAttribute('data-cover-src');
        if (!url) continue;
        const status = await preloadCoverUrl(url);
        if (token !== hubImgQueueToken || !imgEl.isConnected) return;
        if (status === 'ok') {
          imgEl.src = url;
          imgEl.classList.add('loaded');
          imgEl.removeAttribute('data-cover-src');
        } else {
          imgEl.remove();
        }
      }
    }

    await Promise.all(Array.from({ length: workerCount }, () => hydrateWorker()));
    if (token !== hubImgQueueToken || !state.authenticated || state.activeView !== 'console' || state.currentConsoleKey !== consoleKey) {
      return;
    }

    // 3) Background-warm upcoming covers below the current page limit in strict order
    const upcomingUrls = fullList
      .slice(state.visibleLimit, state.visibleLimit + 96)
      .map((g) => g.coverUrl)
      .filter((u) => u && !coverPreloadCache.has(u));

    let upIdx = 0;
    async function warmupWorker() {
      while (upIdx < upcomingUrls.length) {
        if (token !== hubImgQueueToken || !state.authenticated || state.activeView !== 'console') return;
        const url = upcomingUrls[upIdx++];
        await preloadCoverUrl(url);
      }
    }

    await Promise.all([warmupWorker(), warmupWorker()]);
  }

  function renderTopLibrary(consoleKey) {
    const sec = $('#hubTopLibSection');
    const grid = $('#hubTopLibGrid');
    if (!sec || !grid) return;

    const games = state.topFeatGames;
    if (!games || games.length === 0) {
      sec.classList.add('hidden');
      return;
    }
    sec.classList.remove('hidden');

    const isNes = consoleKey === 'nes';
    const isArcade = consoleKey === 'arcade';
    const isSeries = Boolean(getSeriesConfig(consoleKey));
    grid.innerHTML = games.slice(0, 4).map((tg, idx) => {
      const cov = resolveAssetUrl(tg.i_asset || tg.i || '');
      const match = (tg.id && state.games.find((g) => g.id === tg.id)) || findSupabaseGameMatch(tg.t, isSeries ? null : consoleKey);
      const isWeb = Boolean(match && match.webPlayable);
      const cachedOk = cov && coverPreloadCache.get(cov) === 'ok';
      const sysBadge = isSeries && tg.o ? `<div class="poster-badge"><small>CONSOLA</small><b>${escapeHtml(formatSystemShort(tg.o))}</b></div>` : '';
      return `
        <div class="cp-lib-item ${isNes ? 'nes-tall' : ''}">
          <div class="cp-lib-num">${idx + 1}</div>
          <button type="button" class="poster-card ${isNes ? 'nes-tall' : ''}" data-f data-lib-idx="${idx}">
            <div class="poster-fallback">${escapeHtml(tg.t)}</div>
            ${cov ? `<img src="${escapeHtml(cov)}" alt="${escapeHtml(tg.t)}" fetchpriority="high" decoding="async" class="${cachedOk ? 'loaded' : ''}" onload="this.classList.add('loaded')" onerror="this.remove()">` : ''}
            <div class="poster-scrim"></div>
            <span class="poster-mode-pill ${isWeb ? 'web' : ''}">${isWeb ? '▶ DEMO' : '⭐ PREMIUM'}</span>
            ${isArcade && tg.o ? `<div class="poster-badge"><small>TOP</small><b>${escapeHtml(tg.o)}</b></div>` : sysBadge}
            <div class="poster-title">${escapeHtml(tg.t)}</div>
          </button>
        </div>
      `;
    }).join('');

    grid.querySelectorAll('.poster-card').forEach((card) => {
      card.onclick = () => triggerFeaturedGameLaunch(games[Number(card.dataset.libIdx)]);
    });
  }

  function renderConsoleGamesGrid(consoleKey) {
    const grid = $('#hubGamesGrid');
    const countEl = $('#hubGamesCount');
    if (!grid || !countEl) return;

    const token = ++hubImgQueueToken;

    const isSeries = Boolean(getSeriesConfig(consoleKey));
    const allConsoleGames = getGamesForHub(consoleKey);
    const q = state.consoleSearchQuery.trim().toLowerCase();
    let list = allConsoleGames;

    if (state.consoleFilterMode === 'playable') {
      list = list.filter((g) => g.webPlayable);
    }
    if (q) {
      list = list.filter((g) =>
        g.title.toLowerCase().includes(q) ||
        g.genre.toLowerCase().includes(q) ||
        g.year.toLowerCase().includes(q) ||
        g.system.toLowerCase().includes(q)
      );
    }

    countEl.textContent = `${list.length} ${list.length === 1 ? 'juego' : 'juegos'} disponibles`;

    if (list.length === 0) {
      grid.innerHTML = `
        <div class="empty-box">
          ${state.supabaseConnected === false
            ? 'No se pudo conectar con el catálogo. Pulsa el contador superior en Home para reintentar.'
            : (state.supabaseConnected === null
                ? 'Cargando catálogo de juegos…'
                : 'No hay juegos que coincidan con el filtro actual en esta colección.')}
        </div>
      `;
      return;
    }

    const isNes = consoleKey === 'nes';
    const shown = list.slice(0, state.visibleLimit);
    const remaining = list.length - shown.length;

    grid.innerHTML = shown.map((g, idx) => {
      const cov = g.coverUrl;
      const cacheStatus = cov ? coverPreloadCache.get(cov) : 'err';
      let imgTag = '';
      if (cov && cacheStatus === 'ok') {
        imgTag = `<img src="${escapeHtml(cov)}" alt="${escapeHtml(g.title)}" decoding="async" class="loaded" onerror="this.remove()">`;
      } else if (cov && cacheStatus !== 'err') {
        imgTag = `<img data-cover-src="${escapeHtml(cov)}" alt="${escapeHtml(g.title)}" decoding="async">`;
      }
      const badgeHtml = isSeries
        ? `<div class="poster-badge"><small>CONSOLA</small><b>${escapeHtml(formatSystemShort(g.system))}</b></div>`
        : (g.year ? `<div class="poster-badge"><small>AÑO</small><b>${escapeHtml(g.year)}</b></div>` : '');
      return `
        <button type="button" class="poster-card ${isNes ? 'nes-tall' : ''}" data-f data-game-id="${escapeHtml(g.id)}" data-game-idx="${idx}">
          <div class="poster-fallback">${escapeHtml(g.title)}</div>
          ${imgTag}
          <div class="poster-scrim"></div>
          <span class="poster-mode-pill ${g.webPlayable ? 'web' : ''}">${g.webPlayable ? '▶ DEMO' : '⭐ PREMIUM'}</span>
          ${badgeHtml}
          <div class="poster-title">${escapeHtml(g.title)}</div>
        </button>
      `;
    }).join('') + (remaining > 0
      ? `<div class="load-more-wrap"><button type="button" class="tv-btn-accent load-more-btn" data-f>Mostrar más juegos (${remaining} restantes)</button></div>`
      : '');

    grid.querySelectorAll('.poster-card').forEach((card) => {
      card.onclick = () => {
        const g = shown.find((item) => item.id === card.dataset.gameId) || shown[Number(card.dataset.gameIdx)];
        if (!g) return;
        if (g.webPlayable) {
          openLaunchOverlay(g);
        } else {
          openApkNotice(g.system, g.title);
        }
      };
    });

    const moreBtn = grid.querySelector('.load-more-btn');
    if (moreBtn) {
      moreBtn.onclick = () => {
        state.visibleLimit += 24;
        renderConsoleGamesGrid(consoleKey);
      };
    }

    runOrderedCoverQueue(consoleKey, list, token);
  }

  function openConsoleHub(consoleKey) {
    if (!state.authenticated) return;
    state.currentConsoleKey = consoleKey;
    state.visibleLimit = 24;
    state.consoleFilterMode = 'all';
    state.consoleSearchQuery = '';
    state.topFeatIdx = 0;

    const searchInp = $('#consoleSearchInput');
    if (searchInp) searchInp.value = '';
    $$('[data-console-filter]').forEach((chip) => {
      chip.classList.toggle('active', chip.dataset.consoleFilter === 'all');
    });

    const seriesCfg = getSeriesConfig(consoleKey);
    const meta = state.consolesByKey.get(consoleKey);
    const carouselMatch = CAROUSEL_CONSOLES.find((c) => c.consoleKey === consoleKey);
    const displayName = seriesCfg?.name || meta?.n || carouselMatch?.label || consoleKey.toUpperCase();
    const iconSrc = consoleIconUrl(meta?.ik || carouselMatch?.iconKey);

    applyConsoleColors(consoleKey);
    showView('console');

    const loader = $('#consoleLoader');
    const loaderFill = $('#loaderBarFill');
    const loaderIcon = $('#loaderIcon');
    const loaderTitle = $('#loaderTitle');
    if (loaderTimer) clearTimeout(loaderTimer);
    if (loader && loaderFill) {
      if (loaderIcon) loaderIcon.src = iconSrc;
      if (loaderTitle) loaderTitle.textContent = displayName;
      loaderFill.style.width = '10%';
      loader.classList.remove('hidden');
      requestAnimationFrame(() => {
        loaderFill.style.width = '100%';
      });
      loaderTimer = setTimeout(() => {
        loader.classList.add('hidden');
        focusInitialElement();
      }, 460);
    }

    const scrollEl = $('#consoleScroll');
    if (scrollEl) scrollEl.scrollTop = 0;

    const isWeb = !seriesCfg && Boolean(BROWSER_CORES[consoleKey]);
    $('#hubWatermark').textContent = seriesCfg?.watermark || meta?.wm || displayName.toUpperCase();
    $('#hubConsoleIcon').src = iconSrc;
    $('#hubTitle').textContent = displayName;
    $('#hubTagline').textContent = seriesCfg?.tagline || meta?.tg || 'Catálogo conectado en tiempo real.';
    $('#hubTopListHeading').textContent = `TOP 4 · ${seriesCfg?.shortName || meta?.sh || displayName.toUpperCase()}`;
    $('#hubLibSub').textContent = displayName;

    const makerChip = $('#hubMakerChip');
    if (makerChip) {
      if (seriesCfg) {
        makerChip.classList.remove('hidden');
        makerChip.textContent = seriesCfg.makerChip;
      } else if (meta?.hm === 1 || (!meta?.mk && !meta?.y)) {
        makerChip.classList.add('hidden');
      } else {
        makerChip.classList.remove('hidden');
        makerChip.textContent = [meta.mk, meta.y].filter(Boolean).join(' · ').toUpperCase();
      }
    }

    const modeChip = $('#hubPlayModeChip');
    if (modeChip) {
      if (seriesCfg) {
        modeChip.className = 'cp-mode-chip series';
        modeChip.textContent = '🎬 SERIE · MULTI-EMULADOR';
      } else {
        modeChip.className = `cp-mode-chip ${isWeb ? 'web' : 'apk'}`;
        modeChip.textContent = isWeb ? '▶ MODO DEMO' : '⭐ REQUIERE PASE PREMIUM';
      }
    }

    const charImg = $('#hubCharImg');
    const charSrc = seriesCfg ? seriesCfg.charAsset : resolveAssetUrl(meta?.c_asset || meta?.c || '');
    if (charImg) {
      charImg.classList.toggle('arcade-hero', consoleKey === 'arcade');
      if (charSrc) {
        charImg.src = charSrc;
        charImg.style.display = 'block';
      } else {
        charImg.style.display = 'none';
      }
    }

    // Prepare TOP 4 items
    const metaTop = seriesCfg ? [] : (Array.isArray(meta?.G) ? meta.G : []);
    if (metaTop.length > 0) {
      state.topFeatGames = metaTop.slice(0, 4);
    } else {
      const supTop = getGamesForHub(consoleKey).slice(0, 4);
      state.topFeatGames = supTop.map((g) => ({
        id: g.id,
        t: g.title,
        y: g.year,
        d: g.developer,
        g: g.genre,
        s: g.description,
        i: g.coverUrl,
        h: g.coverUrl,
        o: seriesCfg ? formatSystemShort(g.system) : (g.webPlayable ? 'DEMO' : '')
      }));
    }

    renderTopFeatured();
    resetTopFeatAutoTimer();
    renderTopLibrary(consoleKey);
    renderConsoleGamesGrid(consoleKey);
    renderConsoleRail(consoleKey);
  }

  // ==================== MODALS & DRAWER ====================
  function openModal(id) {
    $(`#${id}`)?.classList.remove('hidden');
    focusInitialElement();
  }

  function closeModal(id) {
    $(`#${id}`)?.classList.add('hidden');
    focusInitialElement();
  }

  function openDrawer() {
    $('#drawerBackdrop')?.classList.remove('hidden');
    $('#settingsDrawer')?.classList.remove('hidden');
    focusInitialElement();
  }

  function closeDrawer() {
    $('#drawerBackdrop')?.classList.add('hidden');
    $('#settingsDrawer')?.classList.add('hidden');
    focusInitialElement();
  }

  function closeAllModalsAndDrawers() {
    $('#drawerBackdrop')?.classList.add('hidden');
    $('#settingsDrawer')?.classList.add('hidden');
    ['accountModal', 'infoModal', 'padsModal', 'apkModal', 'launchOverlay'].forEach((id) => {
      $(`#${id}`)?.classList.add('hidden');
    });
  }

  function isAnyOverlayOpen() {
    const ids = ['launchOverlay', 'apkModal', 'padsModal', 'infoModal', 'accountModal', 'settingsDrawer'];
    return ids.some((id) => {
      const el = $(`#${id}`);
      return el && !el.classList.contains('hidden');
    });
  }

  function openInfoModal(iconSrc, title, body) {
    const ico = $('#infoModalIcon');
    const ttl = $('#infoModalTitle');
    const bd = $('#infoModalBody');
    if (ico) ico.src = iconSrc;
    if (ttl) ttl.textContent = title;
    if (bd) bd.innerHTML = escapeHtml(body).replace(/\n/g, '<br>');
    openModal('infoModal');
  }

  function openApkNotice(systemName, gameTitle) {
    const textEl = $('#apkModalText');
    if (textEl) {
      textEl.innerHTML = `Para jugar a <strong>${escapeHtml(gameTitle || systemName)}</strong> (${escapeHtml(systemName)}) y acceder a estos emuladores y juegos necesitas la <strong>versión Premium de Insert Coins</strong>.<br><br>¡Consigue tu pase Premium para desbloquear todo el catálogo!`;
    }
    openModal('apkModal');
  }

  // ==================== LAUNCH OVERLAY & ROM RESOLVER ====================
  async function probeRomUrl(url, headers) {
    const opts = { method: 'HEAD' };
    if (headers) opts.headers = headers;
    if (typeof AbortSignal !== 'undefined' && typeof AbortSignal.timeout === 'function') {
      opts.signal = AbortSignal.timeout(7000);
    }
    const resp = await fetch(url, opts);
    if (!resp.ok) {
      if (resp.status === 413) {
        throw new Error('La ROM supera el límite de descarga permitido por el servidor.');
      }
      let msg = `HTTP ${resp.status}`;
      try {
        const j = await resp.json();
        if (j && j.error) msg = j.error;
      } catch (_e) {}
      throw new Error(msg);
    }
    const ct = (resp.headers.get('content-type') || '').toLowerCase();
    if (ct.includes('text/html') || ct.includes('application/json')) {
      throw new Error('La URL devolvió HTML/JSON en lugar de una ROM binaria.');
    }
    return url;
  }

  async function resolvePlayableRomUrl(game) {
    const candidates = game.romCandidates && game.romCandidates.length ? game.romCandidates : [game.romUrl];
    const sysKey = encodeURIComponent(game.consoleKey || 'nes');
    let lastError = 'No se encontró ninguna URL de ROM válida.';

    for (const candidate of candidates) {
      if (!candidate) continue;
      const is7z = /\.7z($|\?)/i.test(candidate);
      const isZip = /\.zip($|\?)/i.test(candidate);
      const isClassicGameZone = /classicgamezone\.com/i.test(candidate);
      const proxyUrl = `/api/rom?url=${encodeURIComponent(candidate)}&system=${sysKey}`;
      let triedProxy = false;

      if (isZip || is7z || isClassicGameZone) {
        triedProxy = true;
        try {
          return await probeRomUrl(proxyUrl);
        } catch (proxyErr) {
          if (is7z) {
            lastError = proxyErr?.message || 'La ROM está comprimida en .7z. Súbela en .zip o sin comprimir.';
            continue;
          }
          lastError = proxyErr?.message || lastError;
        }
      }

      try {
        const isPublicSupabase = candidate.includes('/storage/v1/object/public/');
        const headers = (!isPublicSupabase && candidate.includes('supabase.co'))
          ? { apikey: SUPABASE_KEY, Authorization: `Bearer ${SUPABASE_KEY}` }
          : undefined;
        return await probeRomUrl(candidate, headers);
      } catch (directErr) {
        if (!/supera el límite/i.test(lastError)) {
          lastError = directErr?.message || 'Bloqueo CORS';
        }
      }

      if (!triedProxy) {
        try {
          return await probeRomUrl(proxyUrl);
        } catch (proxyErr) {
          lastError = `Error al verificar ROM (${proxyErr?.message || lastError})`;
        }
      }
    }

    throw new Error(lastError);
  }

  function releasePortalMemory() {
    if (rtReconnectTimer) { clearTimeout(rtReconnectTimer); rtReconnectTimer = null; }
    if (rtHbTimer) { clearInterval(rtHbTimer); rtHbTimer = null; }
    if (padPruneTimer) { clearInterval(padPruneTimer); padPruneTimer = null; }
    if (rtWs) { try { rtWs.close(); } catch (_e) {} rtWs = null; }
    stopAutoTimers();
    rtConnected = false;
    state.games = [];
    state.dashboardData = null;
    state.consolesByKey.clear();
    state.players.clear();
    state.selectedGame = null;
    state.topFeatGames = [];
    ['#hubGamesGrid', '#hubTopLibGrid', '#hubTopListRows', '#consoleCarousel', '#consoleRail', '#universeGrid', '#qrSvgWrap', '#recentGamesList', '#retosList'].forEach((sel) => {
      const el = $(sel);
      if (el) el.innerHTML = '';
    });
    ['#lcCoverImg', '#heroAvatarImg', '#hubCharImg', '#hubFeatShot', '#hubFeatBlur'].forEach((sel) => {
      const img = $(sel);
      if (img) img.removeAttribute('src');
    });
  }

  function stopAutoTimers() {
    hubImgQueueToken++;
    if (retosAutoTimer) { clearInterval(retosAutoTimer); retosAutoTimer = null; }
    if (topFeatTimer) { clearInterval(topFeatTimer); topFeatTimer = null; }
    if (loaderTimer) { clearTimeout(loaderTimer); loaderTimer = null; }
    if (clockTimer) { clearInterval(clockTimer); clockTimer = null; }
    if (padPruneTimer) { clearInterval(padPruneTimer); padPruneTimer = null; }
    if (countAnimRaf) { cancelAnimationFrame(countAnimRaf); countAnimRaf = null; }
    if (typeof stopPadNavRepeat === 'function') stopPadNavRepeat();
  }

  async function openLaunchOverlay(game, opts) {
    if (!state.authenticated || !game) return;
    if (!game.webPlayable) {
      openApkNotice(game.system, game.title);
      return;
    }

    const isSabotage = Boolean(opts && opts.sabotage);
    launchCancelled = false;
    state.selectedGame = game;
    state.selectedGameSabotage = isSabotage;
    state.padSys = game.padSys || 'snes';
    broadcastPadSkin(state.padSys);

    const overlay = $('#launchOverlay');
    const coverImg = $('#lcCoverImg');
    const coverFallback = $('#lcCoverFallback');
    const emuIcon = $('#lcEmuIcon');
    const emuName = $('#lcEmuName');
    const titleEl = $('#lcGameTitle');
    const barWrap = $('#lcBarWrap');
    const barFill = $('#lcBarFill');
    const statusText = $('#lcStatusText');
    const errBox = $('#lcErrorBox');

    if (coverFallback) coverFallback.textContent = game.title || '';
    if (coverImg) {
      if (game.coverUrl) {
        coverImg.src = game.coverUrl;
        coverImg.style.display = 'block';
      } else {
        coverImg.style.display = 'none';
      }
    }
    const carouselEntry = CAROUSEL_CONSOLES.find((c) => c.consoleKey === game.consoleKey);
    if (emuIcon) emuIcon.src = consoleIconUrl(carouselEntry?.iconKey || game.consoleKey);
    if (emuName) emuName.textContent = (game.system || 'RETRO').toUpperCase();
    if (titleEl) titleEl.textContent = game.title || '';

    errBox?.classList.add('hidden');
    barWrap?.classList.remove('hidden');
    if (barFill) barFill.style.width = '22%';
    if (statusText) statusText.textContent = 'Verificando ROM y preparando emulador…';

    overlay?.classList.remove('hidden');
    focusInitialElement();

    recordPlayedGame(game);

    try {
      const romUrl = await resolvePlayableRomUrl(game);
      if (launchCancelled) return;

      if (barFill) barFill.style.width = '78%';
      if (statusText) statusText.textContent = 'Liberando memoria Smart TV y lanzando…';

      let roomCode = state.roomCode;
      if (!roomCode) {
        try { roomCode = localStorage.getItem('ic_room_code') || sessionStorage.getItem('ic_room_code') || ''; } catch (_e) {}
      }
      if (!roomCode) roomCode = generateRoomCode();
      state.roomCode = roomCode;
      const cfg = {
        title: game.title,
        core: game.ejsCore || 'fceumm',
        consoleKey: game.consoleKey || 'nes',
        romUrl,
        padSys: game.padSys || 'snes',
        roomCode,
        sabotage: isSabotage
      };

      try {
        localStorage.setItem('ic_room_code', roomCode);
        sessionStorage.setItem('ic_room_code', roomCode);
        sessionStorage.setItem('ic_play_cfg', JSON.stringify(cfg));
        sessionStorage.setItem('ic_tv_auth', UNIQUE_PIN);
        sessionStorage.setItem('ic_from_play', '1');
      } catch (_e) {}

      if (barFill) barFill.style.width = '100%';

      setTimeout(() => {
        if (launchCancelled) return;
        const qs = new URLSearchParams({
          room: cfg.roomCode,
          core: cfg.core,
          ck: cfg.consoleKey,
          sys: cfg.padSys,
          title: cfg.title,
          rom: cfg.romUrl
        });
        if (cfg.sabotage) qs.set('sabotage', '1');
        releasePortalMemory();
        window.location.href = `/play?${qs.toString()}`;
      }, 280);
    } catch (err) {
      if (launchCancelled) return;
      barWrap?.classList.add('hidden');
      errBox?.classList.remove('hidden');
      const errTxt = $('#lcErrorText');
      if (errTxt) errTxt.textContent = err?.message || 'No se pudo cargar la ROM.';
      focusInitialElement();
    }
  }

  function closeLaunchOverlay() {
    launchCancelled = true;
    $('#launchOverlay')?.classList.add('hidden');
    focusInitialElement();
  }

  // ==================== SUPABASE REALTIME GAMEPADS ====================
  let rtWs = null;
  let rtConnected = false;
  let rtRef = 1;
  let rtHbTimer = null;
  let rtReconnectTimer = null;
  let padPruneTimer = null;

  function generateRoomCode() {
    const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
    let out = '';
    for (let i = 0; i < 4; i++) out += chars[Math.floor(Math.random() * chars.length)];
    return out;
  }

  function getPadUrl() {
    return `${location.origin}/pad?room=${encodeURIComponent(state.roomCode)}&sys=${encodeURIComponent(state.padSys)}`;
  }

  function updatePadsModalUI() {
    const roomEl = $('#roomCodeLabel');
    const qrWrap = $('#qrSvgWrap');
    if (roomEl) roomEl.textContent = state.roomCode || '----';
    const url = getPadUrl();
    if (qrWrap && window.InsertCoinsQR) {
      qrWrap.innerHTML = window.InsertCoinsQR.renderSvg(url, { margin: 2 });
    }

    const activePlayers = [...state.players.values()];
    const navDot = $('#padsGreenDot');
    if (navDot) navDot.classList.toggle('hidden', activePlayers.length === 0);

    const statusEl = $('#padConnStatus');
    const textEl = $('#padConnText');
    if (statusEl && textEl) {
      const connected = activePlayers.length > 0;
      statusEl.classList.toggle('connected', connected);
      if (connected) {
        textEl.textContent = activePlayers.length === 1
          ? 'Mando conectado'
          : `${activePlayers.length} mandos conectados`;
      } else {
        textEl.textContent = rtConnected ? 'Esperando conexión…' : 'Sincronizando sala…';
      }
    }
  }

  function sendPadBroadcast(payload) {
    if (!rtWs || rtWs.readyState !== 1 || !rtConnected || !state.roomCode) return;
    rtWs.send(JSON.stringify({
      topic: `realtime:pad:${state.roomCode}`,
      event: 'broadcast',
      payload: { type: 'broadcast', event: 'pad_event', payload },
      ref: String(rtRef++)
    }));
  }

  function broadcastPadSkin(sys) {
    state.padSys = sys;
    for (const p of state.players.values()) {
      if (!p.manual) {
        sendPadBroadcast({ t: 'skin', cid: p.cid, sys });
      }
    }
    if (!$('#padsModal')?.classList.contains('hidden')) {
      updatePadsModalUI();
    }
  }

  function nextFreePlayer() {
    const used = new Set([...state.players.values()].map((p) => p.player));
    for (let i = 1; i <= 4; i++) {
      if (!used.has(i)) return i;
    }
    return 0;
  }

  // ==================== MOBILE QR GAMEPAD MENU CONTROL ====================
  const PAD_DIR_MAP = {
    UP: 'ArrowUp',
    DOWN: 'ArrowDown',
    LEFT: 'ArrowLeft',
    RIGHT: 'ArrowRight'
  };
  const PAD_CONFIRM_BTNS = new Set(['A', 'CROSS', 'START']);
  const PAD_BACK_BTNS = new Set(['B', 'CIRCLE', 'SELECT']);
  const PAD_PREV_SECTION_BTNS = new Set(['L', 'L1']);
  const PAD_NEXT_SECTION_BTNS = new Set(['R', 'R1']);

  const padNavHeldByCid = new Map();
  const padAxisDirByCid = new Map();
  let padNavInitialTimer = null;
  let padNavRepeatTimer = null;
  let padNavActiveDir = null;

  function stopPadNavRepeat() {
    if (padNavInitialTimer) { clearTimeout(padNavInitialTimer); padNavInitialTimer = null; }
    if (padNavRepeatTimer) { clearInterval(padNavRepeatTimer); padNavRepeatTimer = null; }
    padNavActiveDir = null;
  }

  function updatePadNavRepeat(dir) {
    if (!dir) {
      stopPadNavRepeat();
      return;
    }
    if (padNavActiveDir === dir) return;
    stopPadNavRepeat();
    padNavActiveDir = dir;
    moveFocus(dir);
    padNavInitialTimer = setTimeout(() => {
      padNavInitialTimer = null;
      if (padNavActiveDir !== dir) return;
      padNavRepeatTimer = setInterval(() => {
        if (padNavActiveDir === dir) {
          moveFocus(dir);
        } else {
          stopPadNavRepeat();
        }
      }, 105);
    }, 235);
  }

  function recomputePadNavDirection() {
    let chosenDir = null;
    for (const dir of padNavHeldByCid.values()) {
      if (dir) { chosenDir = dir; break; }
    }
    if (!chosenDir) {
      for (const dir of padAxisDirByCid.values()) {
        if (dir) { chosenDir = dir; break; }
      }
    }
    updatePadNavRepeat(chosenDir);
  }

  function handlePadShoulderJump(isNext) {
    document.body.classList.add('gamepad-mode');
    const scope = getActiveScope();
    if (scope.id === 'pinStep') {
      handlePinKey(isNext ? 'clear' : 'back');
      return;
    }
    if (scope.id === 'homeView') {
      const tiles = $$('#consoleCarousel .console-tile').filter(isVisible);
      if (!tiles.length) return;
      const curIdx = tiles.indexOf(state.focusedEl);
      let nextIdx;
      if (curIdx === -1) {
        nextIdx = isNext ? Math.min(3, tiles.length - 1) : 0;
      } else {
        nextIdx = Math.max(0, Math.min(tiles.length - 1, curIdx + (isNext ? 3 : -3)));
      }
      setFocused(tiles[nextIdx]);
      return;
    }
    if (scope.id === 'consoleView') {
      const inRail = Boolean(state.focusedEl && state.focusedEl.closest('#consoleRail'));
      if (isNext && !inRail) {
        if (state.focusedEl && !state.focusedEl.closest('#consoleRail')) {
          state.lastConsoleMainFocus = state.focusedEl;
        }
        const railBtns = $$('#consoleRail .rail-btn').filter(isVisible);
        const activeRail = railBtns.find((b) => b.classList.contains('active')) || railBtns[0];
        if (activeRail) setFocused(activeRail);
      } else if (!isNext && inRail) {
        const backTarget = (state.lastConsoleMainFocus && isVisible(state.lastConsoleMainFocus))
          ? state.lastConsoleMainFocus
          : ($('#hubFeatCard') || getFocusableInScope(scope)[0]);
        if (backTarget) setFocused(backTarget);
      } else {
        // Jump top <-> games grid
        const inGames = Boolean(state.focusedEl && state.focusedEl.closest('#hubGamesGrid'));
        if (isNext && !inGames) {
          const firstGame = $('#hubGamesGrid .poster-card');
          if (firstGame && isVisible(firstGame)) setFocused(firstGame);
        } else if (!isNext && inGames) {
          const topTarget = $('#hubFeatCard') || $('#hubTopListRows .cp-top-row');
          if (topTarget && isVisible(topTarget)) setFocused(topTarget);
        }
      }
    }
  }

  function handlePadEvent(m) {
    if (!m || !m.t) return;
    const cid = m.cid || '__pad__';

    if (m.cid && state.players.has(m.cid)) {
      state.players.get(m.cid).lastSeen = Date.now();
    }

    if ((m.t === 'join' || (m.t === 'ping' && !state.players.has(cid))) && m.cid) {
      const existing = state.players.get(m.cid);
      const player = existing ? existing.player : nextFreePlayer();
      if (!player) {
        sendPadBroadcast({ t: 'bye', cid: m.cid, reason: 'Sala completa (máx 4 mandos)' });
        return;
      }
      state.players.set(m.cid, {
        cid: m.cid,
        player,
        sys: m.sys || state.padSys,
        manual: Boolean(m.manual),
        lastSeen: Date.now()
      });
      sendPadBroadcast({ t: 'hello', cid: m.cid, player, sys: state.padSys, cam: false });
      updatePadsModalUI();
      return;
    }

    if (m.t === 'ping' && m.cid && state.players.has(m.cid)) {
      return;
    }

    if (m.t === 'leave' && m.cid) {
      state.players.delete(m.cid);
      padNavHeldByCid.delete(m.cid);
      padAxisDirByCid.delete(m.cid);
      recomputePadNavDirection();
      updatePadsModalUI();
      return;
    }

    if (m.t === 'menu') {
      stopPadNavRepeat();
      if (state.authenticated) {
        closeAllModalsAndDrawers();
        state.currentConsoleKey = null;
        showView('home');
      }
      return;
    }

    if (m.t === 'axis' && m.s === 'L') {
      const ax = Number(m.x || 0);
      const ay = Number(m.y || 0);
      const prevDir = padAxisDirByCid.get(cid) || null;
      const enterTh = 0.52;
      const exitTh = 0.34;
      let nextDir = null;
      if (Math.abs(ax) >= Math.abs(ay)) {
        if (ax <= -enterTh || (prevDir === 'ArrowLeft' && ax <= -exitTh)) nextDir = 'ArrowLeft';
        else if (ax >= enterTh || (prevDir === 'ArrowRight' && ax >= exitTh)) nextDir = 'ArrowRight';
      } else {
        if (ay <= -enterTh || (prevDir === 'ArrowUp' && ay <= -exitTh)) nextDir = 'ArrowUp';
        else if (ay >= enterTh || (prevDir === 'ArrowDown' && ay >= exitTh)) nextDir = 'ArrowDown';
      }
      if (nextDir !== prevDir) {
        if (nextDir) padAxisDirByCid.set(cid, nextDir);
        else padAxisDirByCid.delete(cid);
        recomputePadNavDirection();
      }
      return;
    }

    if (m.t === 'btn' && m.b) {
      const btn = String(m.b).toUpperCase();
      const isDown = Boolean(m.d);

      if (PAD_DIR_MAP[btn]) {
        const dir = PAD_DIR_MAP[btn];
        if (isDown) {
          padNavHeldByCid.set(cid, dir);
        } else if (padNavHeldByCid.get(cid) === dir) {
          padNavHeldByCid.delete(cid);
        }
        recomputePadNavDirection();
        return;
      }

      if (!isDown) return;

      if (PAD_CONFIRM_BTNS.has(btn)) {
        document.body.classList.add('gamepad-mode');
        const scope = getActiveScope();
        const candidates = getFocusableInScope(scope);
        if (state.focusedEl && candidates.includes(state.focusedEl)) {
          activateElement(state.focusedEl);
        } else {
          focusInitialElement();
        }
        return;
      }

      if (PAD_BACK_BTNS.has(btn)) {
        document.body.classList.add('gamepad-mode');
        const onPinGate = !$('#introScreen')?.classList.contains('hidden') && !$('#pinStep')?.classList.contains('hidden');
        if (onPinGate && !isAnyOverlayOpen()) {
          handlePinKey('back');
        } else {
          handleBackNavigation();
        }
        return;
      }

      if (PAD_NEXT_SECTION_BTNS.has(btn)) {
        handlePadShoulderJump(true);
        return;
      }

      if (PAD_PREV_SECTION_BTNS.has(btn)) {
        handlePadShoulderJump(false);
      }
    }
  }

  function connectRealtimeRoom(roomCode) {
    if (rtReconnectTimer) clearTimeout(rtReconnectTimer);
    if (rtHbTimer) clearInterval(rtHbTimer);
    if (padPruneTimer) clearInterval(padPruneTimer);
    if (rtWs) {
      try { rtWs.close(); } catch (_e) {}
      rtWs = null;
    }

    rtConnected = false;
    state.roomCode = roomCode;
    try {
      localStorage.setItem('ic_room_code', roomCode);
      sessionStorage.setItem('ic_room_code', roomCode);
    } catch (_e) {}
    state.players.clear();
    updatePadsModalUI();

    padPruneTimer = setInterval(() => {
      if (!state.players.size) return;
      const now = Date.now();
      let changed = false;
      for (const [cid, p] of state.players.entries()) {
        if (now - (p.lastSeen || 0) > 22000) {
          state.players.delete(cid);
          padNavHeldByCid.delete(cid);
          padAxisDirByCid.delete(cid);
          changed = true;
        }
      }
      if (changed) {
        recomputePadNavDirection();
        updatePadsModalUI();
      }
    }, 5000);

    const wsBase = SUPABASE_BASE_URL.replace(/^https:\/\//i, 'wss://');
    const url = `${wsBase}/realtime/v1/websocket?apikey=${encodeURIComponent(SUPABASE_KEY)}&vsn=1.0.0`;
    const sock = new WebSocket(url);
    rtWs = sock;
    const topic = `realtime:pad:${roomCode}`;

    sock.onopen = () => {
      if (rtWs !== sock) return;
      sock.send(JSON.stringify({
        topic,
        event: 'phx_join',
        payload: { config: { broadcast: { self: false, ack: false } } },
        ref: String(rtRef++)
      }));
      rtHbTimer = setInterval(() => {
        if (sock.readyState === 1) {
          sock.send(JSON.stringify({ topic: 'phoenix', event: 'heartbeat', payload: {}, ref: `hb_${rtRef++}` }));
        }
      }, 20000);
    };

    sock.onmessage = (e) => {
      if (rtWs !== sock) return;
      let msg;
      try { msg = JSON.parse(e.data); } catch (_err) { return; }
      if (msg.event === 'phx_reply' && msg.topic === topic && msg.payload?.status === 'ok') {
        rtConnected = true;
        sendPadBroadcast({ t: 'tv_ping' });
        updatePadsModalUI();
      } else if (msg.event === 'broadcast' && msg.payload?.event === 'pad_event') {
        handlePadEvent(msg.payload.payload);
      }
    };

    sock.onclose = () => {
      if (rtWs !== sock) return;
      rtConnected = false;
      if (rtHbTimer) clearInterval(rtHbTimer);
      updatePadsModalUI();
      rtReconnectTimer = setTimeout(() => {
        if (state.roomCode === roomCode && state.authenticated) {
          connectRealtimeRoom(roomCode);
        }
      }, 2500);
    };
  }

  function ensureRoomStarted() {
    if (!state.roomCode) {
      let savedRoom = '';
      try {
        savedRoom = localStorage.getItem('ic_room_code') || sessionStorage.getItem('ic_room_code') || '';
      } catch (_e) {}
      connectRealtimeRoom(savedRoom || generateRoomCode());
    }
  }

  // ==================== SMART TV D-PAD SPATIAL NAVIGATION ====================
  let allowSyntheticClick = false;
  const activeScrollRafs = new WeakMap();

  function activateElement(el) {
    if (!el) return;
    allowSyntheticClick = true;
    try {
      el.click();
    } finally {
      allowSyntheticClick = false;
    }
  }

  function smoothScrollAxis(container, axis, target, durationMs = 105) {
    if (!container) return;
    const prevId = activeScrollRafs.get(container);
    if (prevId) cancelAnimationFrame(prevId);

    const startVal = axis === 'x' ? container.scrollLeft : container.scrollTop;
    const delta = target - startVal;
    if (Math.abs(delta) < 2) {
      if (axis === 'x') container.scrollLeft = target;
      else container.scrollTop = target;
      activeScrollRafs.delete(container);
      return;
    }

    const startTime = performance.now();
    const tick = (now) => {
      const t = Math.min(1, (now - startTime) / durationMs);
      const eased = 1 - Math.pow(1 - t, 3);
      const val = startVal + delta * eased;
      if (axis === 'x') container.scrollLeft = val;
      else container.scrollTop = val;
      if (t < 1) {
        activeScrollRafs.set(container, requestAnimationFrame(tick));
      } else {
        activeScrollRafs.delete(container);
      }
    };
    activeScrollRafs.set(container, requestAnimationFrame(tick));
  }

  function scrollElementIntoViewSnappy(el) {
    if (!el) return;
    const hTrack = el.closest('.cons-track');
    if (hTrack) {
      const tr = hTrack.getBoundingClientRect();
      const er = el.getBoundingClientRect();
      const pad = Math.max(40, tr.width * 0.12);
      let nextLeft = hTrack.scrollLeft;
      if (er.left < tr.left + pad) {
        nextLeft -= (tr.left + pad - er.left);
      } else if (er.right > tr.right - pad) {
        nextLeft += (er.right - (tr.right - pad));
      } else {
        return;
      }
      nextLeft = Math.max(0, Math.min(hTrack.scrollWidth - hTrack.clientWidth, nextLeft));
      smoothScrollAxis(hTrack, 'x', nextLeft, 95);
      return;
    }

    const vScroll = el.closest('.cp-scroll, .ch-scroll, .cp-rail');
    if (vScroll) {
      const sr = vScroll.getBoundingClientRect();
      const er = el.getBoundingClientRect();
      const pad = vScroll.classList.contains('cp-rail') ? 24 : Math.max(44, sr.height * 0.08);
      let nextTop = vScroll.scrollTop;
      if (er.top < sr.top + pad) {
        nextTop -= (sr.top + pad - er.top);
      } else if (er.bottom > sr.bottom - pad) {
        nextTop += (er.bottom - (sr.bottom - pad));
      } else {
        return;
      }
      nextTop = Math.max(0, Math.min(vScroll.scrollHeight - vScroll.clientHeight, nextTop));
      smoothScrollAxis(vScroll, 'y', nextTop, 95);
    }
  }

  function isVisible(el) {
    if (!el || !el.isConnected) return false;
    const rect = el.getBoundingClientRect();
    return rect.width > 0 && rect.height > 0;
  }

  function getActiveScope() {
    const layerIds = [
      'launchOverlay',
      'apkModal',
      'padsModal',
      'infoModal',
      'accountModal',
      'settingsDrawer',
      'challengesView',
      'consoleView',
      'homeView',
      'universeStep',
      'pinStep'
    ];
    for (const id of layerIds) {
      const el = $(`#${id}`);
      if (el && !el.classList.contains('hidden')) return el;
    }
    return document.body;
  }

  function getFocusableInScope(scope = getActiveScope()) {
    return Array.from(scope.querySelectorAll('[data-f]')).filter(isVisible);
  }

  function setFocused(el, skipScroll = false) {
    if (state.focusedEl && state.focusedEl !== el) {
      state.focusedEl.classList.remove('is-focused');
    }
    state.focusedEl = el || null;
    if (el) {
      el.classList.add('is-focused');
      if (state.activeView === 'console' && el.closest('#consoleScroll')) {
        state.lastConsoleMainFocus = el;
      }
      if (!skipScroll) scrollElementIntoViewSnappy(el);
    }
  }

  function focusInitialElement() {
    requestAnimationFrame(() => {
      const scope = getActiveScope();
      const candidates = getFocusableInScope(scope);
      if (!candidates.length) {
        setFocused(null, true);
        return;
      }
      if (scope.id === 'homeView') {
        const preferred = candidates.find((c) => c.classList.contains('sg-row')) || $('#navHomeBtn') || candidates[0];
        setFocused(preferred, true);
      } else if (scope.id === 'consoleView') {
        const preferred = $('#hubFeatCard') || candidates[0];
        setFocused(preferred, true);
      } else if (scope.id === 'challengesView') {
        const preferred = $('#playSmb3ChallengeBtn') || candidates[0];
        setFocused(preferred, true);
      } else {
        setFocused(candidates[0], true);
      }
    });
  }

  function pickClosestByX(targetCx, list) {
    if (!list.length) return null;
    let best = list[0];
    let bestDist = Infinity;
    for (const el of list) {
      const r = el.getBoundingClientRect();
      const d = Math.abs((r.left + r.width / 2) - targetCx);
      if (d < bestDist) {
        bestDist = d;
        best = el;
      }
    }
    return best;
  }

  function moveInPinStep(cur, dir) {
    const row1 = $$('#pinStep .kp-row:nth-child(1) .kp-btn').filter(isVisible);
    const row2 = $$('#pinStep .kp-row:nth-child(2) .kp-btn').filter(isVisible);
    const actions = [$('#kpBackBtn'), $('#kpClearBtn')].filter(isVisible);
    const r1Idx = row1.indexOf(cur);
    const r2Idx = row2.indexOf(cur);
    const aIdx = actions.indexOf(cur);

    if (r1Idx !== -1) {
      if (dir === 'ArrowLeft' && r1Idx > 0) return row1[r1Idx - 1];
      if (dir === 'ArrowRight' && r1Idx < row1.length - 1) return row1[r1Idx + 1];
      if (dir === 'ArrowDown') return row2[Math.min(r1Idx, row2.length - 1)] || null;
      return null;
    }
    if (r2Idx !== -1) {
      if (dir === 'ArrowLeft' && r2Idx > 0) return row2[r2Idx - 1];
      if (dir === 'ArrowRight' && r2Idx < row2.length - 1) return row2[r2Idx + 1];
      if (dir === 'ArrowUp') return row1[Math.min(r2Idx, row1.length - 1)] || null;
      if (dir === 'ArrowDown') return actions[r2Idx >= 3 ? Math.min(1, actions.length - 1) : 0] || null;
      return null;
    }
    if (aIdx !== -1) {
      if (dir === 'ArrowLeft' && aIdx > 0) return actions[aIdx - 1];
      if (dir === 'ArrowRight' && aIdx < actions.length - 1) return actions[aIdx + 1];
      if (dir === 'ArrowUp') return row2[aIdx === 0 ? 1 : 3] || row2[0] || null;
      return null;
    }
    return row1[0] || null;
  }

  function moveInUniverseStep(cur, dir) {
    const cards = $$('#universeGrid .uni-card').filter(isVisible);
    const backBtn = $('#backToPinBtn');
    const cols = 6;
    const idx = cards.indexOf(cur);
    if (idx !== -1) {
      const col = idx % cols;
      if (dir === 'ArrowLeft' && col > 0) return cards[idx - 1];
      if (dir === 'ArrowRight' && col < cols - 1 && idx + 1 < cards.length) return cards[idx + 1];
      if (dir === 'ArrowUp' && idx - cols >= 0) return cards[idx - cols];
      if (dir === 'ArrowDown') {
        if (idx + cols < cards.length) return cards[idx + cols];
        return isVisible(backBtn) ? backBtn : null;
      }
      return null;
    }
    if (cur === backBtn && dir === 'ArrowUp') {
      return cards[8] || cards[cards.length - 1] || null;
    }
    return cards[0] || null;
  }

  function moveInHomeView(cur, dir) {
    const topItems = [
      $('#navHomeBtn'), $('#navAccountBtn'), $('#navMandosBtn'),
      $('#navPremiumBtn'), $('#navContactBtn'), $('#supabaseStatusBadge'), $('#cfgGearBtn')
    ].filter(isVisible);
    const leftItems = [...$$('#recentGamesList .sg-row'), $('#libraryBtn')].filter(isVisible);
    const heroAcc = $('#heroAccountBtn');
    const retosTabs = [$('#retosTabGlobal'), $('#retosTabAmigos')].filter(isVisible);
    const retosRows = $$('#retosList .rt-row').filter(isVisible);
    const retosFoots = [$('#retosBtn')].filter(isVisible);
    const tiles = $$('#consoleCarousel .console-tile').filter(isVisible);

    const rect = cur.getBoundingClientRect();
    const curCx = rect.left + rect.width / 2;

    const firstVisibleTile = () => {
      const track = $('#consoleCarousel');
      if (!track || !tiles.length) return tiles[0] || null;
      const tr = track.getBoundingClientRect();
      const inView = tiles.filter((t) => {
        const r = t.getBoundingClientRect();
        return r.right > tr.left + 20 && r.left < tr.right - 20;
      });
      return pickClosestByX(curCx, inView.length ? inView : tiles);
    };

    const topIdx = topItems.indexOf(cur);
    if (topIdx !== -1) {
      if (dir === 'ArrowLeft' && topIdx > 0) return topItems[topIdx - 1];
      if (dir === 'ArrowRight' && topIdx < topItems.length - 1) return topItems[topIdx + 1];
      if (dir === 'ArrowDown') {
        if (topIdx <= 1) return leftItems[0] || heroAcc;
        if (topIdx <= 3 && isVisible(heroAcc)) return heroAcc;
        return retosTabs[0] || retosRows[0] || retosFoots[0] || null;
      }
      return null;
    }

    const lIdx = leftItems.indexOf(cur);
    if (lIdx !== -1) {
      if (dir === 'ArrowUp') return lIdx > 0 ? leftItems[lIdx - 1] : ($('#navHomeBtn') || topItems[0]);
      if (dir === 'ArrowDown') return lIdx < leftItems.length - 1 ? leftItems[lIdx + 1] : firstVisibleTile();
      if (dir === 'ArrowRight') return isVisible(heroAcc) ? heroAcc : (retosRows[Math.min(lIdx, retosRows.length - 1)] || retosFoots[0]);
      return null;
    }

    if (cur === heroAcc) {
      if (dir === 'ArrowUp') return $('#navMandosBtn') || pickClosestByX(curCx, topItems);
      if (dir === 'ArrowLeft') return $('#libraryBtn') || leftItems[leftItems.length - 1] || null;
      if (dir === 'ArrowRight') return retosFoots[0] || retosRows[retosRows.length - 1] || null;
      if (dir === 'ArrowDown') return firstVisibleTile();
      return null;
    }

    const tabIdx = retosTabs.indexOf(cur);
    if (tabIdx !== -1) {
      if (dir === 'ArrowLeft') return tabIdx > 0 ? retosTabs[tabIdx - 1] : (isVisible(heroAcc) ? heroAcc : leftItems[0]);
      if (dir === 'ArrowRight' && tabIdx < retosTabs.length - 1) return retosTabs[tabIdx + 1];
      if (dir === 'ArrowUp') return $('#navContactBtn') || pickClosestByX(curCx, topItems);
      if (dir === 'ArrowDown') return retosRows[0] || retosFoots[0] || null;
      return null;
    }

    const rIdx = retosRows.indexOf(cur);
    if (rIdx !== -1) {
      if (dir === 'ArrowUp') return rIdx > 0 ? retosRows[rIdx - 1] : (retosTabs[0] || topItems[topItems.length - 1]);
      if (dir === 'ArrowDown') return rIdx < retosRows.length - 1 ? retosRows[rIdx + 1] : (retosFoots[0] || firstVisibleTile());
      if (dir === 'ArrowLeft') return isVisible(heroAcc) ? heroAcc : leftItems[Math.min(rIdx, leftItems.length - 1)];
      return null;
    }

    const fIdx = retosFoots.indexOf(cur);
    if (fIdx !== -1) {
      if (dir === 'ArrowLeft') return fIdx > 0 ? retosFoots[fIdx - 1] : (isVisible(heroAcc) ? heroAcc : $('#libraryBtn'));
      if (dir === 'ArrowRight' && fIdx < retosFoots.length - 1) return retosFoots[fIdx + 1];
      if (dir === 'ArrowUp') return retosRows[retosRows.length - 1] || retosTabs[0] || null;
      if (dir === 'ArrowDown') return firstVisibleTile();
      return null;
    }

    const tIdx = tiles.indexOf(cur);
    if (tIdx !== -1) {
      if (dir === 'ArrowLeft' && tIdx > 0) return tiles[tIdx - 1];
      if (dir === 'ArrowRight' && tIdx < tiles.length - 1) return tiles[tIdx + 1];
      if (dir === 'ArrowUp') {
        const vw = window.innerWidth || 1280;
        if (curCx < vw * 0.36) return $('#libraryBtn') || leftItems[leftItems.length - 1] || heroAcc;
        if (curCx < vw * 0.64 && isVisible(heroAcc)) return heroAcc;
        return retosFoots[curCx > vw * 0.8 && retosFoots.length > 1 ? 1 : 0] || retosRows[retosRows.length - 1] || heroAcc;
      }
      return null;
    }

    if (cur === $('#carouselPrevBtn')) {
      if (dir === 'ArrowRight') return firstVisibleTile();
      if (dir === 'ArrowUp') return $('#libraryBtn') || leftItems[0];
      return null;
    }
    if (cur === $('#carouselNextBtn')) {
      if (dir === 'ArrowLeft') return firstVisibleTile();
      if (dir === 'ArrowUp') return retosFoots[retosFoots.length - 1] || heroAcc;
      return null;
    }

    return leftItems[0] || tiles[0] || null;
  }

  function moveInConsoleView(cur, dir) {
    const topRows = $$('#hubTopListRows .cp-top-row').filter(isVisible);
    const featCard = $('#hubFeatCard');
    const topLibCards = $$('#hubTopLibGrid .poster-card').filter(isVisible);
    const filterChips = $$('[data-console-filter]').filter(isVisible);
    const allCards = $$('#hubGamesGrid .poster-card').filter(isVisible);
    const loadMoreBtn = $('#hubGamesGrid .load-more-btn');
    const railBtns = $$('#consoleRail .rail-btn').filter(isVisible);

    const enterRail = () => {
      if (!railBtns.length) return null;
      state.lastConsoleMainFocus = cur;
      return railBtns.find((b) => b.classList.contains('active')) || railBtns[0];
    };

    const rIdx = railBtns.indexOf(cur);
    if (rIdx !== -1) {
      if (dir === 'ArrowUp' && rIdx > 0) return railBtns[rIdx - 1];
      if (dir === 'ArrowDown' && rIdx < railBtns.length - 1) return railBtns[rIdx + 1];
      if (dir === 'ArrowLeft') {
        if (state.lastConsoleMainFocus && isVisible(state.lastConsoleMainFocus) && !state.lastConsoleMainFocus.closest('#consoleRail')) {
          return state.lastConsoleMainFocus;
        }
        return isVisible(featCard) ? featCard : (allCards[0] || topLibCards[0] || null);
      }
      return null;
    }

    const trIdx = topRows.indexOf(cur);
    if (trIdx !== -1) {
      if (dir === 'ArrowUp' && trIdx > 0) return topRows[trIdx - 1];
      if (dir === 'ArrowDown') {
        if (trIdx < topRows.length - 1) return topRows[trIdx + 1];
        return topLibCards[0] || filterChips[0] || allCards[0] || null;
      }
      if (dir === 'ArrowRight') return isVisible(featCard) ? featCard : enterRail();
      return null;
    }

    if (cur === featCard) {
      if (dir === 'ArrowLeft') return topRows[state.topFeatIdx] || topRows[0] || null;
      if (dir === 'ArrowRight') return enterRail();
      if (dir === 'ArrowDown') return topLibCards[Math.min(1, topLibCards.length - 1)] || filterChips[0] || allCards[0] || null;
      return null;
    }

    const tlIdx = topLibCards.indexOf(cur);
    if (tlIdx !== -1) {
      if (dir === 'ArrowLeft' && tlIdx > 0) return topLibCards[tlIdx - 1];
      if (dir === 'ArrowRight') {
        return tlIdx < topLibCards.length - 1 ? topLibCards[tlIdx + 1] : enterRail();
      }
      if (dir === 'ArrowUp') {
        if (tlIdx === 0 && topRows.length) return topRows[topRows.length - 1];
        return isVisible(featCard) ? featCard : (topRows[0] || null);
      }
      if (dir === 'ArrowDown') {
        return filterChips[0] || allCards[Math.min(tlIdx, allCards.length - 1)] || null;
      }
      return null;
    }

    const fcIdx = filterChips.indexOf(cur);
    if (fcIdx !== -1) {
      if (dir === 'ArrowLeft' && fcIdx > 0) return filterChips[fcIdx - 1];
      if (dir === 'ArrowRight') {
        return fcIdx < filterChips.length - 1 ? filterChips[fcIdx + 1] : enterRail();
      }
      if (dir === 'ArrowUp') {
        return topLibCards[topLibCards.length - 1] || (isVisible(featCard) ? featCard : topRows[topRows.length - 1]) || null;
      }
      if (dir === 'ArrowDown') return allCards[0] || null;
      return null;
    }

    const gIdx = allCards.indexOf(cur);
    if (gIdx !== -1) {
      const cols = 4;
      const col = gIdx % cols;
      if (dir === 'ArrowLeft') {
        return col > 0 ? allCards[gIdx - 1] : null;
      }
      if (dir === 'ArrowRight') {
        if (col < cols - 1 && gIdx + 1 < allCards.length) return allCards[gIdx + 1];
        return enterRail();
      }
      if (dir === 'ArrowUp') {
        if (gIdx - cols >= 0) return allCards[gIdx - cols];
        return filterChips[Math.min(col, filterChips.length - 1)] || topLibCards[Math.min(col, topLibCards.length - 1)] || null;
      }
      if (dir === 'ArrowDown') {
        if (gIdx + cols < allCards.length) return allCards[gIdx + cols];
        // Auto-expand more games seamlessly when navigating down with D-pad
        if (loadMoreBtn && state.currentConsoleKey) {
          state.visibleLimit += 24;
          renderConsoleGamesGrid(state.currentConsoleKey);
          const refreshed = $$('#hubGamesGrid .poster-card').filter(isVisible);
          const nextIdx = Math.min(refreshed.length - 1, gIdx + cols);
          if (nextIdx > gIdx && refreshed[nextIdx]) return refreshed[nextIdx];
        }
        return isVisible(loadMoreBtn) ? loadMoreBtn : null;
      }
      return null;
    }

    if (cur === loadMoreBtn) {
      if (dir === 'ArrowUp') return allCards[allCards.length - 1] || null;
      if (dir === 'ArrowRight') return enterRail();
      return null;
    }

    return isVisible(featCard) ? featCard : (allCards[0] || null);
  }

  function moveFocus(dir) {
    document.body.classList.add('gamepad-mode');
    const scope = getActiveScope();
    const candidates = getFocusableInScope(scope);
    if (!candidates.length) return;

    if (!state.focusedEl || !candidates.includes(state.focusedEl)) {
      setFocused(candidates[0]);
      return;
    }

    // Section-aware deterministic D-pad navigation for main Smart TV screens
    let sectionTarget = null;
    if (scope.id === 'pinStep') sectionTarget = moveInPinStep(state.focusedEl, dir);
    else if (scope.id === 'universeStep') sectionTarget = moveInUniverseStep(state.focusedEl, dir);
    else if (scope.id === 'homeView') sectionTarget = moveInHomeView(state.focusedEl, dir);
    else if (scope.id === 'consoleView') sectionTarget = moveInConsoleView(state.focusedEl, dir);

    if (scope.id === 'pinStep' || scope.id === 'universeStep' || scope.id === 'homeView' || scope.id === 'consoleView') {
      if (sectionTarget && isVisible(sectionTarget)) {
        setFocused(sectionTarget);
      }
      return;
    }

    // Geometric spatial fallback for modals, drawer & challenges screen
    const cur = state.focusedEl.getBoundingClientRect();
    const cx = cur.left + cur.width / 2;
    const cy = cur.top + cur.height / 2;

    let best = null;
    let bestScore = Infinity;

    for (const cand of candidates) {
      if (cand === state.focusedEl) continue;
      const r = cand.getBoundingClientRect();
      const nx = r.left + r.width / 2;
      const ny = r.top + r.height / 2;
      const dx = nx - cx;
      const dy = ny - cy;

      let primary = 0;
      let ortho = 0;
      if (dir === 'ArrowLeft') {
        if (dx >= -4) continue;
        primary = -dx;
        ortho = Math.abs(dy);
      } else if (dir === 'ArrowRight') {
        if (dx <= 4) continue;
        primary = dx;
        ortho = Math.abs(dy);
      } else if (dir === 'ArrowUp') {
        if (dy >= -4) continue;
        primary = -dy;
        ortho = Math.abs(dx);
      } else if (dir === 'ArrowDown') {
        if (dy <= 4) continue;
        primary = dy;
        ortho = Math.abs(dx);
      }

      const score = primary + ortho * 2.1;
      if (score < bestScore) {
        bestScore = score;
        best = cand;
      }
    }

    if (best) setFocused(best);
  }

  function handleBackNavigation() {
    if (!$('#launchOverlay')?.classList.contains('hidden')) {
      closeLaunchOverlay();
      return;
    }
    const modals = ['apkModal', 'padsModal', 'infoModal', 'accountModal'];
    for (const id of modals) {
      if (!$(`#${id}`)?.classList.contains('hidden')) {
        closeModal(id);
        return;
      }
    }
    if (!$('#settingsDrawer')?.classList.contains('hidden')) {
      closeDrawer();
      return;
    }
    if (state.authenticated) {
      if (state.activeView === 'challenges' || state.activeView === 'console') {
        state.currentConsoleKey = null;
        showView('home');
        return;
      }
    }
    if ($('#introScreen') && !$('#introScreen').classList.contains('hidden') && !$('#universeStep')?.classList.contains('hidden')) {
      $('#universeStep').classList.add('hidden');
      $('#pinStep').classList.remove('hidden');
      $('#introUniBg')?.classList.remove('on');
      state.authenticated = false;
      try { sessionStorage.removeItem('ic_tv_auth'); } catch (_e) {}
      resetPinUi();
      focusInitialElement();
    }
  }

  // ==================== EVENTS & INIT ====================
  function bindEvents() {
    document.addEventListener('mousemove', () => {
      document.body.classList.remove('gamepad-mode');
    }, { passive: true });

    // Keypad buttons — instant pointerdown trigger (zero 300ms click delay) + safe keyboard click support
    $$('.kp-btn[data-key], .kp-mini-btn[data-key]').forEach((btn) => {
      btn.addEventListener('pointerdown', (e) => {
        if (e.button !== undefined && e.button !== 0) return;
        e.preventDefault();
        btn._pdownAt = performance.now();
        document.body.classList.remove('gamepad-mode');
        setFocused(btn, true);
        handlePinKey(btn.dataset.key);
      });
      btn.onclick = () => {
        if (!allowSyntheticClick && btn._pdownAt && (performance.now() - btn._pdownAt) < 650) {
          return;
        }
        handlePinKey(btn.dataset.key);
      };
    });

    // Global keyboard & TV remote controls
    document.addEventListener('keydown', (e) => {
      const activeTag = document.activeElement?.tagName;
      const typingInInput = activeTag === 'INPUT' && !document.activeElement.readOnly;

      // PIN gate direct digits
      const onPinGate = !$('#introScreen')?.classList.contains('hidden') && !$('#pinStep')?.classList.contains('hidden');
      if (onPinGate) {
        if (/^\d$/.test(e.key)) {
          e.preventDefault();
          handlePinKey(e.key);
          return;
        }
        if (e.key === 'Backspace') {
          e.preventDefault();
          handlePinKey('back');
          return;
        }
      }

      if (typingInInput && e.key !== 'Escape' && e.key !== 'ArrowDown' && e.key !== 'ArrowUp') {
        return;
      }

      if (['ArrowUp', 'ArrowDown', 'ArrowLeft', 'ArrowRight'].includes(e.key)) {
        e.preventDefault();
        if (typingInInput) document.activeElement.blur();
        moveFocus(e.key);
        return;
      }

      if (e.key === 'Enter' || e.key === ' ') {
        const scope = getActiveScope();
        const candidates = getFocusableInScope(scope);
        if (state.focusedEl && candidates.includes(state.focusedEl) && document.activeElement !== state.focusedEl) {
          e.preventDefault();
          activateElement(state.focusedEl);
          return;
        }
      }

      if (e.key === 'Escape' || e.key === 'Backspace' || e.key === 'BrowserBack') {
        if (!typingInInput) {
          e.preventDefault();
          handleBackNavigation();
        }
      }
    });

    $('#backToPinBtn')?.addEventListener('click', () => {
      state.authenticated = false;
      try { sessionStorage.removeItem('ic_tv_auth'); } catch (_e) {}
      $('#universeStep')?.classList.add('hidden');
      $('#pinStep')?.classList.remove('hidden');
      $('#introUniBg')?.classList.remove('on');
      resetPinUi();
      focusInitialElement();
    });

    // Top Navigation
    $('#navHomeBtn')?.addEventListener('click', () => {
      state.currentConsoleKey = null;
      showView('home');
    });
    $('#navAccountBtn')?.addEventListener('click', () => {
      renderUniverseUI();
      openModal('accountModal');
    });
    $('#heroAccountBtn')?.addEventListener('click', () => {
      renderUniverseUI();
      openModal('accountModal');
    });
    $('#navMandosBtn')?.addEventListener('click', () => {
      ensureRoomStarted();
      updatePadsModalUI();
      openModal('padsModal');
    });
    $('#navPremiumBtn')?.addEventListener('click', () => {
      openInfoModal(
        '/assets/img/premium.svg',
        'INSERT COINS PREMIUM',
        'Para jugar a todos los emuladores y juegos exclusivos necesitas la versión Premium de Insert Coins.\n\n¡Consigue tu pase Premium para desbloquear todo el catálogo, soporte multijugador inalámbrico con mandos QR en tiempo real y partidas guardadas!'
      );
    });
    $('#navContactBtn')?.addEventListener('click', () => {
      openInfoModal(
        '/assets/img/agenda.webp',
        'CONTACTO · INSERT COINS',
        '¿Necesitas ayuda para conectar tu móvil como mando, conseguir tu pase Premium o configurar tu Smart TV?\n\nEscanea el QR desde la pestaña MANDOS o ponte en contacto con el equipo de Insert Coins.'
      );
    });
    $('#supabaseStatusBadge')?.addEventListener('click', () => {
      loadGamesFromSupabase();
    });

    // Home Cards
    $('#libraryBtn')?.addEventListener('click', () => openConsoleHub('nes'));
    $('#retosTabGlobal')?.addEventListener('click', () => {
      state.retosTab = 'global';
      renderRetos();
      startRetosAutoRotate();
    });
    $('#retosTabAmigos')?.addEventListener('click', () => {
      state.retosTab = 'amigos';
      renderRetos();
      startRetosAutoRotate();
    });
    $('#retosBtn')?.addEventListener('click', () => showView('challenges'));

    // Console Carousel Arrows
    $('#carouselPrevBtn')?.addEventListener('click', () => {
      const track = $('#consoleCarousel');
      if (track) smoothScrollAxis(track, 'x', Math.max(0, track.scrollLeft - 420), 140);
    });
    $('#carouselNextBtn')?.addEventListener('click', () => {
      const track = $('#consoleCarousel');
      if (track) smoothScrollAxis(track, 'x', Math.min(track.scrollWidth - track.clientWidth, track.scrollLeft + 420), 140);
    });

    // Console Hub Filters & Search
    $$('[data-console-filter]').forEach((chip) => {
      chip.addEventListener('click', () => {
        $$('[data-console-filter]').forEach((c) => c.classList.remove('active'));
        chip.classList.add('active');
        state.consoleFilterMode = chip.dataset.consoleFilter || 'all';
        state.visibleLimit = 24;
        if (state.currentConsoleKey) renderConsoleGamesGrid(state.currentConsoleKey);
      });
    });

    $('#consoleSearchInput')?.addEventListener('input', (e) => {
      const val = e.target.value;
      clearTimeout(searchDebounce);
      searchDebounce = setTimeout(() => {
        state.consoleSearchQuery = val;
        state.visibleLimit = 24;
        if (state.currentConsoleKey) renderConsoleGamesGrid(state.currentConsoleKey);
      }, 180);
    });

    // Challenges Screen
    $('#challengesBackBtn')?.addEventListener('click', () => showView('home'));
    $('#chFooterBackBtn')?.addEventListener('click', () => showView('home'));
    $('#chCfgGearBtn')?.addEventListener('click', openDrawer);
    $('#chTabGlobal')?.addEventListener('click', () => {
      state.chRankTab = 'global';
      updateChallengesRankTabs();
    });
    $('#chTabAmigos')?.addEventListener('click', () => {
      state.chRankTab = 'amigos';
      updateChallengesRankTabs();
    });
    $('#playSmb3ChallengeBtn')?.addEventListener('click', () => {
      const smb3 = state.games.find((g) => g.id === 'super-mario-bros-3') || findSupabaseGameMatch('Super Mario Bros 3', 'nes');
      if (smb3 && smb3.webPlayable) {
        openLaunchOverlay(smb3, { sabotage: true });
      } else {
        openInfoModal(
          '/assets/res/cover_super_mario_world.png',
          'SUPER MARIO BROS. 3',
          state.supabaseConnected === false
            ? 'No se pudo conectar con el catálogo para descargar la ROM de Super Mario Bros. 3. Inténtalo de nuevo en unos segundos.'
            : 'Cargando catálogo de Super Mario Bros. 3… Inténtalo de nuevo en unos segundos.'
        );
      }
    });

    // Settings Drawer
    $('#cfgGearBtn')?.addEventListener('click', openDrawer);
    $('#drawerBackdrop')?.addEventListener('click', closeDrawer);
    $('#closeDrawerBtn')?.addEventListener('click', closeDrawer);
    $('#toggleDarkBtn')?.addEventListener('click', () => { state.themeDark = true; applyTheme(); });
    $('#toggleLightBtn')?.addEventListener('click', () => { state.themeDark = false; applyTheme(); });
    $$('.dr-swatch').forEach((swatch) => {
      swatch.addEventListener('click', () => {
        state.palette = Number(swatch.dataset.pal);
        applyTheme();
      });
    });
    $('#brightPlusBtn')?.addEventListener('click', () => {
      state.brightness = Math.min(1.2, Number((state.brightness + 0.1).toFixed(2)));
      applyTheme();
    });
    $('#brightMinusBtn')?.addEventListener('click', () => {
      state.brightness = Math.max(0.4, Number((state.brightness - 0.1).toFixed(2)));
      applyTheme();
    });

    // Launch Overlay actions
    $('#lcCancelBtn')?.addEventListener('click', closeLaunchOverlay);
    $('#lcRetryBtn')?.addEventListener('click', () => {
      if (state.selectedGame) openLaunchOverlay(state.selectedGame, { sabotage: Boolean(state.selectedGameSabotage) });
    });

    // Generic Modal Close buttons + backdrop click
    $$('[data-close]').forEach((btn) => {
      btn.addEventListener('click', () => closeModal(btn.dataset.close));
    });
    $$('.tv-modal-backdrop').forEach((bd) => {
      bd.addEventListener('click', (e) => {
        if (e.target === bd) closeModal(bd.id);
      });
    });
  }

  async function init() {
    applyTheme();
    renderUniverses();
    bindEvents();

    // Inicia siempre bloqueado por la clave única 12344 (solo permite retorno directo al volver desde /play)
    let returningFromPlay = false;
    try {
      returningFromPlay = sessionStorage.getItem('ic_tv_auth') === UNIQUE_PIN && sessionStorage.getItem('ic_from_play') === '1';
      sessionStorage.removeItem('ic_from_play');
    } catch (_e) {}

    loadDashboardData();
    loadGamesFromSupabase();

    if (returningFromPlay) {
      state.authenticated = true;
      enterDashboard();
    } else {
      state.authenticated = false;
      try { sessionStorage.removeItem('ic_tv_auth'); } catch (_e) {}
      resetPinUi();
      focusInitialElement();
    }
  }

  init();
})();
