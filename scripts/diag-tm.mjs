// SOLO LECTURA: precio de referencia (Biwenger) de los jugadores con precio confundido y las pujas que hay por ellos. No escribe nada.
import admin from 'firebase-admin';
import { norm } from './lib.mjs';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const cat = (await db.doc('catalog/main').get()).data(); const byA = {}; for (const p of cat.players) byA[p.a] = p;
const tgt = cat.players.filter((p) => /baena|lee kang|giuliano simeone|pablo barrios|fortu|dituro/i.test(norm(p.n)) || /fortuño/i.test(p.n));
console.log('\n===== Jugadores', tgt.map((p) => `${p.n} a=${p.a} ${p.t} ${p.p} base ${p.v}`).join(' | '));
const bj = await (await fetch('https://cf.biwenger.com/api/v2/competitions/la-liga/data?lang=es&score=5', { headers: { 'User-Agent': 'Mozilla/5.0', Accept: 'application/json' } })).json();
const bd = bj.data || bj, bt = bd.teams || {};
for (const q of ['baena', 'kang', 'simeone', 'barrios', 'fortuno', 'dituro']) console.log(`  Biwenger ${q}: ` + Object.values(bd.players || {}).filter((p) => p && norm(p.name || '').includes(q)).map((p) => `${p.name} (${(bt[p.teamID] || {}).name}) ${(p.price / 1e6).toFixed(2)} M · ${p.points} pts`).join(' | '));
const ids = tgt.map((p) => String(p.a));
console.log('\n===== Pujas actuales por estos jugadores');
for (const L of (await db.collection('leagues').get()).docs) {
  const st = (await L.ref.collection('market').doc('state').get()).data() || {};
  const mem = {}; (await L.ref.collection('members').get()).forEach((d) => { mem[d.id] = d.data().name; });
  console.log(`  ${L.data().name} · ronda de mercado ${st.round} · campos de estado: ${Object.keys(st).join(',')} · ${Object.entries(st).filter(([k, v]) => typeof v === 'number' && v > 1e12).map(([k, v]) => k + '=' + new Date(v).toISOString()).join(' ')}`);
  for (const d of (await L.ref.collection('bids').get()).docs) { const x = d.data() || {}; for (const [a, v] of Object.entries(x.bids || {})) if (ids.includes(String(a))) console.log(`    ${mem[d.id] || d.id} puja ${v} M por ${byA[a] ? byA[a].n : a} · ronda de la puja ${x.round} ${x.round == null || x.round === st.round ? '(válida)' : '(vieja)'}`); }
}
