// Quita «No disponible» a los jugadores de disponibles-manuales.json y junta J. Louis-Jean con su ficha duplicada «Johaneko».
// Por defecto es solo prueba: enseña cada cambio sin escribir nada. Con APLICAR=si lo aplica. No toca dinero, plantillas ni puntos.
import admin from 'firebase-admin';
import fs from 'node:fs';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const GO = String(process.env.APLICAR || '').toLowerCase() === 'si';
const man = JSON.parse(fs.readFileSync(new URL('./disponibles-manuales.json', import.meta.url), 'utf8')); delete man._ayuda;
const LJ = '344838', JOH = '10043171';
console.log(GO ? '*** SE APLICA ***' : '*** SOLO PRUEBA: no se escribe nada ***');
const ref = db.doc('catalog/main');
const cat = (await ref.get()).data(); const byA = {}; for (const p of cat.players) byA[String(p.a)] = p;
for (const a of [...Object.keys(man), LJ, JOH]) if (!byA[a]) { console.log('No existe en el catálogo:', a, '→ no se hace nada'); process.exit(1); }
// ¿Johaneko lo tiene alguien o está en el mercado?
let johBusy = [];
for (const L of (await db.collection('leagues').get()).docs) {
  for (const d of (await L.ref.collection('members').get()).docs) if ((d.data().squad || []).map(String).includes(JOH)) johBusy.push(L.data().name + ':' + d.data().name);
  const st = (await L.ref.collection('market').doc('state').get()).data() || {};
  if ((st.listings || []).some((x) => String(x.a ?? x) === JOH)) johBusy.push(L.data().name + ': en el mercado');
}
console.log('\n== Quitar «No disponible»');
for (const a of Object.keys(man)) console.log(`  ${byA[a].n} (${byA[a].t} ${byA[a].p}) a=${a} · ahora x=${byA[a].x ?? '-'} → disponible`);
console.log('\n== Juntar Louis-Jean y Johaneko');
console.log(`  ${byA[LJ].n} (${byA[LJ].t}) a=${LJ} · x=${byA[LJ].x ?? '-'} b=${byA[LJ].b ?? '-'} → disponible, b=${byA[JOH].b}`);
if (johBusy.length) console.log(`  Johaneko lo tiene/está en: ${johBusy.join(', ')} → NO se marca como no disponible (se queda como está)`);
else console.log(`  ${byA[JOH].n} (${byA[JOH].t}) a=${JOH} · b=${byA[JOH].b} → No disponible, sin b (nadie lo tiene)`);
if (GO) {
  await db.runTransaction(async (tx) => {
    const s = await tx.get(ref); const ps = s.data().players; const bJ = (ps.find((p) => String(p.a) === JOH) || {}).b;
    const out = ps.map((p) => {
      const a = String(p.a);
      if (man[a] != null) { const q = { ...p }; delete q.x; return q; }
      if (a === LJ && !johBusy.length) { const q = { ...p, b: bJ }; delete q.x; return q; }
      if (a === JOH && !johBusy.length) { const q = { ...p, x: 1 }; delete q.b; return q; }
      return p;
    });
    if (out.length !== ps.length) throw new Error('catálogo cambiado');
    tx.update(ref, { players: out });
  });
  const c2 = (await ref.get()).data(); const b2 = {}; for (const p of c2.players) b2[String(p.a)] = p;
  console.log('\n== Comprobación tras guardar');
  for (const a of [...Object.keys(man), LJ, JOH]) console.log(`  ${b2[a].n}: x=${b2[a].x ?? '-'} b=${b2[a].b ?? '-'}`);
  console.log('  jugadores en el catálogo:', c2.players.length, '(antes', cat.players.length + ')');
}
console.log('\nFin.', GO ? 'Aplicado.' : 'Prueba terminada, no se ha escrito nada.');
