// SOLO LECTURA: auditoría de datos (puntos, emparejamientos, catálogo, lesiones, alineaciones). No escribe nada.
import admin from 'firebase-admin';
import fs from 'node:fs';
import { norm } from './lib.mjs';
import { parseBiwengerStatus, makeTeamMap, makeMatcher, V3_FROM } from './results-lib.mjs';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const cat = (await db.doc('catalog/main').get()).data(); const byA = {}; for (const p of cat.players) byA[p.a] = p;
const N = (a) => byA[a] ? `${byA[a].n} (${byA[a].t} ${byA[a].p}${byA[a].x ? ' NO DISP' : ''})` : a;
const fx = (await db.doc('catalog/fixtures').get()).data() || {}; const ms = fx.matches || [];
const ps = (await db.doc('points/season').get()).data() || {}; const PL = ps.pl || {};
const stats = {}; for (const d of (await db.collection('points').get()).docs) { const m = /^s(\d+)$/.exec(d.id); if (m) stats[+m[1]] = (d.data() || {}).pl || {}; }
const av = (await db.doc('points/avail').get()).data() || {};
const H = (t) => console.log('\n===== ' + t);

H('1. Puntos y desglose que no casan (J>=16)');
for (const r of Object.keys(stats).map(Number).filter((r) => r >= V3_FROM)) {
  for (const [a, st] of Object.entries(stats[r])) { const j = (PL[a] || {}).j || {}; if ((st[0] | 0) > 0 && j[r] == null) console.log(`  J${r} ${N(a)}: jugó ${st[0]}' pero sin puntos`); }
  for (const [a, e] of Object.entries(PL)) if ((e.j || {})[r] != null && !stats[r][a]) console.log(`  J${r} ${N(a)}: ${e.j[r]} pts sin desglose`);
}
H('2. Goles encajados sospechosos (J>=16): POR/DEF que no jugaron todo y cargan con todos los goles del equipo');
for (const r of Object.keys(stats).map(Number).filter((r) => r >= V3_FROM)) for (const [a, st] of Object.entries(stats[r])) {
  const p = byA[a]; if (!p || (st[11] | 0) === 0) continue; const min = st[0] | 0;
  const m = ms.find((x) => x.r === r && (x.h === p.t || x.a === p.t)); if (!m) continue; const tc = m.h === p.t ? m.as : m.hs;
  if (min > 0 && min < 80 && (st[11] | 0) >= tc && tc >= 2) console.log(`  J${r} ${N(a)}: ${min}' y ${st[11]} encajados (su equipo encajó ${tc})`);
}
H('3. Catálogo: duplicados por nombre y equipo');
const seen = {}; for (const p of cat.players) { const k = norm(p.n) + '|' + p.t; (seen[k] = seen[k] || []).push(p); }
for (const v of Object.values(seen)) if (v.length > 1) console.log('  ' + v.map((p) => `${p.n} ${p.t} ${p.p} a=${p.a}${p.x ? ' NO DISP' : ''}`).join(' | '));
const sl = {}; for (const p of cat.players.filter((p) => !p.x && p.p !== 'ENT')) { const k = norm(p.n).split(' ').pop() + '|' + p.t; (sl[k] = sl[k] || []).push(p); }
for (const v of Object.values(sl)) if (v.length > 1 && v.some((p) => +p.a >= 1e7) && v.some((p) => +p.a < 1e7)) console.log('  mismo apellido, uno de Biwenger y otro de API: ' + v.map((p) => `${p.n} a=${p.a} pts=${(PL[p.a] || {}).t ?? '-'}`).join(' | '));

// Biwenger
const bj = await (await fetch('https://cf.biwenger.com/api/v2/competitions/la-liga/data?lang=es&score=5', { headers: { 'User-Agent': 'Mozilla/5.0', Accept: 'application/json' } })).json();
const bd = bj.data || bj, bt = bd.teams || {};
const wanted = JSON.parse(fs.readFileSync(new URL('./laliga-teams.json', import.meta.url), 'utf8'));
const teamCode = makeTeamMap(wanted, cat.teams);
let aliases = {}; try { aliases = JSON.parse(fs.readFileSync(new URL('./aliases.json', import.meta.url), 'utf8')); } catch (e) {} delete aliases._ayuda;
const matcher = makeMatcher(cat.players, aliases);
const fix = { racing: 'SAN', athletic: 'BIL', atletico: 'ATM', 'athletic club': 'BIL', 'atletico madrid': 'ATM', 'racing santander': 'SAN' };
const bw = [];
for (const p of Object.values(bd.players || {})) { if (!p) continue; const tn = (bt[p.teamID] || {}).name || ''; const tc = teamCode(tn) || fix[norm(tn)] || ''; bw.push({ p, tn, tc, api: tc ? matcher(tc, [norm(p.name || '')], null) : null }); }

