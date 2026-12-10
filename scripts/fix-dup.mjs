// Repara un traspaso que se quedó a medias: el jugador está en la plantilla del comprador y TAMBIÉN en la del vendedor
// (un móvil del vendedor guardó su ficha antigua encima justo después del clausulazo u oferta).
// Sin JUGADOR: solo lista los jugadores repetidos en dos plantillas de cada liga y sus traspasos registrados.
// Con JUGADOR + VENDEDOR: quita el jugador al vendedor y le abona lo que se pagó (el último traspaso registrado de ese
// jugador con ese vendedor). DRY_RUN=1 (por defecto en el workflow): no escribe nada.
import admin from 'firebase-admin';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const DRY = !!process.env.DRY_RUN;
const QJ = (process.env.JUGADOR || '').toLowerCase().trim(), QV = (process.env.VENDEDOR || '').toLowerCase().trim(), QL = (process.env.LIGA || '').toLowerCase().trim();
const r2 = (x) => Math.round(x * 100) / 100;
const cat = (await db.doc('catalog/main').get()).data();
const byA = {}; for (const p of cat.players) byA[String(p.a)] = p;
const nm = (a) => (byA[String(a)] ? byA[String(a)].n : '¿' + a + '?');
const when = (t) => new Date(t).toLocaleString('es-ES', { timeZone: 'Europe/Madrid' });
console.log(DRY ? 'SOLO PRUEBA: no se escribe nada' : 'SE APLICA');
for (const L of (await db.collection('leagues').get()).docs) {
  const ln = L.data().name || L.id;
  if (QL && !ln.toLowerCase().includes(QL)) continue;
  const mem = (await L.ref.collection('members').get()).docs.map((d) => ({ id: d.id, ref: d.ref, ...d.data() }));
  const own = {}; for (const m of mem) for (const a of [...new Set((m.squad || []).map(String))]) (own[a] = own[a] || []).push(m);
  const dups = Object.entries(own).filter(([, ms]) => ms.length > 1);
  console.log(`\n== ${ln}: ${dups.length} jugador(es) en dos plantillas`);
  const news = (await L.ref.collection('news').orderBy('ts', 'desc').limit(400).get()).docs.map((d) => d.data()).filter((n) => n.tr);
  const nameOf = (uid) => (mem.find((m) => m.id === uid) || {}).name || uid;
  for (const [a, ms] of dups) {
    console.log(`  ${nm(a)} (a=${a}) lo tienen: ${ms.map((m) => `${m.name} (saldo ${m.cash}, rev ${m.rev})`).join(' y ')}`);
    for (const n of news.filter((x) => String(x.a) === a).slice(0, 3)) console.log(`    traspaso ${when(n.ts)}: de ${n.tr.f ? nameOf(n.tr.f) : 'la liga'} a ${n.tr.t ? nameOf(n.tr.t) : 'la liga'} por ${n.tr.p} M (${n.tr.k || '-'})`);
    if (!QJ || !nm(a).toLowerCase().includes(QJ)) continue;
    const seller = ms.find((m) => (m.name || '').toLowerCase().includes(QV));
    if (!QV || !seller) { console.log('    falta VENDEDOR o no coincide con ninguno de los dos'); continue; }
    const t = news.find((x) => String(x.a) === a && x.tr.f === seller.id && ms.some((m) => m.id === x.tr.t && m.id !== seller.id));
    if (!t) { console.log('    no hay traspaso registrado de ese vendedor a otro de los dueños: no se toca'); continue; }
    const price = r2(Number(t.tr.p) || 0);
    console.log(`    → a ${seller.name}: quitar a ${nm(a)} y abonar ${price} M (saldo ${seller.cash} → ${r2(seller.cash + price)})`);
    if (DRY) continue;
    await db.runTransaction(async (tx) => {
      const s = (await tx.get(seller.ref)).data();
      if (!(s.squad || []).map(String).includes(a)) throw new Error('ya no lo tiene: nada que hacer');
      const lineup = {}; for (const [k, v] of Object.entries(s.lineup || {})) lineup[k] = (v || []).map((x) => (x != null && String(x) === a ? null : x));
      const strip = (o) => { const c = { ...(o || {}) }; delete c[a]; return c; };
      const squad = (s.squad || []).filter((x) => String(x) !== a);
      const up = { squad, lineup, role: strip(s.role), selling: strip(s.selling), pm: strip(s.pm), cash: r2((s.cash || 0) + price), pl: squad.length, rev: (s.rev || 0) + 1 };
      if (s.cap != null && String(s.cap) === a) up.cap = null;
      if (s.coach != null && String(s.coach) === a) up.coach = squad.find((x) => x < 0) ?? null;
      const was = Object.values(s.lineup || {}).some((v) => (v || []).map(String).includes(a));
      if (was) up.saved = false;
      tx.update(seller.ref, up);
    });
    console.log('    hecho');
  }
}
