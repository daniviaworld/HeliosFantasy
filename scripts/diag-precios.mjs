// SOLO LECTURA: precios del catálogo que no cuadran con el precio de Biwenger (posible jugador confundido en Transfermarkt). No escribe nada.
import admin from 'firebase-admin';
import fs from 'node:fs';
import { norm } from './lib.mjs';
import { makeTeamMap, makeMatcher } from './results-lib.mjs';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const cat = (await db.doc('catalog/main').get()).data(); const byA = {}; for (const p of cat.players) byA[p.a] = p;
const ps = (await db.doc('points/season').get()).data() || {};
const wanted = JSON.parse(fs.readFileSync(new URL('./laliga-teams.json', import.meta.url), 'utf8'));
const teamCode = makeTeamMap(wanted, cat.teams);
let aliases = {}; try { aliases = JSON.parse(fs.readFileSync(new URL('./aliases.json', import.meta.url), 'utf8')); } catch (e) {} delete aliases._ayuda;
const matcher = makeMatcher(cat.players, aliases);
const L = {}; for (const d of (await db.collection('leagues').get()).docs) { const st = (await d.ref.collection('market').doc('state').get()).data() || {}; L[d.data().name] = st.values || {}; }
const bj = await (await fetch('https://cf.biwenger.com/api/v2/competitions/la-liga/data?lang=es&score=5', { headers: { 'User-Agent': 'Mozilla/5.0', Accept: 'application/json' } })).json();
const bd = bj.data || bj, bt = bd.teams || {};
const fix = { racing: 'SAN', athletic: 'BIL', atletico: 'ATM', 'athletic club': 'BIL', 'atletico madrid': 'ATM', 'racing santander': 'SAN' };
const rows = [];
for (const p of Object.values(bd.players || {})) {
  if (!p || !p.price) continue; const tn = (bt[p.teamID] || {}).name || ''; const tc = teamCode(tn) || fix[norm(tn)] || ''; if (!tc) continue;
  const a = matcher(tc, [norm(p.name || '')], null); if (a == null || !byA[a] || byA[a].p === 'ENT') continue;
  rows.push({ a, bw: p.price / 1e6, v: byA[a].v, pts: (ps.pl[a] || {}).t ?? 0, bwp: p.points | 0 });
}
// en general, ¿cuánto vale un jugador en el catálogo por cada millón de Biwenger? (mediana)
const r = rows.map((x) => x.v / x.bw).sort((a, b) => a - b); const med = r[Math.floor(r.length / 2)];
console.log(`\n===== Jugadores comparados: ${rows.length} · mediana catálogo/Biwenger: ${med.toFixed(2)}`);
console.log('===== Precio del catálogo muy por debajo de lo normal según Biwenger (menos de una quinta parte de lo esperado)');
const bad = rows.filter((x) => x.bw >= 2 && x.v < med * x.bw / 5).sort((a, b) => (b.bw * med / b.v) - (a.bw * med / a.v));
for (const x of bad) console.log(`  ${byA[x.a].n} (${byA[x.a].t} ${byA[x.a].p}) · catálogo ${x.v} M · esperado ~${(x.bw * med).toFixed(1)} M · Biwenger ${x.bw.toFixed(1)} M · pts ${x.pts} · ${Object.entries(L).map(([n, v]) => n + ': ' + (v[x.a] ?? '-')).join(' · ')}`);
console.log(`  total: ${bad.length}`);
console.log('===== Precio del catálogo muy por encima (más de 5 veces lo esperado)');
for (const x of rows.filter((x) => x.v > med * Math.max(x.bw, 0.3) * 5 && x.v >= 3).sort((a, b) => b.v - a.v)) console.log(`  ${byA[x.a].n} (${byA[x.a].t} ${byA[x.a].p}) · catálogo ${x.v} M · esperado ~${(x.bw * med).toFixed(1)} M · Biwenger ${x.bw.toFixed(1)} M · pts ${x.pts}`);
