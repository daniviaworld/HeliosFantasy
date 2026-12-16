// SOLO LECTURA: sanciones guardadas (points/avail) frente a Biwenger, y detalle de jugadores por nombre. No escribe nada.
import admin from 'firebase-admin';
import { norm } from './lib.mjs';
import { parseBiwengerStatus, planBwSanctions, makeTeamMap, makeMatcher } from './results-lib.mjs';
import fs from 'node:fs';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const T = (t) => new Date(t).toLocaleString('es-ES', { timeZone: 'Europe/Madrid', weekday: 'short', day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' });
const cat = (await db.doc('catalog/main').get()).data(); const byA = {}; for (const p of cat.players) byA[p.a] = p;
const av = await db.doc('points/avail').get(); const A = av.data() || {};
console.log('points/avail escrito', T(av.updateTime.toMillis()), '· injAt', A.injAt ? T(A.injAt) : '-');
console.log('\nSANCIONADOS guardados:', Object.keys(A.sus || {}).length);
for (const [a, v] of Object.entries(A.sus || {})) console.log(`  ${byA[a] ? byA[a].n + ' (' + byA[a].t + ')' : a}: ${JSON.stringify(v)}`);
console.log('descartadas (waive):', JSON.stringify(A.waive || {}));
const inj = A.inj || {}; console.log('lesionados guardados:', Object.keys(inj).length);
// Biwenger
const H = { 'User-Agent': 'Mozilla/5.0', Accept: 'application/json' };
const r = await fetch('https://cf.biwenger.com/api/v2/competitions/la-liga/data?lang=es&score=5', { headers: H });
const j = await r.json(); const st = parseBiwengerStatus(j); const cnt = {};
for (const x of st) cnt[x.status] = (cnt[x.status] || 0) + 1;
console.log('\nBiwenger estados:', JSON.stringify(cnt));
const d = (j && j.data) || j || {};
const sanc = Object.values(d.players || {}).filter((p) => p && /sanction/i.test(String(p.status)));
console.log('Biwenger SANCIONADOS:', sanc.length);
for (const p of sanc) {
  const t = (d.teams || {})[p.teamID] || {}; const nm = norm(p.name || '');
  const hit = cat.players.filter((c) => norm(c.n) === nm || (norm(c.n).split(' ').pop() === nm.split(' ').pop() && norm(c.n)[0] === nm[0]));
  const ours = hit.filter((c) => (A.sus || {})[c.a]);
  console.log(`  ${p.name} (${t.name || '?'}) · statusInfo ${JSON.stringify(p.statusInfo || '')} · catálogo: ${hit.map((c) => c.n + ' ' + c.t + ' a=' + c.a).join(' | ') || 'NO'} · en nuestros sancionados: ${ours.length ? 'sí' : 'NO'}`);
}
// lo que añadiría el servidor (misma función que results.mjs)
{
  const wanted = JSON.parse(fs.readFileSync(new URL('./laliga-teams.json', import.meta.url), 'utf8'));
  const teamCode = makeTeamMap(wanted, cat.teams);
  let aliases = {}; try { aliases = JSON.parse(fs.readFileSync(new URL('./aliases.json', import.meta.url), 'utf8')); } catch (e) {} delete aliases._ayuda;
  const matcher = makeMatcher(cat.players, aliases);
  const compact = (await db.doc('catalog/fixtures').get()).data().matches || [];
  const bw = planBwSanctions({ bwJ: j, matches: compact, base: byA, players: cat.players, sus: A.sus || {}, teamCode, matcher });
  console.log('\nEL SERVIDOR AÑADIRÍA desde Biwenger:', Object.keys(bw.add).length);
  for (const [a, v] of Object.entries(bw.add)) console.log(`  ${byA[a].n} (${byA[a].t} ${byA[a].p}, a=${a}): ${JSON.stringify(v)}`);
  console.log('sin emparejar:', bw.miss.join(' | ') || 'ninguno');
}
// detalle por nombre
const ps = (await db.doc('points/season').get()).data() || {};
const stats = {}; (await db.collection('points').get()).forEach((x) => { const m = /^s(\d+)$/.exec(x.id); if (m) stats[m[1]] = (x.data() || {}).pl || {}; });
for (const q of (process.env.NOMBRE || 'primo').split(',').map((s) => norm(s.trim())).filter(Boolean)) {
  for (const p of cat.players.filter((c) => norm(c.n).includes(q))) {
    console.log(`\n### ${p.n} (a=${p.a}, ${p.t} ${p.p})${p.x ? ' NO DISPONIBLE' : ''} · sus: ${JSON.stringify((A.sus || {})[p.a] || null)} · inj: ${JSON.stringify(inj[p.a] || null)}`);
    console.log('  puntos:', Object.entries(((ps.pl || {})[p.a] || {}).j || {}).map(([r, v]) => `J${r}:${v}`).join(' '));
    for (const r of Object.keys(stats).sort((x, y) => x - y)) { const s = stats[r][p.a]; if (s) console.log(`  J${r} stats: ${JSON.stringify(s)}`); }
    const bw = Object.values(d.players || {}).filter((x) => x && norm(x.name || '').includes(q));
    for (const x of bw) console.log(`  Biwenger: ${x.name} status=${x.status} statusInfo=${JSON.stringify(x.statusInfo || '')}`);
  }
}
