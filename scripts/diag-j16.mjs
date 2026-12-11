// SOLO LECTURA: estado del sistema antes/durante una jornada (calendario, puntos, alineaciones). No escribe nada.
import admin from 'firebase-admin';
import { lineupCount, MIN_LINEUP } from './rounds-lib.mjs';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const R = +(process.env.NOMBRE || 16);
const T = (t) => new Date(t).toLocaleString('es-ES', { timeZone: 'Europe/Madrid', weekday: 'short', day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit' });
const cat = (await db.doc('catalog/main').get()).data(); const byA = {}; for (const p of cat.players) byA[p.a] = p;
const fx = (await db.doc('catalog/fixtures').get()).data() || {};
for (const p of ['catalog/fixtures', 'points/season', 'points/live', 'points/s15', 'points/ideal', 'points/avail']) { const d = await db.doc(p).get(); console.log(`última escritura ${p}: ${d.exists ? T(d.updateTime.toMillis()) : 'no existe'}`); }
console.log(`Calendario: fuente ${fx.src || '?'} · actualizado ${fx.at ? T(fx.at) : '?'} · temporada ${fx.season || '?'}`);
for (const r of [R - 1, R, R + 1]) {
  const ms = (fx.matches || []).filter((m) => m.r === r).sort((a, b) => +new Date(a.d) - +new Date(b.d));
  console.log(`\nJ${r}: ${ms.length} partidos · estados ${JSON.stringify(ms.reduce((o, m) => (o[m.st] = (o[m.st] || 0) + 1, o), {}))}`);
  if (r === R) for (const m of ms) console.log(`  ${T(m.d)}  ${m.h} - ${m.a}  [${m.st}${m.adv ? ', ADELANTADO' : ''}]  ${m.hs ?? ''}-${m.as ?? ''}`);
}
const adv = (fx.matches || []).filter((m) => m.adv); console.log(`\nPartidos marcados como adelantados: ${adv.map((m) => 'J' + m.r + ' ' + m.h + '-' + m.a + ' ' + T(m.d)).join(' · ') || 'ninguno'}`);
const ps = (await db.doc('points/season').get()).data() || {};
const cnt = {}; for (const e of Object.values(ps.pl || {})) for (const r of Object.keys(e.j || {})) cnt[r] = (cnt[r] || 0) + 1;
console.log(`\npoints/season: actualizado ${ps.at ? T(ps.at) : ps.ts ? T(ps.ts) : '?'} · jugadores con puntos por jornada: ${JSON.stringify(cnt)} · claves ${Object.keys(ps).filter((k) => k !== 'pl').join(',')}`);
const lv = (await db.doc('points/live').get()).data() || {};
console.log(`points/live: ${JSON.stringify(Object.fromEntries(Object.entries(lv).filter(([k]) => !['pl', 'm', 'st'].includes(k))))} · jugadores ${Object.keys(lv.pl || {}).length} · partidos ${Object.keys(lv.m || {}).length}`);
for (const [id, m] of Object.entries(lv.m || {})) { const top = Object.entries(m.pl || {}).sort((x, y) => y[1] - x[1]); console.log(`  en directo ${id} J${m.r}: ${m.h} ${m.hs}-${m.as} ${m.a} · ${top.length} jugadores · reglas Fantasy (st[12]=3): ${Object.values(m.st || {}).filter((x) => x[12] === 3).length}/${Object.keys(m.st || {}).length}`); for (const [api, p] of top.slice(0, 6).concat(top.slice(-3))) console.log(`     ${String(p).padStart(3)}  ${byA[api] ? byA[api].n + ' (' + byA[api].t + ' ' + byA[api].p + ')' : api} · st ${JSON.stringify((m.st || {})[api])}`); }
const un = (await db.doc('points/unmatched').get()).data() || {};
console.log(`points/unmatched: ${JSON.stringify(un).slice(0, 600)}`);
const sr = (await db.doc('points/s' + R).get()); console.log(`points/s${R} existe: ${sr.exists}`);
for (const L of (await db.collection('leagues').get()).docs) {
  const lg = L.data(); const ms = (await L.ref.collection('members').get()).docs;
  const rs = (await L.ref.collection('rounds').get()).docs.map((d) => d.data().round).sort((a, b) => a - b);
  console.log(`\n== ${lg.name} · ${ms.length} mánagers · fotos de jornada: ${rs.slice(-4).join(',')} · reglas: prima ${lg.rules && lg.rules.prima} cap ${lg.rules && lg.rules.cap}`);
  for (const n of (await L.ref.collection('news').where('ts', '>', Date.now() - 5 * 3600e3).get()).docs.map((d) => d.data()).filter((x) => !x.to).sort((a, b) => a.ts - b.ts)) console.log(`  noticia ${T(n.ts)}: ${n.x}`);
  const own = {};
  for (const d of ms) {
    const m = d.data(), n = lineupCount(m), sq = new Set((m.squad || []).map(String)), prob = [];
    if (n < MIN_LINEUP) prob.push(`alineación con ${n}/11`);
    if ((+m.cash || 0) < -1e-9) prob.push(`saldo negativo ${m.cash}`);
    for (const p of ['POR', 'DEF', 'MED', 'DEL']) for (const x of (m.lineup && m.lineup[p]) || []) if (x != null) {
      if (!sq.has(String(x))) prob.push(`alineado ${byA[x] ? byA[x].n : x} NO está en su plantilla`);
      else if (!byA[x]) prob.push(`alineado ${x} no está en el catálogo`);
      else if (byA[x].x) prob.push(`alineado ${byA[x].n} figura como no disponible`);
    }
    if (m.cap != null && !Object.values(m.lineup || {}).flat().map(String).includes(String(m.cap))) prob.push('capitán fuera del once');
    for (const a of m.squad || []) (own[a] = own[a] || []).push(m.name || d.id.slice(0, 6));
    console.log(`  ${(m.name || d.id.slice(0, 6)).padEnd(18)} once ${n} · plantilla ${(m.squad || []).length} · saldo ${(+m.cash || 0).toFixed(2)} M · rev ${m.rev}${prob.length ? '  ⚠ ' + prob.join('; ') : '  ✓'}`);
  }
  const dup = Object.entries(own).filter(([, v]) => v.length > 1); console.log(`  jugadores en dos plantillas: ${dup.length ? dup.map(([a, v]) => (byA[a] ? byA[a].n : a) + ' (' + v.join(', ') + ')').join('; ') : 'ninguno'}`);
}
