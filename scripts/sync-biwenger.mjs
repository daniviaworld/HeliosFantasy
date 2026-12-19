// Catálogo de jugadores desde Biwenger (sustituye a API-Football, cuenta suspendida desde nov-2026).
// Modo SOLO AÑADIR, igual que sync-players.mjs:
// - Nadie cambia de id (`a`). Cada jugador de Biwenger se empareja con el del catálogo por nombre y equipo
//   y se le apunta su id de Biwenger en el campo opcional `b`.
// - Jugador que ya estaba: conserva precio, posición y dorsal (si Biwenger no trae dorsal); solo cambia su club si se ha movido dentro de LaLiga.
// - Jugador nuevo: id propio 10.000.000 + id de Biwenger (no puede chocar con los de API-Football), foto de Biwenger y precio inicial.
// - Jugador del catálogo que no está en Biwenger: x: 1 («No disponible»), conserva precio y club para que su dueño lo venda.
// - Entrenadores: también vienen de Biwenger (posición 5); si un equipo cambia de entrenador, el anterior pasa a «No disponible».
// Con DRY_RUN=1 solo enseña lo que cambiaría (y lo deja en biwenger-preview.json); no escribe nada.
import fs from 'node:fs';
import zlib from 'node:zlib';
import { parse } from 'csv-parse/sync';
import { norm, buildValueIndex, matchValueInfo, DEFAULT_VALUE, MIN_VALUE, COACH_VALUE } from './lib.mjs';
import { makeMatcher } from './results-lib.mjs';

const SA = process.env.FIREBASE_SERVICE_ACCOUNT;
const DRY = !!process.env.DRY_RUN;
const UPDATE_POS = !!process.env.UPDATE_POS; // cambia la posición de los emparejados a la de Biwenger (no entrenadores)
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

