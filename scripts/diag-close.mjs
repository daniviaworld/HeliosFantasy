// SOLO LECTURA: cierre de una jornada (puntos de cada mánager, noticias recientes, liga de ligas). No escribe nada.
import admin from 'firebase-admin';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const R = +(process.env.NOMBRE || 16);
const T = (t) => new Date(t).toLocaleString('es-ES', { timeZone: 'Europe/Madrid', weekday: 'short', day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' });
for (const L of (await db.collection('leagues').get()).docs) {
  const d = L.data(); console.log(`\n== ${d.name} (${L.id}) · claves liga: ${Object.keys(d).join(',')}`);
  const rd = await L.ref.collection('rounds').doc(String(R)).get(); const el = (rd.data() || {}).elig || {};
  let s = 0, n = 0;
  for (const m of (await L.ref.collection('members').get()).docs) {
    const x = m.data(), e = el[m.id];
    const rp = (x.rp || {})[R];
    if (rp != null && R >= (x.r0 ?? 99)) { s += +rp; n++; }
    console.log(`  ${String(x.name).padEnd(16)} r0=${x.r0} rp${R}=${rp} tot=${x.tot} saldo=${x.cash} foto=${e ? (e.ok === false ? 'NO cumple (n=' + e.n + ')' : 'ok') : 'sin foto'}`);
  }
  console.log(`  media con rp: ${n ? (s / n).toFixed(2) : '-'} (${n} mánagers)`);
  const since = Date.now() - 6 * 3600e3;
  const nw = await L.ref.collection('news').where('ts', '>=', since).get();
  nw.docs.map((x) => x.data()).sort((a, b) => a.ts - b.ts).forEach((x) => console.log(`  noticia ${T(x.ts)} [${x.k}${x.to ? ' →' + x.to.slice(0, 5) : ''}] ${String(x.x).slice(0, 170)}`));
}
