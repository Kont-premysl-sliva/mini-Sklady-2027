/* Minisklady PWA Service Worker (v2.39)
 * Always fetches the newest app shell from GitHub Pages with cache: 'no-store' on startup.
 * Strictly bypasses Firebase Auth, Firestore, Google OAuth, ARES API, and version.json.
 */
const CACHE_NAME = 'minisklady-pwa-v2.39';
const SHELL_ASSETS = [
  './',
  './minisklady_pc.html',
  './MiniSklady_VOP_2026.pdf',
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
          cache.add(new Request(url, { cache: 'no-store' })).catch(() => null)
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

self.addEventListener('message', (event) => {
  const data = event.data || {};
  if (data.type === 'SKIP_WAITING') {
    self.skipWaiting();
  } else if (data.type === 'PURGE_CACHES') {
    event.waitUntil(
      caches.keys().then((keys) => Promise.all(keys.map((k) => caches.delete(k))))
    );
  }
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

  // Never intercept cross-origin requests (Firebase, Google Auth, gstatic, ARES, raw GitHub, etc.)
  if (url.origin !== self.location.origin) return;

  // Never intercept Firebase reserved auth handler paths
  if (url.pathname.startsWith('/__/')) return;

  // Always fetch version & GitHub config metadata directly from network without ever caching
  if (
    url.pathname.endsWith('/version.json') ||
    url.pathname.endsWith('version.json') ||
    url.pathname.endsWith('/github-config.json') ||
    url.pathname.endsWith('github-config.json')
  ) {
    event.respondWith(fetch(new Request(req.url, { cache: 'no-store' })));
    return;
  }

  const isHtmlNav =
    req.mode === 'navigate' ||
    url.pathname.endsWith('/') ||
    url.pathname.endsWith('.html');

  // For HTML / navigations, always bypass HTTP cache so GitHub Pages updates load immediately
  const networkReq = isHtmlNav
    ? new Request(req.url, { cache: 'no-store', credentials: req.credentials })
    : req;

  event.respondWith(
    fetch(networkReq)
      .then((res) => {
        if (res && res.ok && res.type === 'basic') {
          const clone = res.clone();
          caches.open(CACHE_NAME).then((cache) => {
            cache.put(req, clone).catch(() => {});
          }).catch(() => {});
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
