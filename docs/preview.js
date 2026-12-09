'use strict';

// The preview is intentionally self-contained. All sample data is local and no APKs are downloaded.
const screen = document.querySelector('.phone-screen');
const view = document.getElementById('phone-view');
const nav = document.getElementById('phone-nav');
const picker = document.querySelector('.preview-controls');
const frameState = document.getElementById('frame-state');

const sample = [
  {id: 'firefox', name: 'Firefox', pkg: 'org.mozilla.firefox', category: 'Tools', icon: 'F', color: 'mint'},
  {id: 'photos', name: 'Google Photos', pkg: 'com.google.android.apps.photos', category: 'Media', icon: 'GP', color: 'iris'},
  {id: 'whatsapp', name: 'WhatsApp', pkg: 'com.whatsapp', category: 'Communication', icon: 'W', color: 'mint'},
  {id: 'maps', name: 'Google Maps', pkg: 'com.google.android.apps.maps', category: 'Tools', icon: 'GM', color: 'iris'},
  {id: 'pokemon', name: 'Pokémon GO', pkg: 'com.nianticlabs.pokemongo', category: 'Games', icon: 'PG', color: 'mint'},
  {id: 'roblox', name: 'Roblox', pkg: 'com.roblox.client', category: 'Games', icon: 'R', color: 'iris'}
];
const state = {view: 'apps', app: sample[0], category: 'All', library: 'Downloads', favorites: new Set(), dark: false, notice: ''};
const tabs = [['apps', 'Apps', 'apps'], ['games', 'Games', 'game'], ['search', 'Search', 'search'], ['library', 'Library', 'library']];
const icon = (name, cls = '') => `<svg class="icon ${cls}" aria-hidden="true"><use href="#i-${name}"/></svg>`;
const appIcon = (app, large = false) => `<span class="mock-appicon ${app.color}${large ? ' large' : ''}" aria-hidden="true">${app.icon}</span>`;
const tool = (action, name, label, extra = '') => `<button type="button" class="tool ${extra}" data-action="${action}" aria-label="${label}">${icon(name)}</button>`;
const toolbar = (title, back, action = '') => `<div class="mock-toolbar">${back ? tool('back', 'back', 'Back to Store') : ''}<h3>${title}</h3>${action}</div>`;
const action = (label, click, name, soft = false) => `<button type="button" class="mock-action${soft ? ' soft' : ''}" data-action="${click}">${icon(name)}${label}</button>`;
const notice = () => `<p class="mock-notice" data-notice role="status" ${state.notice ? '' : 'hidden'}>${state.notice}</p>`;
const carousel = (apps) => `<div class="recent-items">${apps.map(app => `
  <button type="button" class="recent-item" data-app="${app.id}" aria-label="Open ${app.name} details">
    ${appIcon(app)}<strong>${app.name}</strong><small>${app.category}</small>
  </button>`).join('')}</div>`;

function store(games) {
  const entries = sample.filter((app) => games === (app.category === 'Games'));
  const shown = entries.filter((app) => games || state.category === 'All' || app.category === state.category);
  const first = shown[0];
  const favorites = shown.filter((app) => state.favorites.has(app.id));
  return `
    <div class="mock-search"><button type="button" class="search-pill" data-view="search">${icon('search')} Search on APKMirror</button>
      <button type="button" class="avatar" data-view="settings" aria-label="Settings">${icon('person')}</button></div>
    <div class="intro-row"><div><span class="mock-label">${icon('spark')} YOUR LOCAL CATALOG</span>
      <h3>Explore ${games ? 'games' : 'apps'}</h3><p class="sub">Your shortcuts to APKMirror.</p></div>
      <button type="button" class="add" data-action="add" aria-label="Add to catalog">${icon('plus')}</button></div>
    ${notice()}
    ${games ? '' : `<div class="mock-chips" aria-label="Categories">${['All', 'Communication', 'Media', 'Tools'].map(cat => `<button type="button" class="chip" data-category="${cat}" aria-pressed="${state.category === cat}">${cat}</button>`).join('')}</div>`}
    <section class="featured-group"><h4>Featured</h4><p class="sub">Hand-picked bookmarks</p>
      <button type="button" class="featured-card" data-app="${first.id}" aria-label="Open ${first.name} details">
        <div><span class="mini">${first.category}</span><strong>${first.name}</strong><span class="mini">View app ${icon('arrow')}</span></div>
        ${appIcon(first, true)}
      </button></section>
    <section class="recent"><h4>Recently added</h4>${carousel(shown)}</section>
    <section class="favorites"><h4>My favorites</h4>${favorites.length ? carousel(favorites) : '<p class="sub mini-panel">Tap the heart on an app page to save it here.</p>'}</section>`;
}

