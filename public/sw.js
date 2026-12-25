// Serve from cache instantly, refresh in the background: a new deploy shows up on the next launch.
const CACHE = 'qr2copy';
const FILES = ['./', 'jsQR.js', 'title.woff2', 'manifest.webmanifest', 'icon-192.png'];

self.addEventListener('install', event => {
  self.skipWaiting();
  event.waitUntil(caches.open(CACHE).then(cache => cache.addAll(FILES)));
});

self.addEventListener('activate', event => event.waitUntil(self.clients.claim()));

self.addEventListener('fetch', event => {
  const { request } = event;
  const url = new URL(request.url);
  if (request.method !== 'GET' || url.origin !== location.origin) return;

  const cached = caches.open(CACHE).then(cache => cache.match(url.pathname));
  const fresh = fetch(request).then(async response => {
    if (response.ok && !response.redirected) {
      const copy = response.clone();
      await (await caches.open(CACHE)).put(url.pathname, copy);
    }
    return response;
  });
  event.respondWith(cached.then(hit => hit ?? fresh));
  event.waitUntil(fresh.catch(() => {}));
});
