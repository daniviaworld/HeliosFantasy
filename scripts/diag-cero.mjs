// SOLO LECTURA: jugadores con puntos en una jornada sin haber jugado (0 minutos) y mánagers a los que les contaron. No escribe nada.
import admin from 'firebase-admin';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const R = +(process.env.NOMBRE || 16);
const cat = (await db.doc('catalog/main').get()).data(); const byA = {}; for (const p of cat.players) byA[p.a] = p;
const ps = (await db.doc('points/season').get()).data() || {};
const s = ((await db.doc('points/s' + R).get()).data() || {}).pl || {};
const zero = Object.entries(s).filter(([, a]) => (a[0] | 0) === 0);
console.log(`J${R}: ${zero.length} jugadores con 0 minutos en el desglose`);
const bad = {};
for (const [a, st] of zero) { const pt = (((ps.pl || {})[a] || {}).j || {})[R]; bad[a] = pt; console.log(`  ${byA[a] ? byA[a].n + ' ' + byA[a].t + ' ' + byA[a].p : a} · puntos guardados ${pt} · amarillas ${st[5]} rojas ${st[6]} encajados ${st[11]}`); }
for (const L of (await db.collection('leagues').get()).docs) {
  const el = ((await L.ref.collection('rounds').doc(String(R)).get()).data() || {}).elig || {};
  const mem = {}; (await L.ref.collection('members').get()).forEach((d) => { mem[d.id] = d.data(); });
  for (const [uid, e] of Object.entries(el)) {
    const lu = Object.values(e.lu || {}).flat().map(String), bn = (e.bn || []).map(String);
    for (const a of Object.keys(bad)) {
      const where = lu.includes(String(a)) ? 'TITULAR' + (String(e.cp) === String(a) ? ' (capitán)' : '') : bn.includes(String(a)) ? 'banquillo pos ' + bn.indexOf(String(a)) : null;
      if (where) console.log(`  ${L.data().name}: ${mem[uid] && mem[uid].name} tenía a ${byA[a] && byA[a].n} de ${where} · ok:${e.ok} · rp${R}=${(mem[uid].rp || {})[R]}`);
    }
  }
}
