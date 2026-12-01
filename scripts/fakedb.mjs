// Firestore falso en memoria (lo justo para market-run)
export function makeDb(init = {}) {
  const store = new Map(Object.entries(init));
  const clone = (x) => (x === undefined ? undefined : JSON.parse(JSON.stringify(x)));
  const setDeep = (o, path, v) => { const ks = path.split('.'); let c = o; for (let i = 0; i < ks.length - 1; i++) { c[ks[i]] = c[ks[i]] && typeof c[ks[i]] === 'object' ? c[ks[i]] : {}; c = c[ks[i]]; } c[ks[ks.length - 1]] = v; };
  const docRef = (p) => ({ path: p, id: p.split('/').pop(),
    get: async () => ({ exists: store.has(p), id: p.split('/').pop(), data: () => clone(store.get(p)), ref: docRef(p) }),
    set: async (v) => { store.set(p, clone(v)); },
    update: async (v) => { const o = clone(store.get(p)); if (!o) throw new Error('no existe ' + p); for (const [k, x] of Object.entries(v)) setDeep(o, k, clone(x)); store.set(p, o); },
    delete: async () => { store.delete(p); },
    collection: (n) => colRef(p + '/' + n) });
  let auto = 0;
  const colRef = (p) => ({ path: p,
    doc: (id) => docRef(p + '/' + (id || 'auto' + (++auto))),
    get: async () => { const docs = [...store.keys()].filter((k) => k.startsWith(p + '/') && !k.slice(p.length + 1).includes('/')).map((k) => ({ id: k.split('/').pop(), exists: true, data: () => clone(store.get(k)), ref: docRef(k) })); return { docs, size: docs.length, forEach: (f) => docs.forEach(f) }; },
    where() { return colRef(p); } });
  return { store, collection: (n) => colRef(n), doc: (p) => docRef(p),
    runTransaction: async (fn) => fn({ get: async (r) => r.get(), set: (r, v) => r.set(v), update: (r, v) => r.update(v), delete: (r) => r.delete() }) };
}