function detail() {
  const app = state.app;
  const saved = state.favorites.has(app.id);
  return `${toolbar('App details', true, tool('favorite', 'heart', saved ? 'Remove from favorites' : 'Add to favorites', saved ? 'on' : ''))}
    <div class="mock-detail">${appIcon(app, true)}<div><span class="mock-label">${app.category}</span><h3>${app.name}</h3><p class="sub">${app.pkg}</p></div></div>
    <span class="pill-info">No installed version visible</span>
    ${action('Open on APKMirror', 'browse', 'globe')}${action('Install downloaded file', 'sample-install', 'download', true)}
    ${notice()}<p class="sub spaced">You choose the release and download it on APKMirror. MirrorStore never chooses a version for you.</p>
    <div class="mini-panel"><h4>Notes</h4><p class="sub">No notes added.</p></div>`;
}

function library() {
  const selected = state.library;
  return `${toolbar('Library', false, tool('settings', 'person', 'Settings'))}
    <div class="mock-tabs" aria-label="Library views">${['Installed', 'Downloads', 'History'].map(label => `<button type="button" data-library="${label}" aria-pressed="${label === selected}">${label}</button>`).join('')}</div>
    ${selected === 'Downloads' ? `<h4>Install queue</h4><p class="sub spaced">Track transfers and review saved packages.</p>
      ${action('Pick downloaded APK', 'pick', 'download', true)}${notice()}
      <div class="mock-row">${icon('detail')}<div><strong>firefox-sample.apk</strong><small>Example file · ready for review</small></div></div>
      <button type="button" class="chip" data-action="sample-install" style="margin-top:6px">Review installation</button>
      <div class="mini-panel"><h4>Detected files</h4><p class="sub">Link a folder to find packages on return.</p></div>` :
      `<h4>${selected === 'History' ? 'Install history' : 'On this device'}</h4><div class="mini-panel"><p class="sub">${selected === 'History' ? 'No install history yet.' : 'No installed catalog apps in this preview.'}</p></div>`}`;
}

function search() {
  return `${toolbar('Search', false, tool('settings', 'person', 'Settings'))}<div class="mini-panel">${icon('globe')}<h4>Find an app on APKMirror</h4><p class="sub">In the app, results appear on the real website. Try filtering the sample catalog below.</p></div>
    <input type="search" id="mock-search" class="mock-input" placeholder="App name or package" aria-label="Filter the preview catalog">
    <div class="mock-list" id="mock-search-results"></div>`;
}

function drawSearch(value) {
  const results = document.getElementById('mock-search-results');
  if (!results) return;
  const term = value.toLowerCase().trim();
  results.innerHTML = sample.filter((app) => `${app.name} ${app.pkg}`.toLowerCase().includes(term)).map((app) =>
    `<button type="button" class="mock-row" data-app="${app.id}">${appIcon(app)}<span><strong>${app.name}</strong><small>${app.pkg}</small></span></button>`).join('') ||
    '<p class="sub">No matching bookmarks.</p>';
}

function settings() {
  return `${toolbar('Settings', true)}
    <div class="mock-setting-group"><small>Appearance</small><div class="mock-list">
      <button type="button" class="mock-row" data-action="theme" aria-pressed="${state.dark}"><span><strong>Dark theme</strong><small>Try the Material 3 dark palette</small></span><i class="mock-switch" aria-hidden="true"></i></button>
      <div class="mock-row"><span><strong>Dynamic color</strong><small>Use Android 12+ wallpaper colors</small></span></div>
      <div class="mock-row"><span><strong>Language</strong><small>System default</small></span></div>
    </div></div>
    <div class="mock-setting-group"><small>Downloads</small><div class="mock-list"><div class="mock-row"><span><strong>Download location</strong><small>Private app storage</small></span></div>
      <div class="mock-row"><span><strong>Warn when not on Wi-Fi</strong><small>Warn before starting a transfer</small></span></div></div></div>
    <div class="mock-setting-group"><small>Privacy &amp; security</small><div class="mock-row"><span><strong>Pre-install signature check</strong><small>Compare with a visible installed version</small></span></div></div>`;
}

