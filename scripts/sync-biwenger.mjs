// Catálogo de jugadores desde Biwenger (sustituye a API-Football, cuenta suspendida desde nov-2026).
// Modo SOLO AÑADIR, igual que sync-players.mjs:
// - Nadie cambia de id (`a`). Cada jugador de Biwenger se empareja con el del catálogo por nombre y equipo
//   y se le apunta su id de Biwenger en el campo opcional `b`.
// - Jugador que ya estaba: conserva precio, posición y dorsal (si Biwenger no trae dorsal); solo cambia su club si se ha movido dentro de LaLiga.
// - Jugador nuevo: id propio 10.000.000 + id de Biwenger (no puede chocar con los de API-Football), foto de Biwenger y precio inicial.
// - Jugador del catálogo que no está en Biwenger: x: 1 («No disponible»), conserva precio y club para que su dueño lo venda.
// - Entrenadores: Biwenger no los tiene. Se conservan los actuales; los cambios se apuntan en entrenadores-manuales.json.
// Con DRY_RUN=1 solo enseña lo que cambiaría (y lo deja en biwenger-preview.json); no escribe nada.
import fs from 'node:fs';
import zlib from 'node:zlib';
import { parse } from 'csv-parse/sync';
import { norm, buildValueIndex, matchValueInfo, DEFAULT_VALUE, MIN_VALUE, COACH_VALUE } from './lib.mjs';
import { makeMatcher } from './results-lib.mjs';

const SA = process.env.FIREBASE_SERVICE_ACCOUNT;
const DRY = !!process.env.DRY_RUN;
const URL_BW = 'https://cf.biwenger.com/api/v2/competitions/la-liga/data?lang=es&score=5';
const VALUES_URL = process.env.VALUES_URL || 'https://pub-e682421888d945d684bcae8890b0ec20.r2.dev/data/players.csv.gz';
export const BW_OFFSET = 10000000;
const H = { 'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Safari/537.36', Accept: 'application/json' };
const POS = { 1: 'POR', 2: 'DEF', 3: 'MED', 4: 'DEL' };
const readJson = (f) => { try { const j = JSON.parse(fs.readFileSync(new URL(f, import.meta.url), 'utf8')); delete j._ayuda; return j; } catch (e) { return {}; } };

if (!SA) { console.error('Falta el secreto FIREBASE_SERVICE_ACCOUNT (hace falta para leer el catálogo actual).'); process.exit(1); }

// 1) Biwenger
const r = await fetch(URL_BW, { headers: H });
if (!r.ok) { console.error('Biwenger respondió HTTP', r.status, '. No se cambia nada.'); process.exit(1); }
const bwj = await r.json();
const d = (bwj && bwj.data) || {};
const bwTeams = d.teams || {}, bwPlayers = Object.values(d.players || {}).filter((p) => p && p.id != null && p.name);
console.log(`Biwenger: ${Object.keys(bwTeams).length} equipos, ${bwPlayers.length} jugadores.`);
console.log('Campos de un jugador de Biwenger:', Object.keys(bwPlayers[0] || {}).join(', '));
console.log('Campos de un equipo de Biwenger:', Object.keys(Object.values(bwTeams)[0] || {}).join(', '));
if (bwPlayers.length < 400) { console.error('Biwenger trae muy pocos jugadores. No se cambia nada.'); process.exit(1); }

// 2) Catálogo actual
const admin = (await import('firebase-admin')).default;
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(SA)) });
const ref = admin.firestore().doc('catalog/main');
const snap = await ref.get();
if (!snap.exists) { console.error('No hay catálogo actual: sin él no se puede proteger a nadie. No se cambia nada.'); process.exit(1); }
const prev = snap.data();
const prevPlayers = prev.players || [];
console.log(`Catálogo actual: ${(prev.teams || []).length} equipos, ${prevPlayers.length} jugadores (${prevPlayers.filter((p) => p.p === 'ENT').length} entrenadores, ${prevPlayers.filter((p) => p.x).length} no disponibles).`);

