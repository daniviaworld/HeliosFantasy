// Vista previa de SOLO LECTURA de la economía: primas de cada liga, valores actuales frente a los precios de Fantasy
// (Biwenger fantasyPrice), valor de cada plantilla antes y después, y posiciones distintas. No escribe nada.
import admin from 'firebase-admin';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const H = { 'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/124 Safari/537.36', Accept: 'application/json' };
const bw = await (await fetch('https://cf.biwenger.com/api/v2/competitions/la-liga/data?lang=es&score=5', { headers: H })).json();
const B = {}; for (const p of Object.values(bw.data.players)) B[p.id] = p;
const cat = (await db.doc('catalog/main').get()).data();
const POS = ['', 'POR', 'DEF', 'MED', 'DEL', 'ENT'];
const m = (x) => (Math.round(x * 100) / 100).toLocaleString('es-ES') + ' M';
let withB = 0, withF = 0; const ratios = [], posDiff = [], big = [];
const fpr = {};
for (const p of cat.players) {
  if (!p.b || p.x) continue; withB++;
  const b = B[p.b]; if (!b) continue;
  if (b.fantasyPrice > 0 && p.p !== 'ENT') { withF++; const f = b.fantasyPrice / 1e6; fpr[p.a] = f; ratios.push(f / (p.v || 0.01)); big.push({ n: p.n, t: p.t, p: p.p, v: p.v, f }); }
  const bp = POS[b.position]; if (bp && bp !== p.p && p.p !== 'ENT') posDiff.push(`${p.n} (${p.t}): ${p.p} → ${bp}`);
}
ratios.sort((a, b) => a - b);
const q = (k) => ratios[Math.floor(ratios.length * k)];
console.log(`Catálogo: ${cat.players.length} fichas · con Biwenger ${withB} · con precio de Fantasy ${withF}`);
console.log(`Precio Fantasy / valor Helios: mediana ×${q(0.5).toFixed(2)} · p10 ×${q(0.1).toFixed(2)} · p90 ×${q(0.9).toFixed(2)}`);
const sumV = big.reduce((a, x) => a + x.v, 0), sumF = big.reduce((a, x) => a + x.f, 0);
console.log(`Suma de valores: Helios ${m(sumV)} · Fantasy ${m(sumF)} (×${(sumF / sumV).toFixed(2)})`);
big.sort((a, b) => b.f - a.f);
console.log('\nLOS 25 MÁS CAROS EN FANTASY (Helios → Fantasy):'); for (const x of big.slice(0, 25)) console.log(`  ${x.n} (${x.t} ${x.p}): ${m(x.v)} → ${m(x.f)}`);
const ch = big.map((x) => ({ ...x, r: x.f / x.v })).sort((a, b) => b.r - a.r);
console.log('\nLOS QUE MÁS SUBIRÍAN (proporción):'); for (const x of ch.slice(0, 15)) console.log(`  ${x.n} (${x.t}): ${m(x.v)} → ${m(x.f)} ×${x.r.toFixed(1)}`);
console.log('\nLOS QUE MÁS BAJARÍAN (proporción):'); for (const x of ch.slice(-15)) console.log(`  ${x.n} (${x.t}): ${m(x.v)} → ${m(x.f)} ×${x.r.toFixed(2)}`);
console.log(`\nPOSICIÓN DISTINTA (${posDiff.length}):`); for (const s of posDiff) console.log('  ' + s);
const byA = {}; for (const p of cat.players) byA[p.a] = p;
const leagues = await db.collection('leagues').get();
for (const L of leagues.docs) {
  const d = L.data(), R = d.rules || {};
  const st = (await L.ref.collection('market').doc('state').get()).data() || {};
  const vals = st.values || {};
  console.log(`\n== LIGA ${d.name} · prima ${R.bonus ?? '-'} M/punto · 11 ideal ${R.ideal ?? '-'} · presupuesto ${R.budget ?? '-'} · valores propios de la liga: ${Object.keys(vals).length}`);
  const mem = await L.ref.collection('members').get();
  for (const doc of mem.docs) {
    const x = doc.data(); const sq = (x.squad || []).map(String);
    let now = 0, fan = 0, nf = 0;
    for (const a of sq) { const v = vals[a] != null ? +vals[a] : (byA[a] ? byA[a].v : 0); now += v; if (fpr[a] != null) fan += fpr[a]; else { fan += v; nf++; } }
    console.log(`  ${x.name || doc.id}: saldo ${m(+x.cash || 0)} · plantilla ${sq.length} · valor ahora ${m(now)} → con Fantasy ${m(fan)}${nf ? ` (${nf} sin precio Fantasy)` : ''} · puntos ${x.tot ?? '-'}`);
  }
}
process.exit(0);