// 4) Emparejar (1º por id de Biwenger ya guardado; 2º coincidencia clara de nombre en su equipo; 3º el resto, con el
//    emparejador de resultados pero solo contra los jugadores que quedan libres, para que un «Pérez» no se quede con otro)
const isCoachBw = (bp) => !POS[bp.position];
const bwPl = bwPlayers.filter((bp) => !isCoachBw(bp)), bwCo = bwPlayers.filter(isCoachBw);
const live = prevPlayers.filter((p) => p.p !== 'ENT');
const byA = new Map(prevPlayers.map((p) => [p.a, p]));
const tcOf = (bp) => teamCode[bp.teamID] || teamCode[String(bp.teamID)] || null;
const nrm = (x) => norm(String(x || '').replace(/ı/g, 'i').replace(/İ/g, 'I'));
const namesOf = (bp) => [...new Set([nrm(bp.name), nrm(String(bp.slug || '').replace(/-/g, ' '))].filter(Boolean))];
const lev1 = (a, b) => { // distancia de edición ≤ 1
  if (a === b) return true; if (Math.abs(a.length - b.length) > 1) return false;
  let i = 0, j = 0, e = 0;
  while (i < a.length && j < b.length) { if (a[i] === b[j]) { i++; j++; continue; } if (++e > 1) return false; if (a.length > b.length) i++; else if (b.length > a.length) j++; else { i++; j++; } }
  return e + (a.length - i) + (b.length - j) <= 1;
};
// alias revisados a mano: biwenger-alias.json → { "Nombre en Biwenger|COD": "Nombre en el juego" } (o "nuevo" para que entre como jugador nuevo)
const alias = readJson('./biwenger-alias.json');
const claimed = new Map(), match = new Map(); // a → bp ; bp.id → {a, how}
const claim = (bp, a, how) => { claimed.set(a, bp); match.set(bp.id, { a, how }); };
const noTeam = [];
for (const bp of bwPl) { if (!tcOf(bp)) noTeam.push(bp.name); }
const byB = new Map(live.filter((p) => p.b != null).map((p) => [Number(p.b), p]));
for (const bp of bwPl) { const o = byB.get(Number(bp.id)); if (o && tcOf(bp)) claim(bp, o.a, 'b'); }
const tokOk = (nt, pt) => { const a = nt.length <= pt.length ? nt : pt, b = nt.length <= pt.length ? pt : nt; return a.every((t) => b.includes(t)) && (a.length >= 2 || a[0].length > 3); };
const free = () => live.filter((p) => !claimed.has(p.a)).map((p) => ({ ...p, nn: nrm(p.n), toks: nrm(p.n).split(' ') }));
const forced = new Set();
for (const bp of bwPl) {
  const tc = tcOf(bp); if (!tc || match.has(bp.id)) continue;
  const k = Object.keys(alias).find((k) => { const [n, c] = k.split('|'); return nrm(n) === nrm(bp.name) && String(c || '').toUpperCase() === tc; });
  if (!k) continue;
  if (String(alias[k]).toLowerCase() === 'nuevo') { forced.add(bp.id); continue; }
  const h = free().filter((p) => (p.t === tc && p.nn === nrm(alias[k])) || String(p.a) === String(alias[k]));
  if (h.length === 1) claim(bp, h[0].a, 'alias'); else console.warn('biwenger-alias.json: sin coincidencia única para', k);
}
for (const tier of ['exacto', 'palabras', 'casi']) {
  const fl = free();
  const want = new Map(); // a → [bp] (si dos de Biwenger quieren al mismo, no se da a ninguno en este paso)
  for (const bp of bwPl) {
    if (match.has(bp.id) || forced.has(bp.id)) continue; const tc = tcOf(bp); if (!tc) continue;
    const list = fl.filter((p) => p.t === tc);
    let h = [];
    for (const n of namesOf(bp)) { const nt = n.split(' ');
      h = list.filter((p) => tier === 'exacto' ? p.nn === n : tier === 'palabras' ? tokOk(nt, p.toks)
        // «casi»: el nombre del juego es una palabra del de Biwenger (Noé / Noé Carrillo), una es el principio de la otra
        // (Alti / Altimira, Reque / Requena) o una letra de diferencia (Brugui / Brugué, Belid / Belaid)
        : (p.toks.length === 1 && p.nn.length >= 3 && nt[0] === p.nn) || (() => {
          // solo se compara el apellido (última palabra); si los dos tienen nombre y apellido, la inicial tiene que coincidir
          const t = nt[nt.length - 1], u = p.toks[p.toks.length - 1];
          if (nt.length > 1 && p.toks.length > 1 && nt[0][0] !== p.toks[0][0]) return false;
          return (t.length >= 4 && u.length >= 4 && (t.startsWith(u) || u.startsWith(t))) || (t.length >= 5 && u.length >= 5 && lev1(t, u));
        })()); if (h.length === 1) break; }
    if (h.length === 1) want.set(h[0].a, [...(want.get(h[0].a) || []), bp]);
  }
  for (const [a, bps] of want) if (bps.length === 1) claim(bps[0], a, tier);
}
{
  const fl = live.filter((p) => !claimed.has(p.a));
  const m = makeMatcher(fl, {});
  const want = new Map();
  for (const bp of bwPl) {
    if (match.has(bp.id) || forced.has(bp.id)) continue; const tc = tcOf(bp); if (!tc) continue;
    const a = m(tc, namesOf(bp), null);
    if (a != null) want.set(a, [...(want.get(a) || []), bp]);
  }
  for (const [a, bps] of want) if (bps.length === 1) claim(bps[0], a, 'parecido');
}