// 3) Equipos de Biwenger → códigos del catálogo (los códigos no cambian nunca)
const wanted = readJson('./laliga-teams.json');
const teamCode = {}; const unknownTeams = [];
for (const [id, t] of Object.entries(bwTeams)) {
  const n = norm(t.name || ''), slug = norm(String(t.slug || '').replace(/-/g, ' '));
  let code = null;
  for (const ct of prev.teams || []) {
    const w = (Array.isArray(wanted) ? wanted : []).find((x) => x.label === ct.n);
    const names = [ct.n, ...((w && w.names) || [])].map(norm);
    if (names.includes(n) || names.includes(slug)) { code = ct.c; break; }
  }
  if (!code) { // nombres cortos de Biwenger («Atlético», «Athletic», «Betis»…)
    const hits = (prev.teams || []).filter((ct) => { const cn = norm(ct.n); return cn.split(' ').some((tk) => tk.length > 3 && (n.split(' ').includes(tk) || slug.split(' ').includes(tk))); });
    if (hits.length === 1) code = hits[0].c;
  }
  if (code) teamCode[id] = code; else unknownTeams.push(t.name);
}
console.log('Equipos emparejados:', Object.entries(teamCode).map(([id, c]) => `${bwTeams[id].name}=${c}`).join(', '));
if (unknownTeams.length) console.warn('Equipos de Biwenger sin código:', unknownTeams.join(', '));
const codesUsed = new Set(Object.values(teamCode));
const missingTeams = (prev.teams || []).filter((t) => !codesUsed.has(t.c)).map((t) => t.n);
if (missingTeams.length) console.warn('Equipos del catálogo que no aparecen en Biwenger:', missingTeams.join(', '));
if (codesUsed.size < 18) { console.error('Menos de 18 equipos emparejados. No se cambia nada.'); process.exit(1); }

// 4) Emparejar jugadores (ya emparejados antes por `b`; si no, por nombre y equipo)
const live = prevPlayers.filter((p) => p.p !== 'ENT');
const byB = new Map(live.filter((p) => p.b != null).map((p) => [Number(p.b), p]));
const byA = new Map(prevPlayers.map((p) => [p.a, p]));
const matcher = makeMatcher(live, {});
const claimed = new Map(); // a → jugador de Biwenger
const pairs = [], conflicts = [], noTeam = [];
const bwOut = /^(out|left|transferred|baja|fuera)$/i; // por si algún día marcan a los que se van
for (const bp of bwPlayers) {
  const tc = teamCode[bp.teamID] || teamCode[String(bp.teamID)] || null;
  if (!tc) { noTeam.push(bp.name); continue; }
  let a = byB.has(Number(bp.id)) ? byB.get(Number(bp.id)).a : null, how = a != null ? 'b' : '';
  if (a == null) {
    const names = [norm(bp.name), norm(String(bp.slug || '').replace(/-/g, ' '))].filter(Boolean);
    a = matcher(tc, names, null); how = 'nombre';
  }
  if (a != null && claimed.has(a)) { conflicts.push(`${bp.name} (${tc}) y ${claimed.get(a).bp.name} → los dos se parecen a «${byA.get(a).n}»`); a = null; }
  const pair = { bp, tc, a, how };
  if (a != null) claimed.set(a, pair);
  pairs.push(pair);
}

