/* Lets SplitSmart open without a connection. Account data is never cached: balances must not be out of date, and devices can be shared. */
const CACHE = 'splitsmart-v1', MAX_ASSETS = 40;

self.addEventListener('install', event => {
  event.waitUntil(saveApp().then(() => self.skipWaiting()));
});
/** The first visit loads its files before this worker is in charge, so fetch the page and the files it names here. */
async function saveApp() {
  const cache = await caches.open(CACHE), response = await fetch('/', { cache: 'no-cache' });
  if (!response.ok) throw new Error('Could not load the app');
  const files = [...(await response.clone().text()).matchAll(/(?:src|href)="(\/assets\/[^"]+)"/g)].map(match => match[1]);
  await cache.addAll(files);
  await cache.put('/', response);
}
self.addEventListener('activate', event => {
  event.waitUntil(caches.keys().then(keys => Promise.all(keys.filter(key => key !== CACHE).map(key => caches.delete(key)))).then(() => self.clients.claim()));
});

/** Pages: newest first, saved copy when offline. Every address uses the same HTML. */
async function page(request) {
  const cache = await caches.open(CACHE);
  try {
    const response = await fetch(request);
    if (response.ok) await cache.put('/', response.clone());
    return response;
  } catch (error) {
    const copy = await cache.match('/', { ignoreVary: true });
    if (copy) return copy;
    throw error;
  }
}

/** Built files have their content hash in the name, so a saved copy is always right, whatever the Vary header says. */
async function asset(request) {
  const cache = await caches.open(CACHE), copy = await cache.match(request, { ignoreVary: true });
  if (copy) return copy;
  const response = await fetch(request);
  // A missing file can come back as the HTML page; saving that would break the app.
  if (response.ok && !(response.headers.get('content-type') || '').includes('text/html')) {
    await cache.put(request, response.clone());
    const old = (await cache.keys()).filter(key => new URL(key.url).pathname.startsWith('/assets/'));
    await Promise.all(old.slice(0, Math.max(0, old.length - MAX_ASSETS)).map(key => cache.delete(key)));
  }
  return response;
}

self.addEventListener('fetch', event => {
  const { request } = event, url = new URL(request.url);
  if (request.method !== 'GET' || url.origin !== self.location.origin || url.pathname.startsWith('/api/')) return;
  if (request.mode === 'navigate') event.respondWith(page(request));
  else if (url.pathname.startsWith('/assets/')) event.respondWith(asset(request));
});
