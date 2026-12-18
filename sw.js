/* Minisklady PWA Service Worker (v2.19)
 * Network-first shell caching for Chrome PWA installability.
 * Strictly bypasses Firebase Auth, Firestore, Google OAuth, and ARES API requests.
 */
const CACHE_NAME = 'minisklady-pwa-v2.19';
const SHELL_ASSETS = [
  './',
  './minisklady_pc.html',
  './manifest.webmanifest',
  './icon-minisklady.svg',
  './icon-minisklady-192.png',
  './icon-minisklady-512.png'
];

self.addEventListener('install', (event) => {
  event.waitUntil(
    caches.open(CACHE_NAME).then((cache) =>
      Promise.allSettled(
        SHELL_ASSETS.map((url) =>
          cache.add(new Request(url, { cache: 'reload' })).catch(() => null)
        )
      )
    )
  );
  self.skipWaiting();
});

self.addEventListener('activate', (event) => {
  event.waitUntil(
    caches.keys().then((keys) =>
      Promise.all(
        keys
          .filter((k) => k.startsWith('minisklady-pwa-') && k !== CACHE_NAME)
          .map((k) => caches.delete(k))
      )
    )
  );
  self.clients.claim();
});

self.addEventListener('fetch', (event) => {
  const req = event.request;
  if (req.method !== 'GET') return;

  let url;
  try {
    url = new URL(req.url);
  } catch (_) {
    return;
  }

  // Never intercept cross-origin requests (Firebase, Google Auth, gstatic, ARES, etc.)
  if (url.origin !== self.location.origin) return;

  // Never intercept Firebase reserved auth handler paths
  if (url.pathname.startsWith('/__/')) return;

  event.respondWith(
    fetch(req)
      .then((res) => {
        if (res && res.ok && res.type === 'basic') {
          const clone = res.clone();
          caches.open(CACHE_NAME).then((cache) => cache.put(req, clone)).catch(() => {});
        }
        return res;
      })
      .catch(() =>
        caches.match(req).then((cached) => {
          if (cached) return cached;
          if (req.mode === 'navigate') {
            return caches.match('./minisklady_pc.html') || caches.match('./');
          }
          return new Response('Offline', { status: 503, statusText: 'Offline' });
        })
      )
  );
});