// 5) Montar el catálogo nuevo
const idxP = (async () => {
  try {
    const rr = await fetch(VALUES_URL); if (!rr.ok) throw new Error('HTTP ' + rr.status);
    const rows = parse(zlib.gunzipSync(Buffer.from(await rr.arrayBuffer())).toString('utf8'), { columns: true, skip_empty_lines: true, relax_column_count: true });
    return buildValueIndex(rows);
  } catch (e) { console.warn('Sin valores de mercado para los nuevos (' + e.message + '): precio por posición.'); return null; }
})();
const idx = await idxP;
const label = {}; for (const t of prev.teams || []) label[t.c] = t.n;
const num = (bp) => { const v = bp.number ?? bp.shirtNumber ?? null; return v == null || v === '' ? null : Number(v); };
const players = [], nuevos = [], cambian = [], vuelven = [], sinDorsal = [], posDistinta = [];
const keep = new Set();
for (const { bp, tc, a } of pairs) {
  const pos = POS[bp.position] || null;
  if (a != null) {
    const o = byA.get(a); keep.add(a);
    const q = { ...o, t: tc, b: Number(bp.id), num: num(bp) ?? (o.num ?? null) };
    delete q.x;
    if (o.x) vuelven.push(q);
    if (o.t !== tc) cambian.push(`${o.n}: ${o.t} → ${tc}`);
    if (pos && pos !== o.p) posDistinta.push(`${o.n} (${tc}): juego ${o.p} · Biwenger ${pos}`);
    players.push(q);
  } else {
    if (!pos) { console.warn('Sin posición en Biwenger, no se añade:', bp.name); continue; }
    const mi = idx ? matchValueInfo(idx, bp.name, label[tc] || tc, pos) : null;
    const v = Math.max(MIN_VALUE, Math.round(((mi && !mi.dubious) ? mi.val : DEFAULT_VALUE[pos]) * 100) / 100);
    const q = { a: BW_OFFSET + Number(bp.id), n: bp.name, t: tc, p: pos, v, num: num(bp), b: Number(bp.id) };
    if (byA.has(q.a)) { keep.add(q.a); const o = byA.get(q.a); players.push({ ...o, t: tc, b: q.b }); continue; }
    nuevos.push({ ...q, fp: bp.fantasyPrice, bwp: bp.price, mi: !!(mi && !mi.dubious) });
    players.push(q);
  }
  if (num(bp) == null) sinDorsal.push(bp.name);
}
// Entrenadores: se conservan; entrenadores-manuales.json → { "COD": "Nombre del nuevo entrenador" }
const coachMan = readJson('./entrenadores-manuales.json');
const coachesOut = [];
for (const o of prevPlayers.filter((p) => p.p === 'ENT')) {
  const want = coachMan[o.t];
  if (want && norm(want) !== norm(o.n)) { if (!o.x) coachesOut.push(`${o.n} (${o.t}) → ${want}`); players.push({ ...o, x: 1 }); keep.add(o.a); continue; }
  players.push(o); keep.add(o.a);
}
for (const [code, name] of Object.entries(coachMan)) {
  if (!label[code]) { console.warn('entrenadores-manuales.json: equipo desconocido', code); continue; }
  if (players.some((p) => p.p === 'ENT' && p.t === code && !p.x && norm(p.n) === norm(name))) continue;
  let h = 0; for (const ch of norm(name) + '|' + code) h = (h * 31 + ch.charCodeAt(0)) % 1000000;
  const a = -(BW_OFFSET * 2 + h);
  if (byA.has(a)) { const o = { ...byA.get(a), t: code }; delete o.x; players.push(o); keep.add(a); continue; }
  players.push({ a, n: name, t: code, p: 'ENT', v: COACH_VALUE, num: null });
  nuevos.push({ a, n: name, t: code, p: 'ENT', v: COACH_VALUE });
}
// Los que no están en Biwenger: no disponibles (nunca se borran)
const salen = [];
for (const o of prevPlayers) if (!keep.has(o.a)) { if (!o.x) salen.push(o); players.push({ ...o, x: 1 }); }