// 5) Montar el catálogo nuevo
const idx = await (async () => {
  try {
    const rr = await fetch(VALUES_URL); if (!rr.ok) throw new Error('HTTP ' + rr.status);
    const rows = parse(zlib.gunzipSync(Buffer.from(await rr.arrayBuffer())).toString('utf8'), { columns: true, skip_empty_lines: true, relax_column_count: true });
    return buildValueIndex(rows);
  } catch (e) { console.warn('Sin valores de mercado para los nuevos (' + e.message + '): precio por posición.'); return null; }
})();
const label = {}; for (const t of prev.teams || []) label[t.c] = t.n;
const num = (bp) => { const v = bp.number ?? null; return v == null || v === '' ? null : Number(v); };
const players = [], nuevos = [], cambian = [], vuelven = [], sinDorsal = [], posDistinta = [], parecidos = [];
const keep = new Set();
for (const bp of bwPl) {
  const tc = tcOf(bp); if (!tc) continue;
  const pos = POS[bp.position];
  const mm = match.get(bp.id);
  if (num(bp) == null) sinDorsal.push(bp.name);
  if (mm) {
    const o = byA.get(mm.a); keep.add(mm.a);
    const q = { ...o, t: tc, b: Number(bp.id), num: num(bp) ?? (o.num ?? null) };
    delete q.x;
    if (o.x) vuelven.push(q);
    if (o.t !== tc) cambian.push(`${o.n}: ${o.t} → ${tc}`);
    if (mm.how === 'parecido' || mm.how === 'casi') parecidos.push(`${bp.name} (Biwenger) = ${o.n} (juego, ${tc})`);
    if (pos !== o.p) posDistinta.push(`${o.n} (${tc}): juego ${o.p} · Biwenger ${pos}${UPDATE_POS && o.p !== 'ENT' && pos !== 'ENT' ? ' → SE CAMBIA' : ''}`);
    if (UPDATE_POS && pos && pos !== o.p && o.p !== 'ENT' && pos !== 'ENT') q.p = pos;
    players.push(q);
  } else {
    const a = BW_OFFSET + Number(bp.id);
    if (byA.has(a)) { keep.add(a); const q = { ...byA.get(a), t: tc, b: Number(bp.id) }; delete q.x; players.push(q); continue; }
    // precio inicial: el de LaLiga Fantasy (Biwenger fantasyPrice, en euros) si lo hay; si no, Transfermarkt o por posición
    const mi = idx ? matchValueInfo(idx, bp.name, label[tc] || tc, pos) : null;
    const fp = bp.fantasyPrice > 0 ? Math.round(bp.fantasyPrice / 1e4) / 100 : null;
    const v = Math.max(MIN_VALUE, fp != null ? fp : Math.round(((mi && !mi.dubious) ? mi.val : DEFAULT_VALUE[pos]) * 100) / 100);
    const q = { a, n: bp.name, t: tc, p: pos, v, num: num(bp), b: Number(bp.id) };
    nuevos.push({ ...q, fp: bp.fantasyPrice, bwp: bp.price, mi: !!(mi && !mi.dubious), src: fp != null ? 'Fantasy' : (mi && !mi.dubious) ? 'Transfermarkt' : 'por posición' });
    players.push(q);
  }
}
// Entrenadores (Biwenger los trae con posición 5): mismo equipo y algún apellido en común = el mismo.
// Si el de Biwenger es otro, el anterior pasa a «No disponible» y el nuevo entra con id -(10.000.000 + id de Biwenger).
const coachesOut = [];
const prevCo = prevPlayers.filter((p) => p.p === 'ENT');
const sameCoach = (x, y) => { const a = norm(x).split(' ').filter((t) => t.length > 2), b = norm(y).split(' ').filter((t) => t.length > 2); return a.some((t) => b.includes(t)); };
const bwCoByTeam = {}; for (const bp of bwCo) { const tc = tcOf(bp); if (tc) bwCoByTeam[tc] = bp; }
for (const o of prevCo) {
  const bp = bwCoByTeam[o.t];
  if (o.x) { players.push(o); keep.add(o.a); continue; }
  if (!bp || sameCoach(bp.name, o.n) || (o.b != null && Number(o.b) === Number(bp.id))) { players.push(bp ? { ...o, b: Number(bp.id) } : o); keep.add(o.a); if (bp) bp._ok = 1; continue; }
  coachesOut.push(`${o.n} (${o.t}) → ${bp.name}`); players.push({ ...o, x: 1 }); keep.add(o.a);
}
for (const [tc, bp] of Object.entries(bwCoByTeam)) {
  if (bp._ok) continue;
  const a = -(BW_OFFSET + Number(bp.id));
  if (byA.has(a)) { const q = { ...byA.get(a), t: tc, b: Number(bp.id) }; delete q.x; players.push(q); keep.add(a); continue; }
  const q = { a, n: bp.name, t: tc, p: 'ENT', v: COACH_VALUE, num: null, b: Number(bp.id) };
  players.push(q); nuevos.push(q);
}
// Los que no están en Biwenger: no disponibles (nunca se borran)
const salen = [];
// salvo los de disponibles-manuales.json: siguen en LaLiga aunque Biwenger no los tenga (canteranos, filiales)
const manDisp = readJson('./disponibles-manuales.json');
for (const o of prevPlayers) if (!keep.has(o.a)) {
  if (manDisp[String(o.a)] != null) { const q = { ...o }; delete q.x; players.push(q); continue; }
  if (!o.x) salen.push(o); players.push({ ...o, x: 1 });
}
// ¿Alguno de los que salen está en la plantilla de algún mánager?
const owned = new Map();
try {
  for (const L of (await admin.firestore().collection('leagues').get()).docs) {
    for (const m of (await L.ref.collection('members').get()).docs) {
      const x = m.data() || {};
      for (const a of [...(x.squad || []), x.coach].filter((v) => v != null)) owned.set(Number(a), (owned.get(Number(a)) || 0) + 1);
    }
  }
} catch (e) { console.warn('No se pudieron leer las plantillas:', e.message); }

