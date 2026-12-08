// SOLO LECTURA: revisión de coherencia de los datos de todas las ligas. No escribe nada.
import admin from 'firebase-admin';
import { doneRounds } from './rounds-lib.mjs';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const cat = (await db.doc('catalog/main').get()).data();
const fx = (await db.doc('catalog/fixtures').get()).data() || {};
const ps = (await db.doc('points/season').get()).data() || {};
const byA = {}; const dupA = [];
for (const p of cat.players) { if (byA[p.a]) dupA.push(p.a); byA[p.a] = p; }
const out = []; const W = (s) => out.push('  ⚠ ' + s);
console.log(`Catálogo: ${cat.players.length} fichas · duplicadas: ${dupA.length}${dupA.length ? ' ' + dupA.join(',') : ''}`);
const badCat = cat.players.filter((p) => !p.n || !['POR', 'DEF', 'MED', 'DEL', 'ENT'].includes(p.p) || !p.t || !(p.v > 0));
console.log(`Fichas con datos raros (sin nombre/posición/equipo/valor): ${badCat.length} ${badCat.slice(0, 10).map((p) => p.n + '#' + p.a).join(', ')}`);
const done = doneRounds(fx.matches || [], Date.now());
console.log(`Jornadas cerradas según el calendario: ${done.join(',')}`);
const nm = (a) => (byA[a] ? byA[a].n : '¿' + a + '?');
const leagues = await db.collection('leagues').get();
for (const L of leagues.docs) {
  out.length = 0;
  const d = L.data(), R = d.rules || {};
  const mem = (await L.ref.collection('members').get()).docs.map((x) => ({ id: x.id, ...x.data() }));
  const st = (await L.ref.collection('market').doc('state').get()).data() || {};
  console.log(`\n== LIGA ${d.name} (${L.id}) · ${mem.length} mánagers · prima ${R.bonus} · mercado ronda ${st.round}, cierra ${st.end ? new Date(st.end).toISOString() : '-'}`);
  if (st.end && st.end < Date.now() - 3 * 3600e3) W(`el mercado debía haber cerrado hace ${((Date.now() - st.end) / 3600e3).toFixed(1)} h`);
  const owner = {};
  for (const m of mem) {
    const who = m.name || m.id, sq = (m.squad || []).map(String);
    if (m.v !== 2) W(`${who}: v=${m.v}`);
    if (!Number.isFinite(m.cash)) W(`${who}: saldo no numérico (${m.cash})`);
    else if (m.cash < 0) W(`${who}: saldo negativo ${m.cash} M`);
    if (sq.length > 26) W(`${who}: ${sq.length} jugadores (máx. 26)`);
    if (new Set(sq).size !== sq.length) W(`${who}: jugador repetido en su plantilla`);
    for (const a of sq) {
      if (!byA[a]) W(`${who}: tiene un jugador que no está en el catálogo (${a})`);
      else if (byA[a].x) W(`${who}: tiene a ${nm(a)} (No disponible)`);
      if (owner[a]) W(`${nm(a)} está en dos plantillas: ${owner[a]} y ${who}`); else owner[a] = who;
    }
    const lu = m.lineup || {}; let n = 0;
    for (const pos of ['POR', 'DEF', 'MED', 'DEL']) for (const a of lu[pos] || []) { if (a == null) continue; n++; if (!sq.includes(String(a))) W(`${who}: ${nm(a)} alineado en ${pos} pero no está en su plantilla`); }
    if ((lu.POR || []).filter((x) => x != null).length > 1) W(`${who}: más de un portero alineado`);
    if (n > 11) W(`${who}: ${n} alineados`);
    if (m.coach != null && !sq.includes(String(m.coach))) W(`${who}: entrenador ${nm(m.coach)} no está en su plantilla`);
    if (m.cap != null && !Object.values(lu).flat().map(String).includes(String(m.cap))) W(`${who}: capitán ${nm(m.cap)} no está alineado`);
    for (const a of Object.keys(m.selling || {})) if (!sq.includes(a)) W(`${who}: vende a ${nm(a)} pero no lo tiene`);
    // puntos: jornadas cerradas sin puntuar y total coherente
    const rp = m.rp || {};
    if (m.r0 != null) for (const r of done) if (r >= m.r0 && rp[r] == null) W(`${who}: sin puntos guardados de la J${r}`);
    const sum = Object.values(rp).reduce((s, x) => s + (+x || 0), 0);
    if (m.tot != null && Math.abs(m.tot - sum) > 0.01 && !(m.adv && Object.keys(m.adv).length)) W(`${who}: total ${m.tot} ≠ suma de jornadas ${sum}`);
  }
  for (const l of st.listings || []) { const a = String(l.a ?? l); if (owner[a]) W(`mercado: ${nm(a)} sale como libre pero lo tiene ${owner[a]}`); if (byA[a] && byA[a].x) W(`mercado: ${nm(a)} (No disponible) está a la venta`); }
  const vals = st.values || {}; for (const [a, v] of Object.entries(vals)) if (!(v > 0) || !Number.isFinite(v)) W(`valor raro de ${nm(a)}: ${v}`);
  const top = Object.entries(vals).sort((x, y) => y[1] - x[1]).slice(0, 5).map(([a, v]) => `${nm(a)} ${v}`);
  console.log(`  valores propios: ${Object.keys(vals).length} · los más caros: ${top.join(' · ')}`);
  const cashes = mem.map((m) => `${m.name || m.id} ${m.cash}`).join(' · ');
  console.log(`  saldos: ${cashes}`);
  console.log(out.length ? out.join('\n') : '  sin problemas');
}
