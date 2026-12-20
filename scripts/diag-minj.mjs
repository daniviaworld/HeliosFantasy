// SOLO LECTURA: en cada partido terminado de la jornada NOMBRE, compara los minutos guardados (points/s{r}) con los minutos de la estadística detallada de ESPN. No escribe nada.
import admin from 'firebase-admin';
import fs from 'node:fs';
import { makeTeamMap, makeMatcher, loadCore } from './results-lib.mjs';
import { norm } from './lib.mjs';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const R = +(process.env.NOMBRE || 17);
const ms = ((await db.doc('catalog/fixtures').get()).data() || {}).matches || [];
const st = ((await db.doc('points/s' + R).get()).data() || {}).pl || {};
const ps = (await db.doc('points/season').get()).data() || {};
const cat = (await db.doc('catalog/main').get()).data(); const byA = {}; for (const p of cat.players) byA[p.a] = p;
const wanted = JSON.parse(fs.readFileSync(new URL('./laliga-teams.json', import.meta.url), 'utf8'));
const teamCode = makeTeamMap(wanted, cat.teams);
let aliases = {}; try { aliases = JSON.parse(fs.readFileSync(new URL('./aliases.json', import.meta.url), 'utf8')); } catch (e) {} delete aliases._ayuda;
const matcher = makeMatcher(cat.players, aliases);
const getJson = async (u) => { try { const r = await fetch(u); return r.ok ? await r.json() : null; } catch (e) { return null; } };
for (const m of ms.filter((m) => m.r === R && m.st === 'post')) {
  const sum = await getJson(`https://site.api.espn.com/apis/site/v2/sports/soccer/esp.1/summary?event=${m.id}`);
  const teams = (sum.rosters || []).map((s) => s.team.id);
  const core = await loadCore(getJson, m.id, teams);
  let bad = [];
  for (const side of sum.rosters || []) {
    const code = teamCode(side.team.displayName || side.team.name) || '';
    for (const p of side.roster || []) {
      const a = p.athlete || {}; const api = matcher(code, [a.fullName, a.displayName, a.shortName].map(norm).filter(Boolean), String(a.id));
      const cm = (core && core[String(a.id)] || {}).minutes || 0; const sm = api != null && st[api] ? st[api][0] : null;
      if (api == null || sm == null) { if (cm > 0) bad.push(`${a.displayName}: ESPN ${cm}' · sin guardar`); continue; }
      if (Math.abs(cm - sm) > 0) bad.push(`${byA[api].n} (${byA[api].p}): guardado ${sm}' · ESPN ${cm}' · pts J${R} ${((ps.pl[api] || {}).j || {})[R] ?? '-'}`);
    }
  }
  console.log(`\n===== ${m.h} ${m.hs}-${m.as} ${m.a} (ESPN ${m.id}) · ${bad.length ? bad.length + ' diferencias' : 'OK'}`);
  for (const b of bad) console.log('  ' + b);
}
