// SOLO LECTURA: repite el cálculo de la Liga de ligas (leagueStats) con los datos reales y muestra cada paso. No escribe nada.
import admin from 'firebase-admin';
import { leagueStats, doneRounds, bornRound, bornAdjust } from './rounds-lib.mjs';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const cat = (await db.doc('catalog/main').get()).data(); const byApi = {}; for (const p of cat.players) byApi[p.a] = p;
const compact = (await db.doc('catalog/fixtures').get()).data().matches || [];
const season = (await db.doc('points/season').get()).data() || {};
const liveM = ((await db.doc('points/live').get()).data() || {}).m || {};
const dn = new Set(doneRounds(compact));
const lastDone = Math.max(0, ...dn), st = [...new Set(compact.filter((m) => !m.adv && (m.st === 'in' || m.st === 'post') && m.r != null && m.r > lastDone && !dn.has(m.r)).map((m) => m.r))].sort((a, b) => a - b);
console.log('jornadas terminadas', [...dn].join(','), '· en juego', st.join(','));
let LLIVE = null;
if (st.length) { const r = st[0], pl = {}, coach = {}; for (const x of Object.values(liveM)) if (x.r === r) { Object.assign(pl, x.pl || {}); Object.assign(coach, x.coach || {}); } LLIVE = { r, pl, coach }; }
console.log('LLIVE', LLIVE && { r: LLIVE.r, pl: Object.keys(LLIVE.pl).length, coach: LLIVE.coach });
for (const L of (await db.collection('leagues').get()).docs) {
  const rules = L.data().rules || {};
  const members0 = {}; (await L.ref.collection('members').get()).forEach((d) => { members0[d.id] = d.data(); });
  const ca = L.data().createdAt, born = ca ? (typeof ca.toMillis === 'function' ? ca.toMillis() : (+ca || 0)) : 0;
  const br = bornRound(compact, born), members = bornAdjust(members0, br);
  const snaps = {}; (await L.ref.collection('rounds').get()).forEach((d) => { if (/^\d+$/.test(d.id)) snaps[+d.id] = (d.data() || {}).elig || {}; });
  console.log(`\n== ${L.data().name} (${L.id}) · br ${br} · mánagers ${Object.keys(members).length} · fotos ${Object.keys(snaps).join(',')} · foto16 ${Object.keys(snaps[16] || {}).length}`);
  for (const [uid, m] of Object.entries(members)) console.log(`  ${m.name} r0=${m.r0} rp16=${(m.rp || {})[16]} foto16=${!!(snaps[16] || {})[uid]}`);
  try { const s = leagueStats({ members, matches: compact, snaps, season, base: byApi, capOn: !!rules.cap, live: LLIVE, br }); console.log('  resultado', JSON.stringify(s)); }
  catch (e) { console.log('  ERROR', e.stack); }
}
