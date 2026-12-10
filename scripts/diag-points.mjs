// SOLO LECTURA: compara, jugador a jugador y jornada a jornada, los puntos guardados (points/season) con la suma del
// desglose que enseñan la web y la app (calculado desde points/s{r} con la posición ACTUAL del catálogo), y con la
// posición antigua (copia del catálogo antes del cambio de posiciones). NOMBRE: además, detalle de ese jugador.
import admin from 'firebase-admin';
import { FORMULA, fantasyRows, statObj } from './results-lib.mjs';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const Q = (process.env.NOMBRE || '').toLowerCase();
const cat = (await db.doc('catalog/main').get()).data();
const old = (await db.doc('catalog/backup-202612072252').get()).data() || {};
const posNow = {}, posOld = {}, name = {};
for (const p of cat.players) { posNow[p.a] = p.p; name[p.a] = `${p.n} (${p.t})`; }
for (const p of old.players || []) posOld[p.a] = p.p;
const ps = (await db.doc('points/season').get()).data() || {};
const sdocs = {}; for (const d of (await db.collection('points').get()).docs) { const m = /^s(\d+)$/.exec(d.id); if (m) sdocs[m[1]] = (d.data() || {}).pl || {}; }
// misma suma que breakdownHtml (web) para jornadas antiguas; para las nuevas, la de Fantasy
const legacy = (st, pos) => {
  const g = FORMULA.goal[pos] || 0, min = st[0] || 0, cs = st[8] && min > 60 && (pos === 'POR' || pos === 'DEF');
  let t = (min > 60 ? 2 : 0) + st[1] * g + st[2] * 3 + (cs ? 4 : 0) + st[3] * 3 - st[4] * 2 - st[5] - st[6] * 3 - st[7] * 2;
  if (st.length > 9) t += (st[9] || 0) + (st[10] || 0);
  return t;
};
const sumOf = (st, pos) => (st[12] === 3 ? fantasyRows(statObj(st), pos).reduce((a, r) => a + r[2], 0) : legacy(st, pos));
let tot = 0, bad = 0, byOld = 0, noSt = 0; const ex = [], perR = {};
for (const [a, e] of Object.entries(ps.pl || {})) {
  for (const [r, pts] of Object.entries(e.j || {})) {
    const st = (sdocs[r] || {})[a];
    if (!st) { if (pts) noSt++; continue; }
    tot++;
    const now = sumOf(st, posNow[a] || 'MED');
    if (now === pts) continue;
    bad++; perR[r] = (perR[r] || 0) + 1;
    const o = posOld[a] && posOld[a] !== posNow[a] ? sumOf(st, posOld[a]) : null;
    if (o === pts) byOld++;
    ex.push(`J${r} ${name[a] || a}: guardado ${pts} · desglose ${now} (${posNow[a]})${o != null ? ` · con posición antigua ${posOld[a]}: ${o}` : ''} · stats ${JSON.stringify(st)}`);
  }
}
console.log(`Filas comparadas: ${tot} · NO cuadran: ${bad} (explicadas por el cambio de posición: ${byOld}) · con puntos y sin desglose: ${noSt}`);
console.log('No cuadran por jornada:', JSON.stringify(perR));
console.log(ex.slice(0, 80).join('\n'));
if (Q) for (const [a, e] of Object.entries(ps.pl || {})) if ((name[a] || '').toLowerCase().includes(Q)) {
  console.log(`\n### ${name[a]} a=${a} pos ahora ${posNow[a]} · antes ${posOld[a]} · total ${e.t}`);
  for (const [r, pts] of Object.entries(e.j || {})) console.log(`  J${r}: guardado ${pts} · stats ${JSON.stringify((sdocs[r] || {})[a] || null)}`);
}
