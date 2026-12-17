// Corrige el precio de jugadores a los que se les puso mal el valor de salida (nombre confundido en Transfermarkt).
// Por defecto es solo prueba: enseña cada cambio sin escribir nada. Con APLICAR=si lo aplica.
// Qué hace, en cada liga: valor del jugador en el mercado (market/state.values), cláusula guardada de su dueño (solo la sube,
// a cláusula×precio nuevo; sube rev) y quita las pujas por debajo del precio nuevo avisando en privado al que pujó.
// También corrige el valor base del catálogo. No toca el saldo de nadie.
import admin from 'firebase-admin';
import { clauseMultOf } from './deals-lib.mjs';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const GO = String(process.env.APLICAR || '').toLowerCase() === 'si';
const NEW = { 182219: 45, 323935: 38.5, 336594: 31.5, 927: 28.5, 182735: 24, 11346: 11.5 }; // en millones
const r2 = (x) => Math.round(x * 100) / 100;
const E = (m) => Math.round(m * 1e6).toLocaleString('es-ES') + ' €';
console.log(GO ? '*** SE APLICA ***' : '*** SOLO PRUEBA: no se escribe nada ***');
const catRef = db.doc('catalog/main');
const cat = (await catRef.get()).data(); const byA = {}; for (const p of cat.players) byA[p.a] = p;
for (const a of Object.keys(NEW)) if (!byA[a]) { console.log('No existe en el catálogo el jugador', a, '→ no se hace nada'); process.exit(1); }
const N = (a) => byA[a].n;

console.log('\n== Catálogo (valor base)');
for (const [a, v] of Object.entries(NEW)) console.log(`  ${N(a)}: ${E(byA[a].v)} → ${E(v)}`);
if (GO) await db.runTransaction(async (tx) => {
  const s = await tx.get(catRef); const players = s.data().players.map((p) => (NEW[p.a] != null ? { ...p, v: NEW[p.a] } : p));
  if (players.length !== s.data().players.length) throw new Error('catálogo cambiado');
  tx.update(catRef, { players });
});

for (const L of (await db.collection('leagues').get()).docs) {
  const ln = L.data().name, cm = clauseMultOf(L.data().rules || {});
  const stRef = L.ref.collection('market').doc('state'); const st = (await stRef.get()).data();
  console.log(`\n== Liga ${ln} (cláusula ×${cm})`);
  if (!st) { console.log('  sin mercado, nada que hacer'); continue; }
  for (const [a, v] of Object.entries(NEW)) console.log(`  valor ${N(a)}: ${E((st.values || {})[a] ?? byA[a].v)} → ${E(v)}`);
  if (GO) await db.runTransaction(async (tx) => {
    const s = await tx.get(stRef); const d = s.data(); const values = { ...(d.values || {}) }; const vh = { ...(d.vh || {}) };
    for (const [a, v] of Object.entries(NEW)) { values[a] = v; if (Array.isArray(vh[a]) && vh[a].length) vh[a] = [...vh[a].slice(0, -1), v]; }
    tx.update(stRef, { values, vh });
  });
  // cláusulas de los dueños (solo se suben)
  for (const m of (await L.ref.collection('members').get()).docs) {
    const d = m.data(); const sq = (d.squad || []).map(String);
    for (const [a, v] of Object.entries(NEW)) {
      if (!sq.includes(String(a))) continue;
      const cur = ((d.pm || {})[a] || {}).c, nc = r2(v * cm);
      if (cur == null) { console.log(`  dueño ${d.name} de ${N(a)}: sin cláusula guardada (será ${E(nc)} automáticamente)`); continue; }
      if (cur >= nc) { console.log(`  dueño ${d.name} de ${N(a)}: cláusula ${E(cur)} ya es mayor, no se toca`); continue; }
      console.log(`  dueño ${d.name} de ${N(a)}: cláusula ${E(cur)} → ${E(nc)}`);
      if (GO) await db.runTransaction(async (tx) => {
        const s = await tx.get(m.ref); const x = s.data();
        if (!(x.squad || []).map(String).includes(String(a))) throw new Error('el jugador ya no está en esa plantilla');
        const pm = { ...(x.pm || {}) }; pm[a] = { ...(pm[a] || {}), c: Math.max(nc, (pm[a] || {}).c || 0) };
        tx.update(m.ref, { pm, rev: (x.rev || 0) + 1 });
      });
    }
  }
  // pujas por debajo del precio nuevo
  for (const b of (await L.ref.collection('bids').get()).docs) {
    const x = b.data() || {};
    for (const [a, v] of Object.entries(NEW)) {
      const amt = (x.bids || {})[a]; if (amt == null || amt >= v) continue;
      const who = (await L.ref.collection('members').doc(b.id).get()).data()?.name || b.id;
      console.log(`  puja de ${who} por ${N(a)} (${E(amt)}) se anula y se le avisa`);
      if (GO) {
        await b.ref.update({ ['bids.' + a]: admin.firestore.FieldValue.delete() });
        await L.ref.collection('news').doc().set({ ts: Date.now(), k: 'mercado', to: b.id, a: Number(a), x: `Tu puja por ${N(a)} se ha anulado: su precio estaba mal y se ha corregido a ${E(v)}. No se te ha cobrado nada.` });
      }
    }
  }
}
console.log('\nFin.', GO ? 'Aplicado.' : 'Prueba terminada, no se ha escrito nada.');