H('4. Jugadores de Biwenger con puntos esta temporada que NO emparejan con nuestro catálogo (como Reque/Brugui)');
for (const x of bw) if (x.api == null && (x.p.points | 0) !== 0 && x.tc) {
  const nn = norm(x.p.name || ''); const c = cat.players.filter((c) => c.t === x.tc && c.p !== 'ENT' && (nn.includes(norm(c.n)) || norm(c.n).includes(nn) || norm(c.n).split(' ').pop() === nn.split(' ').pop()));
  console.log(`  ${x.p.name} (${x.tn}) · Biwenger ${x.p.points} pts · candidatos: ${c.map((c) => c.n + ' a=' + c.a + ' pts=' + ((PL[c.a] || {}).t ?? '-')).join(' | ') || 'ninguno'}`);
}
H('5. Emparejados con Biwenger: muchos puntos allí y ninguno aquí (posible emparejamiento roto)');
for (const x of bw) if (x.api != null && (x.p.points | 0) >= 15 && !Object.keys((PL[x.api] || {}).j || {}).length) console.log(`  ${x.p.name} (${x.tn}) → ${N(x.api)} · Biwenger ${x.p.points} pts, aquí 0 jornadas`);
H('6. Equipo distinto en Biwenger y en el catálogo (fichajes)');
for (const x of bw) if (x.api != null && byA[x.api] && x.tc && byA[x.api].t !== x.tc) console.log(`  ${N(x.api)} → en Biwenger está en ${x.tn}`);
H('7. Lesionados según Biwenger que no tenemos (y al revés)');
const inj = av.inj || {};
for (const x of bw) { const s = String(x.p.status || '').toLowerCase(); if (x.api != null && (s === 'injured' || s === 'doubt') && !inj[x.api]) console.log(`  falta: ${N(x.api)} · Biwenger ${s} ${typeof x.p.statusInfo === 'string' ? x.p.statusInfo : ''}`); }
for (const a of Object.keys(inj)) { const x = bw.find((y) => String(y.api) === String(a)); if (x && String(x.p.status).toLowerCase() === 'ok') console.log(`  sobra?: ${N(a)} · nuestro: ${inj[a].s} ${inj[a].n || ''} · Biwenger: ok`); }
H('8. No disponibles (x) que Biwenger tiene en un equipo de LaLiga');
for (const x of bw) if (x.api != null && byA[x.api] && byA[x.api].x) console.log(`  ${N(x.api)} · Biwenger: ${x.tn}`);

H('9. Alineaciones (foto de la última jornada) con ids que no están en el catálogo');
const last = Math.max(...Object.keys(stats).map(Number).filter((r) => r < 23));
for (const L of (await db.collection('leagues').get()).docs) {
  const mem = {}; (await L.ref.collection('members').get()).forEach((d) => { mem[d.id] = d.data(); });
  for (const [uid, m] of Object.entries(mem)) {
    for (const a of (m.squad || [])) if (!byA[a]) console.log(`  ${L.data().name} · ${m.name}: jugador ${a} de su plantilla no está en el catálogo`);
    for (const q of ['POR', 'DEF', 'MED', 'DEL']) for (const a of ((m.lineup || {})[q] || [])) if (a != null && !(m.squad || []).map(String).includes(String(a))) console.log(`  ${L.data().name} · ${m.name}: alineado ${N(a)} que no está en su plantilla`);
    if (m.coach != null && !(m.squad || []).map(String).includes(String(m.coach))) console.log(`  ${L.data().name} · ${m.name}: entrenador ${N(m.coach)} que no está en su plantilla`);
  }
}
H('10. Entrenadores: puntos de entrenador por equipo en las últimas jornadas');
const co = ps.coach || {}; for (const r of [last - 1, last]) { const miss = ms.filter((m) => m.r === r && m.st === 'post' && !m.adv).flatMap((m) => [m.h, m.a]).filter((t) => (co[t] || {}).j?.[r] == null); console.log(`  J${r}: equipos sin puntos de entrenador: ${miss.join(', ') || 'ninguno'}`); }
H('11. Jornadas sin cerrar con partidos aplazados');
for (const r of [...new Set(ms.map((m) => m.r))].sort((a, b) => a - b)) { const pend = ms.filter((m) => m.r === r && m.st !== 'post'); const anyPost = ms.some((m) => m.r === r && m.st === 'post'); if (anyPost && pend.length && r < last) console.log(`  J${r}: ${pend.map((m) => m.h + '-' + m.a + ' [' + m.st + '] ' + m.d).join(' · ')}`); }
H('12. Sin emparejar guardados (últimas jornadas)');
const um = ((await db.doc('points/unmatched').get()).data() || {}).items || [];
const byK = {}; for (const it of um) { const k = it.code + ':' + (it.names || [])[0] + ' ESPN ' + it.espnId; byK[k] = byK[k] || new Set(); byK[k].add(it.r); }
for (const [k, v] of Object.entries(byK)) if ([...v].some((r) => r >= last - 3)) console.log(`  ${k} · jornadas ${[...v].sort((a, b) => a - b).join(',')}`);
