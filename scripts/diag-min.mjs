// SOLO LECTURA: minutos reales de los jugadores de un equipo en la jornada (cambios de ESPN y estadística detallada). NOMBRE = "COD JORNADA", p. ej. "ALA 17".
import admin from 'firebase-admin';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const [T, R] = String(process.env.NOMBRE || 'ALA 17').split(' ');
const ms = ((await db.doc('catalog/fixtures').get()).data() || {}).matches || [];
const st = ((await db.doc('points/s' + R).get()).data() || {}).pl || {};
const cat = (await db.doc('catalog/main').get()).data(); const byA = {}; for (const p of cat.players) byA[p.a] = p;
for (const m of ms.filter((m) => m.r === +R && (m.h === T || m.a === T))) {
  console.log(`\n===== J${R} ${m.h} ${m.hs}-${m.as} ${m.a} · ${m.st} · ESPN ${m.id}`);
  const sum = await (await fetch(`https://site.api.espn.com/apis/site/v2/sports/soccer/esp.1/summary?event=${m.id}`)).json();
  for (const e of sum.keyEvents || []) { const t = String((e.type && (e.type.text || e.type.type)) || ''); if (/sub|goal|card/i.test(t)) console.log(`  ${e.clock && e.clock.displayValue} · ${t} · ${e.text || ''}`); }
  const side = (sum.rosters || []).find((s) => s.team && /alav|ALA/i.test((s.team.displayName || '') + (s.team.abbreviation || '')) ) || (sum.rosters || [])[0];
  const tid = side.team.id;
  const B = 'https://sports.core.api.espn.com/v2/sports/soccer/leagues/esp.1';
  const ros = await (await fetch(`${B}/events/${m.id}/competitions/${m.id}/competitors/${tid}/roster?lang=es&limit=60`)).json();
  for (const en of ros.entries || []) {
    if (!en.statistics || !en.statistics.$ref) continue;
    const s = await (await fetch(en.statistics.$ref.replace(/^http:/, 'https:'))).json();
    const all = {}; for (const c of (s.splits && s.splits.categories) || []) for (const x of c.stats || []) all[x.name] = x.value;
    console.log(`  ${en.displayName || en.athlete?.$ref?.split('/').pop()} · titular ${en.starter} · minutos ESPN ${all.minutes ?? '-'} · goalsConceded ${all.goalsConceded ?? '-'} · subIns ${all.subIns ?? '-'}`);
  }
}
console.log('\n===== Guardado (points/s' + R + ') de ' + T);
for (const [a, v] of Object.entries(st)) if (byA[a] && byA[a].t === T) console.log(`  ${byA[a].n} (${byA[a].p}) min ${v[0]} pc ${v[8]} enc ${v[11]}`);
