// __BUILD__ is replaced with the commit id by the GitHub Actions deploy, so every deploy gets a fresh cache.
const VERSION = '1.1.0';
const BUILD = '__BUILD__';
const CACHE_NAME = `mindnest-shell-${VERSION}-${BUILD}`;
const SHELL = ['./', './index.html', './styles.css', './src/app.js', './src/core.js', './src/storage.js', './manifest.webmanifest', './assets/icon.svg', './assets/icon-192.png', './assets/icon-512.png'];

self.addEventListener('install', (event) => {
  // cache: 'reload' bypasses the HTTP cache so a new deploy never precaches stale files.
  event.waitUntil(caches.open(CACHE_NAME)
    .then((cache) => cache.addAll(SHELL.map((url) => new Request(url, { cache: 'reload' }))))
    .then(() => self.skipWaiting()));
});

self.addEventListener('activate', (event) => {
  event.waitUntil(caches.keys()
    .then((keys) => Promise.all(keys.filter((key) => key.startsWith('mindnest-') && key !== CACHE_NAME).map((key) => caches.delete(key))))
    .then(() => self.clients.claim()));
});

self.addEventListener('fetch', (event) => {
  const { request } = event;
  if (request.method !== 'GET' || new URL(request.url).origin !== self.location.origin) return;

  // Page loads: network first (so updates show up), cached shell when offline.
  if (request.mode === 'navigate') {
    event.respondWith(fetch(request).then((response) => {
      if (response.ok) { const copy = response.clone(); caches.open(CACHE_NAME).then((cache) => cache.put('./index.html', copy)); }
      return response;
    }).catch(() => caches.match('./index.html', { ignoreSearch: true })));
    return;
  }

  // Assets: serve from cache instantly, refresh in the background (stale-while-revalidate).
  event.respondWith(caches.match(request, { ignoreSearch: true }).then((cached) => {
    const refresh = fetch(request).then((response) => {
      if (response.ok && response.type === 'basic') { const copy = response.clone(); caches.open(CACHE_NAME).then((cache) => cache.put(request, copy)); }
      return response;
    });
    if (cached) { refresh.catch(() => {}); return cached; }
    return refresh;
  }));
});
