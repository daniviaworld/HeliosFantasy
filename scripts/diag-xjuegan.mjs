// SOLO LECTURA: jugadores marcados «No disponible» (x) que en realidad están jugando en LaLiga (minutos en J14+ o en directo). No escribe nada.
import admin from 'firebase-admin';
import { norm } from './lib.mjs';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const cat = (await db.doc('catalog/main').get()).data(); const byA = {}; for (const p of cat.players) byA[p.a] = p;
const ps = (await db.doc('points/season').get()).data() || {};
const lv = (await db.doc('points/live').get()).data() || {};
const S = {}; for (const r of [14, 15, 16]) S[r] = ((await db.doc('points/s' + r).get()).data() || {}).pl || {};
const lvMin = {}; for (const m of Object.values(lv.m || {})) for (const [a, st] of Object.entries(m.st || {})) lvMin[a] = (lvMin[a] || 0) + (st[0] | 0);
const bj = await (await fetch('https://cf.biwenger.com/api/v2/competitions/la-liga/data?lang=es&score=5', { headers: { 'User-Agent': 'Mozilla/5.0', Accept: 'application/json' } })).json();
const bd = bj.data || bj, bt = bd.teams || {};
const own = {}; for (const L of (await db.collection('leagues').get()).docs) for (const d of (await L.ref.collection('members').get()).docs) { const m = d.data(); for (const a of m.squad || []) (own[a] = own[a] || []).push(`${L.data().name.split(' ')[0]}:${m.name}${['POR','DEF','MED','DEL'].some((q) => ((m.lineup || {})[q] || []).map(String).includes(String(a))) ? '(titular)' : ''}`); }
console.log('\n===== Marcados No disponible que juegan');
let n = 0;
for (const p of cat.players.filter((p) => p.x && p.p !== 'ENT')) {
  const mins = [14, 15, 16].map((r) => (S[r][p.a] || [])[0] | 0); const l = lvMin[p.a] || 0;
  const j = (ps.pl[p.a] || {}).j || {}; const rec = Object.keys(j).filter((r) => +r >= 12 && +r < 23);
  if (!mins.some((x) => x > 0) && !l && !rec.length) continue;
  n++;
  const last = norm(p.n).split(' ').pop();
  const bw = Object.values(bd.players || {}).filter((b) => b && last.length > 2 && norm(b.name || '').includes(last)).map((b) => `${b.name} (${(bt[b.teamID] || {}).name || 'sin equipo'}) id=${b.id}`).slice(0, 4);
  console.log(`  ${p.n} (${p.t} ${p.p}) a=${p.a} · minutos J14/J15/J16 ${mins.join('/')} · J17 en directo ${l}' · puntos ${rec.map((r) => 'J' + r + ':' + j[r]).join(' ') || '-'} · dueños ${(own[p.a] || []).join(', ') || 'nadie'} · Biwenger parecidos: ${bw.join(' | ') || 'ninguno'}`);
}
console.log('  total:', n);
