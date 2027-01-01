/* ============================================================
   Service worker â€” makes the PWA installable and gives it a
   basic offline fallback for the app shell itself.
   It deliberately does NOT touch Firebase/Firestore traffic
   (different origin) â€” orders always go straight to the network.
   ============================================================ */
const CACHE = 'canteen-shell-v2';
const SHELL = [
  '../api/menu',
  './canteen-customer-site.html',
  './manifest.json',
  './icon-192.png',
  './icon-512.png',
];

self.addEventListener('install', (e) => {
  e.waitUntil(caches.open(CACHE).then((c) => c.addAll(SHELL)));
  self.skipWaiting();
});

self.addEventListener('activate', (e) => {
  e.waitUntil(
    caches.keys().then((keys) => Promise.all(keys.filter((k) => k.startsWith(CACHE.split('-v')[0]+'-v') && k !== CACHE).map((k) => caches.delete(k))))
  );
  self.clients.claim();
});

self.addEventListener('fetch', (e) => {
  const url = new URL(e.request.url);
  // Only manage same-origin GET requests for the shell itself.
  // Firestore/Firebase calls (different origin) pass straight through, untouched.
  if (e.request.method !== 'GET' || url.origin !== self.location.origin) return;

  e.respondWith(
    fetch(e.request)
      .then((res) => {
        if (!res.ok) return res;
        const copy = res.clone();
        caches.open(CACHE).then((c) => c.put(e.request, copy));
        return res;
      })
      .catch(() => caches.open(CACHE).then(c => c.match(e.request)).then(hit => hit || Response.error()))
  );
});
