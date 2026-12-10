// SOLO LECTURA: cómo están guardados los fichajes en las noticias de cada liga (para "Mi fichaje").
import admin from 'firebase-admin';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const Q = (process.env.NOMBRE || '').toLowerCase();
const cat = (await db.doc('catalog/main').get()).data(); const name = {}; for (const p of cat.players) name[p.a] = p.n;
for (const L of (await db.collection('leagues').get()).docs) {
  const ns = (await L.ref.collection('news').get()).docs.map((d) => d.data());
  const tr = ns.filter((x) => x.tr), ty = {}, kinds = {};
  for (const x of ns) { ty[typeof x.a] = (ty[typeof x.a] || 0) + 1; }
  for (const x of tr) kinds[x.tr.k] = (kinds[x.tr.k] || 0) + 1;
  const first = tr.reduce((m, x) => Math.min(m, x.ts || 9e15), 9e15);
  const priv = ns.filter((x) => x.to && /^(Fichas a|Recibes cedido|Intercambio)/.test(x.x || ''));
  console.log(`\n== ${L.data().name}: ${ns.length} noticias · con tr ${tr.length} (${JSON.stringify(kinds)}) desde ${new Date(first).toISOString()} · primera noticia ${new Date(ns.reduce((m, x) => Math.min(m, x.ts || 9e15), 9e15)).toISOString()} · tipos de a ${JSON.stringify(ty)} · privadas de fichaje ${priv.length} · deshechas ${ns.filter((x) => x.undone).length}`);
  console.log('ejemplos tr:', tr.slice(0, 3).map((x) => JSON.stringify({ a: x.a, tr: x.tr, x: x.x, to: x.to })).join('\n'));
  console.log('ejemplos privadas:', priv.slice(0, 3).map((x) => JSON.stringify({ a: x.a, k: x.k, x: x.x })).join('\n'));
  const cl = ns.filter((x) => /cláusula/i.test(x.x || '')).slice(0, 3); console.log('ejemplos cláusula:', cl.map((x) => JSON.stringify({ a: x.a, k: x.k, to: x.to, x: x.x })).join('\n'));
  if (Q) for (const x of ns.filter((x) => (name[x.a] || '').toLowerCase().includes(Q) || (x.tr && (name[x.tr.g] || '').toLowerCase().includes(Q))).sort((a, b) => a.ts - b.ts))
    console.log('  ', new Date(x.ts).toISOString().slice(0, 16), JSON.stringify({ a: x.a, k: x.k, to: x.to ? x.to.slice(0, 5) : null, tr: x.tr, un: x.undone }), x.x);
}
