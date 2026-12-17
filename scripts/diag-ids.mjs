// SOLO LECTURA: quién es cada jugador sin emparejar de ESPN, candidatos del catálogo y de Biwenger, y los puntos que recibiría. No escribe nada.
import admin from 'firebase-admin';
import fs from 'node:fs';
import { norm } from './lib.mjs';
import { makeMatcher, resolveUnmatched } from './results-lib.mjs';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const cat = (await db.doc('catalog/main').get()).data(); const byA = {}; for (const p of cat.players) byA[p.a] = p;
const ps = (await db.doc('points/season').get()).data() || {};
const um = ((await db.doc('points/unmatched').get()).data() || {}).items || [];
const PROP = { 388602: 376401, 362752: 391131, 382532: 361384, 253754: 6085 };
const bj = await (await fetch('https://cf.biwenger.com/api/v2/competitions/la-liga/data?lang=es&score=5', { headers: { 'User-Agent': 'Mozilla/5.0', Accept: 'application/json' } })).json();
const bd = bj.data || bj, bt = bd.teams || {};
const ids = [...new Set(um.map((x) => String(x.espnId)))];
console.log('\n===== Sin emparejar guardados:', um.length, 'registros de', ids.length, 'jugadores');
for (const id of ids) {
  const its = um.filter((x) => String(x.espnId) === id); const it = its[0];
  let info = {}; try { info = await (await fetch(`https://sports.core.api.espn.com/v2/sports/soccer/leagues/esp.1/athletes/${id}?lang=es`)).json(); } catch (e) {}
  console.log(`\n-- ESPN ${id} · ${it.code} · nombres ${JSON.stringify(it.names)} · pos ${it.pos} · ESPN: ${info.fullName || '-'} / ${info.displayName || '-'} · ${(info.position || {}).name || '-'} · dorsal ${info.jersey || '-'} · nacido ${(info.dateOfBirth || '').slice(0, 10)} · jornadas ${its.map((x) => x.r + '(' + (x.s.minutes | 0) + "')").join(' ')}`);
  const last = norm(it.names[0] || '').split(' ');
  const cands = cat.players.filter((p) => p.t === it.code && p.p !== 'ENT' && !Object.keys((ps.pl[p.a] || {}).j || {}).length);
  console.log('   catálogo de su equipo SIN puntos: ' + cands.map((p) => `${p.n} a=${p.a} ${p.p}${p.num != null ? ' #' + p.num : ''}${p.b ? ' bw' + p.b : ''}${p.x ? ' NO DISP' : ''}`).join(' | '));
  const bw = Object.values(bd.players || {}).filter((p) => p && last.some((t) => t.length > 3 && norm(p.name || '').includes(t)) || (p && norm(p.slug || '').split('-').some((t) => last.includes(t) && t.length > 3)));
  console.log('   Biwenger parecidos: ' + bw.slice(0, 6).map((p) => `${p.name} (${(bt[p.teamID] || {}).name}) slug=${p.slug} pos=${p.position} id=${p.id} pts=${p.points}`).join(' | '));
}
console.log('\n===== Simulación con los alias propuestos (no se guarda)');
const aliases = JSON.parse(fs.readFileSync(new URL('./aliases.json', import.meta.url), 'utf8')); delete aliases._ayuda;
const matcher = makeMatcher(cat.players, { ...aliases, ...PROP });
const { resolved } = resolveUnmatched(JSON.parse(JSON.stringify(um)), matcher, byA);
const per = {}; for (const x of resolved) { (per[x.api] = per[x.api] || []).push(`J${x.r}:${x.pts ?? 'no jugó'}`); }
for (const [a, l] of Object.entries(per)) console.log(`  ${byA[a].n} (${byA[a].t} ${byA[a].p}) ← ${l.join(' ')} · total ${resolved.filter((x) => String(x.api) === a).reduce((s, x) => s + (x.pts || 0), 0)}`);
