// Ajusta a mano la cláusula guardada (pm[a].c) de UN jugador en las ligas cuyo nombre contenga LIGA.
// Por defecto es solo prueba (DRY_RUN=1): enseña dueño, cláusula actual y la nueva sin escribir nada.
// No mueve dinero de nadie: solo cambia la cláusula. Sube rev para que ningún cliente la pise con datos viejos.
import admin from 'firebase-admin';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const DRY = !!process.env.DRY_RUN;
const QJ = (process.env.JUGADOR || '').toLowerCase().trim();
const QL = (process.env.LIGA || '').toLowerCase().trim();
const NEW = Math.round(parseFloat(String(process.env.CLAUSULA || '').replace(',', '.')) * 100) / 100;
if (!QJ || !(NEW > 0)) { console.log('Falta JUGADOR o CLAUSULA (en millones, p. ej. 102.92)'); process.exit(1); }
const cat = (await db.doc('catalog/main').get()).data();
const hits = cat.players.filter((p) => (p.n || '').toLowerCase().includes(QJ));
if (hits.length !== 1) { console.log('El nombre debe señalar a un solo jugador. Coinciden:', hits.map((p) => `${p.n} (${p.t})`).join(', ') || 'ninguno'); process.exit(1); }
const p = hits[0], a = String(p.a);
console.log(`Jugador: ${p.n} (a=${a}, ${p.t}) · cláusula nueva ${NEW} M · ${DRY ? 'SOLO PRUEBA, no se escribe nada' : 'SE APLICA'}`);
let n = 0;
for (const L of (await db.collection('leagues').get()).docs) {
  const ln = (L.data().name || '');
  if (QL && !ln.toLowerCase().includes(QL)) continue;
  for (const m of (await L.ref.collection('members').get()).docs) {
    const d = m.data();
    if (!(d.squad || []).map(String).includes(a)) continue;
    const cur = ((d.pm || {})[a] || {});
    console.log(`  Liga «${ln}» · dueño ${d.name || m.id} · cláusula guardada ${cur.c ?? '(sin guardar)'} M → ${NEW} M · protegido hasta ${cur.l ? new Date(cur.l).toLocaleString('es-ES', { timeZone: 'Europe/Madrid' }) : '-'}`);
    n++;
    if (DRY) continue;
    await db.runTransaction(async (tx) => {
      const s = await tx.get(m.ref); const x = s.data();
      if (!(x.squad || []).map(String).includes(a)) throw new Error('el jugador ya no está en esa plantilla');
      const pm = { ...(x.pm || {}) }; pm[a] = { ...(pm[a] || {}), c: NEW };
      tx.update(m.ref, { pm, rev: (x.rev || 0) + 1 });
    });
    console.log('    hecho');
  }
}
if (!n) console.log('Nadie tiene a ese jugador en esas ligas.');
