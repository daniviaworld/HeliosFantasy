// SOLO LECTURA: comprueba goles encajados con los minutos reales (ESPN) y quién tiene a los jugadores sin emparejar. No escribe nada.
import admin from 'firebase-admin';
import fs from 'node:fs';
import { norm } from './lib.mjs';
import { makeTeamMap, makeMatcher } from './results-lib.mjs';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const cat = (await db.doc('catalog/main').get()).data(); const byA = {}; for (const p of cat.players) byA[p.a] = p;
const N = (a) => byA[a] ? `${byA[a].n} (${byA[a].t} ${byA[a].p})` : a;
const ms = ((await db.doc('catalog/fixtures').get()).data() || {}).matches || [];
const wanted = JSON.parse(fs.readFileSync(new URL('./laliga-teams.json', import.meta.url), 'utf8'));
const teamCode = makeTeamMap(wanted, cat.teams);
let aliases = {}; try { aliases = JSON.parse(fs.readFileSync(new URL('./aliases.json', import.meta.url), 'utf8')); } catch (e) {} delete aliases._ayuda;
const matcher = makeMatcher(cat.players, aliases);
const ps = (await db.doc('points/season').get()).data() || {};
const S = {}; for (const r of [16, 23]) S[r] = ((await db.doc('points/s' + r).get()).data() || {}).pl || {};
const cm = (e) => { const c = e && e.clock; if (!c) return null; if (typeof c.value === 'number') return Math.floor(c.value / 60); const m = /(\d+)/.exec(c.displayValue || ''); return m ? +m[1] : null; };
console.log('\n===== A. Goles encajados: lo guardado frente a lo que pasó con el jugador en el campo (POR/DEF, J16 y adelantados J23)');
let tot = 0;
for (const m of ms.filter((m) => (m.r === 16 || m.r === 23) && m.st === 'post')) {
  const sum = await (await fetch(`https://site.api.espn.com/apis/site/v2/sports/soccer/esp.1/summary?event=${m.id}`)).json().catch(() => null);
  if (!sum) { console.log('  sin resumen', m.id); continue; }
  const ev = sum.keyEvents || [];
  const goals = []; const subs = [];
  for (const e of ev) {
    const t = String((e.type && (e.type.type || e.type.text)) || '').toLowerCase();
    const tid = String((e.team && e.team.id) || '');
    if (t.includes('goal') && !/miss|saved/.test(t) || (t.includes('penalty') && t.includes('scored'))) goals.push({ min: cm(e), tid, own: t.includes('own'), txt: e.text });
    if (t.includes('substitution')) { const x = /(?:\.|,)\s*([^.]+?) replaces ([^.]+?)(?:\.| because|$)/i.exec(e.text || ''); if (x) subs.push({ min: cm(e), inN: norm(x[1]), outN: norm(x[2]) }); }
  }
  for (const side of sum.rosters || []) {
    const tid = String(side.team && side.team.id), code = teamCode(side.team && (side.team.displayName || side.team.name)) || '';
    // goles en contra de este equipo: los marca el rival (o propia de este equipo: ESPN pone el equipo del que la mete... se muestran ambos)
    const against = goals.filter((g) => (g.own ? g.tid === tid : g.tid !== tid));
    for (const p of side.roster || []) {
      const a = p.athlete || {}; const names = [a.fullName, a.displayName, a.shortName].map(norm).filter(Boolean);
      const api = matcher(code, names, String(a.id)); if (api == null || !byA[api]) continue;
      const pos = byA[api].p; if (pos !== 'POR' && pos !== 'DEF') continue;
      const st = S[m.r][api]; if (!st) continue; const cg = st[11] | 0, min = st[0] | 0; if (!min) continue;
      const hit = (n) => names.some((x) => x === n || n.endsWith(x) || x.endsWith(n));
      let inM = p.starter ? 0 : null, outM = 999;
      for (const s of subs) { if (hit(s.inN)) inM = s.min; if (hit(s.outN)) outM = s.min; }
      if (inM == null) continue;
      const real = against.filter((g) => g.min != null && g.min >= inM && g.min <= outM).length;
      if (real !== cg) { const pen = (n) => -2 * Math.floor(n / 2); const d = pen(real) - pen(cg); tot++; console.log(`  J${m.r} ${m.h}-${m.a} · ${N(api)}: en el campo ${inM}'-${outM === 999 ? 'final' : outM + "'"} · guardado ${cg} encajados, en el campo ${real} · diferencia de puntos ${d > 0 ? '+' + d : d} · puntos J${m.r} ${((ps.pl[api] || {}).j || {})[m.r] ?? '-'}`); }
    }
  }
}
console.log(`  total casos: ${tot}`);

console.log('\n===== B. Quién tiene a los jugadores que no reciben puntos');
const want = ['chupe', 'yusi', 'benavidez', 'reque', 'johaneko', 'rafita', 'calatrava', 'alti'];
const tgt = cat.players.filter((p) => p.p !== 'ENT' && want.some((w) => norm(p.n).split(' ').includes(w)));
console.log('  jugadores: ' + tgt.map((p) => `${p.n} ${p.t} a=${p.a} jornadas=${Object.keys((ps.pl[p.a] || {}).j || {}).join(',') || 'ninguna'}`).join(' | '));
for (const L of (await db.collection('leagues').get()).docs) for (const d of (await L.ref.collection('members').get()).docs) {
  const m = d.data(); const sq = (m.squad || []).map(String);
  for (const p of tgt) if (sq.includes(String(p.a))) { const lu = Object.values(m.lineup || {}).flat().map(String); console.log(`  ${L.data().name} · ${m.name}: ${p.n}${lu.includes(String(p.a)) ? ' (ALINEADO)' : ''}`); }
}
console.log('\n===== C. Cómo llama ESPN a los jugadores de MAL, ESP, BIL y ALA en J16 y con quién los empareja');
for (const m of ms.filter((m) => m.r === 16 && m.st === 'post' && ['MAL', 'ESP', 'BIL', 'ALA'].some((t) => m.h === t || m.a === t))) {
  const sum = await (await fetch(`https://site.api.espn.com/apis/site/v2/sports/soccer/esp.1/summary?event=${m.id}`)).json().catch(() => null);
  for (const side of (sum && sum.rosters) || []) {
    const code = teamCode(side.team && (side.team.displayName || side.team.name)) || '';
    if (!['MAL', 'ESP', 'BIL', 'ALA'].includes(code)) continue;
    console.log(`  ${code}: ` + (side.roster || []).filter((p) => p.starter || p.subbedIn).map((p) => { const a = p.athlete || {}; const api = matcher(code, [a.fullName, a.displayName, a.shortName].map(norm).filter(Boolean), String(a.id)); return `${a.displayName}→${api == null ? 'NADIE' : byA[api] ? byA[api].n : api}`; }).join(' · '));
  }
}
