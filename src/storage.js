// Browser persistence: IndexedDB first (hundreds of MB, async), localStorage only as a fallback.
// localStorage is capped at ~5 MB per origin, which a few thousand topics can exceed.
const DB_NAME = 'mindnest';
const STORE = 'kv';
let dbPromise = null;

function openDb() {
  return new Promise((resolve, reject) => {
    if (typeof indexedDB === 'undefined') { reject(new Error('IndexedDB unavailable')); return; }
    const request = indexedDB.open(DB_NAME, 1);
    request.onupgradeneeded = () => request.result.createObjectStore(STORE);
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
    request.onblocked = () => reject(new Error('IndexedDB blocked'));
  });
}

function getDb() {
  if (!dbPromise) dbPromise = openDb().catch((error) => { dbPromise = null; throw error; });
  return dbPromise;
}

export async function idbGet(key) {
  const db = await getDb();
  return new Promise((resolve, reject) => {
    const request = db.transaction(STORE, 'readonly').objectStore(STORE).get(key);
    request.onsuccess = () => resolve(request.result);
    request.onerror = () => reject(request.error);
  });
}

export async function idbSet(key, value) {
  const db = await getDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE, 'readwrite');
    tx.objectStore(STORE).put(value, key);
    tx.oncomplete = () => resolve(true);
    tx.onerror = () => reject(tx.error);
    tx.onabort = () => reject(tx.error || new Error('IndexedDB write aborted'));
  });
}

export async function requestPersistentStorage() {
  try { return Boolean(await navigator.storage?.persist?.()); } catch { return false; }
}
