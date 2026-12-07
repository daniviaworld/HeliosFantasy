// Prueba de SOLO LECTURA: recalcula una jornada ya jugada con las reglas de LaLiga Fantasy (como si fuera la J16 o posterior)
// y la compara con los puntos que dio la fórmula Helios. No escribe nada en Firestore.
// Uso: FIREBASE_SERVICE_ACCOUNT=... RONDA=15 node scripts/test-fantasy-jornada.mjs
import fs from 'node:fs';
import admin from 'firebase-admin';
import { makeTeamMap, makeMatcher, scoreMatch, finalizePoints, fantasyRows, loadCore, V3_FROM } from './results-lib.mjs';
const R = +(process.env.RONDA || 15);
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const cat = (await db.doc('catalog/main').get()).data();
const fx = (await db.doc('catalog/fixtures').get()).data();
const season = (await db.doc('points/season').get()).data();
const teamCode = makeTeamMap(JSON.parse(fs.readFileSync(new URL('./laliga-teams.json', import.meta.url), 'utf8')), cat.teams);
const byApi = {}; for (const p of cat.players) byApi[p.a] = p;
let aliases = {}; try { aliases = JSON.parse(fs.readFileSync(new URL('./aliases.json', import.meta.url), 'utf8')); } catch {} delete aliases._ayuda;
const matcher = makeMatcher(cat.players, aliases);
const H = { 'User-Agent': 'Mozilla/5.0' };
const getQ = async (u) => { for (let i = 0; i < 3; i++) { try { const r = await fetch(u, { headers: H }); if (r.ok) return await r.json(); } catch {} await new Promise((r) => setTimeout(r, 700 * (i + 1))); } return null; };
const ms = fx.matches.filter((m) => m.r === R && m.st === 'post');
console.log(`Jornada ${R}: ${ms.length} partidos. Reglas Fantasy desde la J${V3_FROM} (aquí se fuerzan para comparar).`);
const rows = [];
for (const fm of ms) {
  const m = { id: fm.id, r: V3_FROM, st: 'post', h: { id: fm.hi, n: fm.hn, s: fm.hs }, a: { id: fm.ai, n: fm.an, s: fm.as } };
  const sum = await getQ(`https://site.api.espn.com/apis/site/v2/sports/soccer/esp.1/summary?event=${fm.id}`);
  const t0 = Date.now(); const core = await loadCore(getQ, fm.id, [fm.hi, fm.ai]);
  console.log(`${fm.h} ${fm.hs}-${fm.as} ${fm.a} · estadísticas detalladas: ${core ? Object.keys(core).length + ' jugadores en ' + ((Date.now() - t0) / 1000).toFixed(1) + ' s' : 'FALLO'}`);
  if (!sum || !core) continue;
  const res = scoreMatch({ match: m, summary: sum, teamCode, matcher, core });
  const pts = finalizePoints(res, byApi);
  for (const [api, p] of Object.entries(pts)) {
    const s = res.pl[api], old = season.pl[api] && season.pl[api].j && season.pl[api].j[R];
    rows.push({ n: byApi[api].n, t: byApi[api].t, pos: s.pos, nuevo: p, antes: old, det: fantasyRows(s, s.pos).filter((r) => r[2]).map((r) => r[0] + ':' + r[2]).join(' ') });
  }
}
rows.sort((a, b) => b.nuevo - a.nuevo);
console.log('\nJUGADOR | EQUIPO | POS | FANTASY (nuevo) | HELIOS (antes) | desglose');
for (const r of rows) console.log(`${r.n} | ${r.t} | ${r.pos} | ${r.nuevo} | ${r.antes ?? '-'} | ${r.det}`);
const avg = (k) => (rows.reduce((a, r) => a + (+r[k] || 0), 0) / rows.length).toFixed(2);
console.log(`\nMedia por jugador: Fantasy ${avg('nuevo')} · Helios ${avg('antes')} · ${rows.length} jugadores`);
const dz = [0, 0, 0, 0, 0]; for (const r of rows) { const m = /dazn:(\d)/.exec(r.det); dz[m ? +m[1] : 0]++; } console.log('Reparto de puntos DAZN 0..4:', dz.join(' / '));
process.exit(0);