// 6) Informe
const how = {}; for (const v of match.values()) how[v.how] = (how[v.how] || 0) + 1;
console.log(`\n== EMPAREJADOS == ${match.size} de ${bwPl.length} jugadores de Biwenger: ${JSON.stringify(how)} · entrenadores en Biwenger: ${bwCo.length}`);
console.log(`\n== NUEVOS (${nuevos.length}) ==`);
for (const p of nuevos) console.log(`  + ${p.n} (${p.t}, ${p.p}) id ${p.a} · precio inicial ${Number(p.v).toFixed(2)} M (${p.src})${p.fp != null ? ` · Fantasy ${(p.fp / 1e6).toFixed(2)} M · Biwenger ${(p.bwp / 1e6).toFixed(2)} M` : ''}`);
console.log(`\n== CAMBIAN DE CLUB (${cambian.length}) ==`); for (const t of cambian) console.log('  ⇄ ' + t);
console.log(`\n== VUELVEN (${vuelven.length}) ==`); for (const p of vuelven) console.log(`  ↺ ${p.n} (${p.t})`);
console.log(`\n== SALEN → «No disponible» (${salen.length}) ==`); for (const p of salen) console.log(`  ✕ ${p.n} (${p.t}, ${p.p})${owned.get(Number(p.a)) ? ` · ¡EN ${owned.get(Number(p.a))} PLANTILLA(S)!` : ''}`);
const salenOwned = salen.filter((p) => owned.get(Number(p.a)));
console.log(`De los que salen, en alguna plantilla: ${salenOwned.length}`);
console.log('\n== POR EQUIPO: nuevos de Biwenger frente a los que salen (para cazar emparejamientos fallidos) ==');
for (const t of prev.teams || []) {
  const nu = nuevos.filter((p) => p.t === t.c && p.p !== 'ENT').map((p) => p.n), sa = salen.filter((p) => p.t === t.c && p.p !== 'ENT').map((p) => p.n);
  if (nu.length && sa.length) console.log(`  ${t.c}: nuevos [${nu.join(', ')}] · salen [${sa.join(', ')}]`);
}
if (coachesOut.length) { console.log('\n== ENTRENADORES QUE CAMBIAN =='); for (const t of coachesOut) console.log('  ' + t); }
if (parecidos.length) { console.log(`\n== EMPAREJADOS POR PARECIDO (${parecidos.length}): revisar ==`); for (const t of parecidos) console.log('  ? ' + t); }
if (noTeam.length) console.log(`\nSin equipo reconocido en Biwenger (${noTeam.length}, no se añaden):`, noTeam.slice(0, 30).join(', '));
console.log(`\n== POSICIÓN DISTINTA EN BIWENGER (${posDistinta.length}, ${UPDATE_POS ? "SE CAMBIA a la de Biwenger" : "no se cambia; activa «posiciones» para cambiarla"}) ==`); for (const t of posDistinta) console.log('  · ' + t);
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