// 6) Informe
const yaB = pairs.filter((p) => p.how === 'b' && p.a != null).length;
console.log(`\n== EMPAREJADOS == ${claimed.size} de ${bwPlayers.length} jugadores de Biwenger (${yaB} por id de Biwenger guardado, ${claimed.size - yaB} por nombre y equipo).`);
console.log(`\n== NUEVOS (${nuevos.length}) ==`);
for (const p of nuevos) console.log(`  + ${p.n} (${p.t}, ${p.p}) id ${p.a} · precio inicial ${Number(p.v).toFixed(2)} M${p.mi ? ' (Transfermarkt)' : ' (por posición)'}${p.fp != null ? ` · Fantasy ${(p.fp / 1e6).toFixed(2)} M · Biwenger ${(p.bwp / 1e6).toFixed(2)} M` : ''}`);
console.log(`\n== CAMBIAN DE CLUB (${cambian.length}) ==`); for (const t of cambian) console.log('  ⇄ ' + t);
console.log(`\n== VUELVEN (${vuelven.length}) ==`); for (const p of vuelven) console.log(`  ↺ ${p.n} (${p.t})`);
console.log(`\n== SALEN → «No disponible» (${salen.length}) ==`); for (const p of salen) console.log(`  ✕ ${p.n} (${p.t}, ${p.p})`);
if (coachesOut.length) { console.log('\n== ENTRENADORES QUE CAMBIAN =='); for (const t of coachesOut) console.log('  ' + t); }
if (conflicts.length) { console.log(`\n== DUDOSOS (${conflicts.length}): dos de Biwenger para uno del juego; el segundo entra como nuevo. Revisar ==`); for (const t of conflicts) console.log('  ? ' + t); }
if (noTeam.length) console.log(`\nSin equipo reconocido en Biwenger (${noTeam.length}, no se añaden):`, noTeam.slice(0, 30).join(', '));
console.log(`\n== POSICIÓN DISTINTA EN BIWENGER (${posDistinta.length}, NO se cambia ahora; para cuando toquemos la economía) ==`); for (const t of posDistinta) console.log('  · ' + t);
console.log(`\nSin dorsal en Biwenger: ${sinDorsal.length}`);
const fpN = bwPlayers.filter((p) => p.fantasyPrice != null).length;
console.log(`Con precio Fantasy en Biwenger: ${fpN} de ${bwPlayers.length}`);

// Fotos: comprobar que el servidor de imágenes de Biwenger responde
for (const bp of bwPlayers.slice(0, 3)) {
  for (const u of [`https://cdn.biwenger.com/i/p/${bp.id}.png`, `https://cdn.biwenger.com/cdn-cgi/image/f=avif/i/p/${bp.id}.png`]) {
    try { const ir = await fetch(u, { headers: { 'User-Agent': H['User-Agent'] } }); console.log(`Foto ${bp.name}: ${u} → HTTP ${ir.status} ${ir.headers.get('content-type') || ''}`); } catch (e) { console.log('Foto', u, 'falló:', e.message); }
  }
}
for (const t of Object.values(bwTeams).slice(0, 2)) {
  const u = `https://cdn.biwenger.com/i/t/${t.id}.png`;
  try { const ir = await fetch(u, { headers: { 'User-Agent': H['User-Agent'] } }); console.log(`Escudo ${t.name}: ${u} → HTTP ${ir.status} ${ir.headers.get('content-type') || ''}`); } catch (e) { console.log('Escudo', u, 'falló:', e.message); }
}
{ const u = 'https://media.api-sports.io/football/players/' + (live[0] && live[0].a) + '.png';
  try { const ir = await fetch(u); console.log(`Foto actual (API-Football, sin clave): ${u} → HTTP ${ir.status}`); } catch (e) { console.log('Foto actual falló:', e.message); } }

// 7) Seguridad y guardado
const doc = { ...prev, players };
delete doc.updatedAt;
const size = Buffer.byteLength(JSON.stringify(doc));
console.log(`\nJugadores en el catálogo nuevo: ${players.length} (antes ${prevPlayers.length}). Tamaño: ${(size / 1024).toFixed(0)} KB`);
if (players.length < prevPlayers.length) { console.error('El catálogo nuevo tiene menos jugadores que el actual (no debería pasar). No se cambia nada.'); process.exit(1); }
if (size > 900 * 1024) { console.error('El documento supera el límite de Firestore.'); process.exit(1); }
if (salen.length > 60 && !process.env.FORCE) { console.error('Demasiados jugadores salen de golpe (¿falla el emparejamiento?). No se cambia nada.'); process.exit(1); }
if (DRY) {
  fs.writeFileSync('biwenger-preview.json', JSON.stringify({ nuevos, cambian, salen: salen.map((p) => ({ a: p.a, n: p.n, t: p.t })), conflicts, posDistinta, doc }, null, 1));
  console.log('MODO PRUEBA: no se escribe nada en Firestore. Vista previa en biwenger-preview.json');
  process.exit(0);
}
await ref.set({ ...doc, updatedAt: admin.firestore.FieldValue.serverTimestamp() });
console.log('Catálogo guardado en Firestore: catalog/main');
process.exit(0);