function review() {
  return `${toolbar('Review installation', true)}<div class="mock-detail">${appIcon(sample[0], true)}<div><h3>Firefox</h3><p class="sub">org.mozilla.firefox</p></div></div>
    <div class="mini-panel"><h4>Sample package</h4><p class="sub">APK files: 1 · Example metadata only</p></div>
    <p class="sub spaced">The real installer shows compatibility checks, then opens Android’s confirmation screen.</p>
    ${action('Install', 'preview-only', 'shield')}${notice()}`;
}

function render({preserveScroll = false} = {}) {
  const scroll = view.scrollTop;
  screen.dataset.theme = state.dark ? 'dark' : 'light';
  const content = {apps: () => store(false), games: () => store(true), detail, library, search, settings, review};
  view.innerHTML = content[state.view]();
  if (state.view === 'search') drawSearch('');
  const navVisible = tabs.some(([key]) => key === state.view);
  nav.hidden = !navVisible;
  nav.innerHTML = tabs.map(([key, label, glyph]) => `<button type="button" data-view="${key}" ${key === state.view ? 'aria-current="page"' : ''}><span class="nav-icon">${icon(glyph)}</span>${label}</button>`).join('');
  const selected = ['detail', 'library', 'settings'].includes(state.view) ? state.view : state.view === 'review' ? 'library' : 'apps';
  picker.querySelectorAll('button').forEach((button, index) => {
    const active = button.dataset.view === selected;
    button.setAttribute('aria-pressed', String(active));
    if (active) frameState.textContent = `0${index + 1} / 04`;
  });
  view.scrollTop = preserveScroll ? scroll : 0;
}

function select(screenName) {
  state.view = screenName;
  if (screenName === 'apps') state.category = 'All';
  state.notice = '';
  render();
}

function info(message) {
  state.notice = message;
  const box = view.querySelector('[data-notice]');
  if (box) { box.hidden = false; box.textContent = message; }
}

picker.addEventListener('click', (event) => {
  const button = event.target.closest('button[data-view]');
  if (!button) return;
  if (button.dataset.view === 'library') state.library = 'Downloads';
  select(button.dataset.view);
});
nav.addEventListener('click', (event) => {
  const button = event.target.closest('button[data-view]');
  if (button) select(button.dataset.view);
});
view.addEventListener('input', (event) => { if (event.target.id === 'mock-search') drawSearch(event.target.value); });
view.addEventListener('click', (event) => {
  const button = event.target.closest('button');
  if (!button) return;
  const data = button.dataset;
  if (data.view) return select(data.view);
  if (data.app) { state.app = sample.find((app) => app.id === data.app); return select('detail'); }
  if (data.category) { state.category = data.category; return render({preserveScroll: true}); }
  if (data.library) { state.library = data.library; return render(); }
  switch (data.action) {
    case 'back': return select(state.view === 'review' ? 'library' : 'apps');
    case 'settings': return select('settings');
    case 'sample-install': return select('review');
    case 'favorite': {
      if (!state.favorites.delete(state.app.id)) state.favorites.add(state.app.id);
      render();
      view.querySelector('[data-action="favorite"]').focus({preventScroll: true});
      return;
    }
    case 'theme': {
      state.dark = !state.dark;
      render({preserveScroll: true});
      view.querySelector('[data-action="theme"]').focus({preventScroll: true});
      return;
    }
    case 'add': return info('In MirrorStore, paste an APKMirror link and enter an app name and package. This preview does not save entries.');
    case 'browse': return info('MirrorStore opens the real APKMirror page. This mockup does not load the site.');
    case 'pick': return info('The native app opens Android’s file picker. No file is read in this mockup.');
    case 'preview-only': return info('Preview only. Android installation is not started here.');
  }
});

document.querySelector('.preview-interactive').hidden = false;
picker.hidden = false;
render();

const copy = document.getElementById('copy-command');
if (navigator.clipboard) {
  copy.hidden = false;
  copy.addEventListener('click', async () => {
    try {
      await navigator.clipboard.writeText(document.getElementById('build-command').textContent);
      copy.innerHTML = icon('check');
      document.getElementById('copy-status').textContent = 'Build command copied';
      window.setTimeout(() => { copy.innerHTML = icon('copy'); }, 1400);
    } catch {
      document.getElementById('copy-status').textContent = 'Could not copy automatically. Select the command to copy it.';
    }
  });
}