// 6b) Fotos: si API-Football no tiene foto de un jugador (devuelve una silueta genérica, siempre la misma imagen) y en
// Biwenger sí la hay, se marca pb:1 para que la web y la app usen la de Biwenger. Si algo falla, se deja como estaba.
{
  const { createHash } = await import('node:crypto');
  const UA = { 'User-Agent': H['User-Agent'] };
  const img = async (u) => { for (let i = 0; i < 3; i++) { try { const r = await fetch(u, { headers: UA }); const b = Buffer.from(await r.arrayBuffer()); return { st: r.status, h: createHash('md5').update(b).digest('hex'), n: b.length }; } catch (e) { await new Promise((z) => setTimeout(z, 800)); } } return null; };
  const apiUrl = (q) => 'https://media.api-sports.io/football/' + (q.p === 'ENT' ? 'coachs/' + (-q.a) : 'players/' + q.a) + '.png';
  const cand = players.filter((q) => !q.x && q.b && Math.abs(q.a) < 1e7);
  // se miran todas las fotos de API-Football (también «No disponible»): la silueta de entrenador solo se ve repetida así
  const look = players.filter((q) => Math.abs(q.a) < 1e7);
  const res = new Map(); let k = 0;
  await Promise.all(Array.from({ length: 8 }, async () => { while (k < look.length) { const q = look[k++]; res.set(q.a, await img(apiUrl(q))); } }));
  // la silueta genérica es la imagen que más se repite (la misma para todos los que no tienen foto)
  const freq = {}; for (const r of res.values()) if (r && r.st === 200) freq[r.h] = (freq[r.h] || 0) + 1;
  const generic = new Set(Object.entries(freq).filter(([, n]) => n >= 3).map(([h]) => h));
  let on = 0, off = 0, sinFoto = [];
  for (const q of cand) {
    const r = res.get(q.a); if (!r) continue; // no se pudo comprobar: se deja como estaba
    const noApi = r.st !== 200 || generic.has(r.h) || r.n < 1500;
    if (!noApi) { if (q.pb) { delete q.pb; off++; } continue; }
    const bw = await img('https://cdn.biwenger.com/i/p/' + q.b + '.png');
    if (bw && bw.st === 200 && bw.n > 1500) { if (!q.pb) on++; q.pb = 1; } else { if (q.pb) { delete q.pb; off++; } sinFoto.push(`${q.n} (${q.t})`); }
  }
  console.log(`\n== FOTOS: ${players.filter((q) => q.pb).length} jugadores usan la foto de Biwenger (nuevos ${on}, quitados ${off}); sin foto en ningún sitio: ${sinFoto.length}${sinFoto.length ? ' → ' + sinFoto.join(', ') : ''}`);
}

// 7) Seguridad y guardado
const doc = { ...prev, players };
delete doc.updatedAt;
const size = Buffer.byteLength(JSON.stringify(doc));
console.log(`\nJugadores en el catálogo nuevo: ${players.length} (antes ${prevPlayers.length}). Tamaño: ${(size / 1024).toFixed(0)} KB`);
if (players.length < prevPlayers.length) { console.error('El catálogo nuevo tiene menos jugadores que el actual (no debería pasar). No se cambia nada.'); process.exit(1); }
if (size > 900 * 1024) { console.error('El documento supera el límite de Firestore.'); process.exit(1); }
const seenA = new Set(), dupA = []; for (const p of players) { if (seenA.has(p.a)) dupA.push(p.a); seenA.add(p.a); }
if (dupA.length) { console.error('Ids repetidos en el catálogo nuevo (no debería pasar):', dupA.join(', '), '. No se cambia nada.'); process.exit(1); }
if (DRY) {
  fs.writeFileSync('biwenger-preview.json', JSON.stringify({ nuevos, cambian, parecidos, salen: salen.map((p) => ({ a: p.a, n: p.n, t: p.t, en_plantillas: owned.get(Number(p.a)) || 0 })), posDistinta, doc }, null, 1));
  console.log('MODO PRUEBA: no se escribe nada en Firestore. Vista previa en biwenger-preview.json');
  process.exit(0);
}
// La primera vez salen de golpe los canteranos que API-Football metía en las plantillas: hace falta FORCE=1 a propósito.
if (salen.length > 60 && !process.env.FORCE) { console.error('Demasiados jugadores salen de golpe (¿falla el emparejamiento?). No se cambia nada.'); process.exit(1); }
// Copia de seguridad del catálogo anterior (para deshacer: copiar su contenido de vuelta a catalog/main)
const bk = 'backup-' + new Date().toISOString().slice(0, 16).replace(/[-:T]/g, '');
await admin.firestore().doc('catalog/' + bk).set(prev);
console.log('Copia del catálogo anterior en catalog/' + bk);
await ref.set({ ...doc, updatedAt: admin.firestore.FieldValue.serverTimestamp() });
console.log('Catálogo guardado en Firestore: catalog/main');
process.exit(0);
