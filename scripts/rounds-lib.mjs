// Foto de elegibilidad al empezar una jornada: quien tenga saldo negativo o menos de 11 jugadores
// alineados en ese momento no puntúa esa jornada.
import { coreMatches, currentRound, advTeams } from './results-lib.mjs';

export const MIN_LINEUP = 11;
export const lineupCount = (m) => ['POR', 'DEF', 'MED', 'DEL'].reduce((n, p) => n + ((m.lineup && m.lineup[p]) || []).filter((x) => x != null).length, 0);

// Devuelve { round, elig } si hay que hacer la foto de la jornada en curso (ya empezó y aún no existe), o null.
// done: Map jornada → true si la foto ya incluye el once (si es una foto antigua sin once, se rehace una vez).
export function planRound({ now, matches, members, done }) {
  if (!matches || !matches.length) return null;
  const round = currentRound(matches, now);
  const core = coreMatches(matches, now).filter((m) => m.r === round);
  if (!core.length) return null;
  const start = Math.min(...core.map((m) => +new Date(m.d)));
  if (now < start || (done.get ? done.get(round) === true : done.has(round))) return null;
  return { round, start, elig: snapMembers(members) };
}

// Foto de elegibilidad y once de cada mánager (la usan la jornada normal y la primera parte de una jornada adelantada).
export function snapMembers(members) {
  const elig = {};
  for (const [uid, m] of Object.entries(members)) {
    const n = lineupCount(m), neg = (+m.cash || 0) < -1e-9;
    const lu = {};
    for (const p of ['POR', 'DEF', 'MED', 'DEL']) lu[p] = ((m.lineup && m.lineup[p]) || []).map((x) => (x == null ? null : x));
    // banquillo al empezar la jornada (para las sustituciones automáticas): jugadores de campo que no están en el once
    const inL = new Set(); for (const p of ['POR', 'DEF', 'MED', 'DEL']) for (const x of lu[p]) if (x != null) inL.add(String(x));
    const bn = [], rl = {};
    for (const a of m.squad || []) {
      if (a == null || +a < 0 || inL.has(String(a)) || (m.coach != null && String(m.coach) === String(a))) continue;
      bn.push(a); if (m.role && m.role[a]) rl[a] = m.role[a];
    }
    // el mánager ordena sus suplentes (m.bo): los que no estén en esa lista van detrás, en el orden de la plantilla
    const bo = Array.isArray(m.bo) ? m.bo.map(String) : [];
    if (bo.length) bn.sort((x, y) => { const a = bo.indexOf(String(x)), b = bo.indexOf(String(y)); return (a < 0 ? 1e9 : a) - (b < 0 ? 1e9 : b); });
    elig[uid] = { ok: !neg && n >= MIN_LINEUP, n, neg, lu, cp: m.cap == null ? null : m.cap, co: m.coach == null ? null : m.coach, bn, rl };
  }
  return elig;
}

// Fotos pendientes de la PRIMERA PARTE de jornadas con partidos adelantados (una por jornada, al empezar el primer adelantado).
// done: Set/Map de jornadas que ya tienen foto de adelantados. Devuelve [{round, start, elig}].
export function planAdvRound({ now, matches, members, done }) {
  const out = [], by = {};
  for (const m of matches || []) if (m && m.adv && m.st !== 'ppd') (by[m.r] = by[m.r] || []).push(+new Date(m.d));
  for (const [r, ts] of Object.entries(by)) {
    const start = Math.min(...ts);
    if (now < start || (done.get ? done.get(+r) === true : done.has(+r))) continue;
    out.push({ round: +r, start, elig: snapMembers(members) });
  }
  return out;
}


// Sustituciones automáticas: si un titular no juega (su partido ya acabó y no puntúa), entra el primer suplente de su misma
// línea que sí jugó. Sin banquillo en la foto (jornadas antiguas) no hay sustituciones.
// L: {lu, bn, rl}   ctx: { played(a), done(a), line(a, rl) }   →  [{out, in, pos}]
export function subsFor(L, ctx) {
  const res = [];
  if (!L || !Array.isArray(L.bn) || !L.bn.length) return res;
  // solo cuenta el PRIMER suplente de cada línea, y solo si algún titular de esa línea no jugó
  for (const pos of ['POR', 'DEF', 'MED', 'DEL']) {
    const head = L.bn.find((x) => ctx.line(x, L.rl) === pos);
    if (head == null || !ctx.played(head)) continue;
    const out = ((L.lu && L.lu[pos]) || []).find((a) => a != null && ctx.done(a) && !ctx.played(a));
    if (out != null) res.push({ out, in: head, pos });
  }
  return res;
}

// ---- Cierre de jornadas en el servidor: así la clasificación no depende de que cada mánager abra la app.
// Jornadas terminadas = todas sus partidos "de la jornada" jugados (>= 6 partidos), igual que en la app.
export function doneRounds(matches, now = Date.now()) {
  const by = {};
  for (const m of coreMatches(matches, now)) { const b = (by[m.r] = by[m.r] || { n: 0, d: 0 }); b.n++; if (m.st === 'post') b.d++; }
  return Object.keys(by).map(Number).filter((r) => by[r].n >= 6 && by[r].d === by[r].n).sort((a, b) => a - b);
}

const POS4 = ['POR', 'DEF', 'MED', 'DEL'];
// Puntos totales = jornadas cerradas + primera parte (adelantados) de las jornadas que aún no están cerradas.
export function totalPts(rp, advPts) {
  let t = 0;
  for (const k of Object.keys(rp || {})) t += +rp[k] || 0;
  for (const k of Object.keys(advPts || {})) if ((rp || {})[k] == null) t += +advPts[k] || 0;
  return t;
}
// Puntos de un once en la jornada r. part: null = todo (jornada normal); 'rest' = sin los equipos que tienen partido adelantado
// (su parte ya se contó); 'only' = solo esos equipos (primera parte). E = Set de códigos de equipo adelantados.
function scoreOnce({ L, bn, rl, r, capOn, pj, cj, has, base, E, part, done }) {
  let lu = L.lu, co = L.co, cp = L.cp;
  if (part) {
    const inE = (a) => { const t = base[a] && base[a].t; return !!(t && E && E.has(t)); };
    const keep = (a) => (part === 'only' ? inE(a) : !inE(a));
    lu = {}; for (const p of POS4) lu[p] = (L.lu[p] || []).map((a) => (a != null && keep(a) ? a : null));
    co = co != null && keep(co) ? co : null; cp = cp != null && keep(cp) ? cp : null;
    bn = Array.isArray(bn) ? bn.filter(keep) : bn;
  }
  let pts = 0;
  for (const p of POS4) for (const a of lu[p] || []) if (a != null) pts += pj(a, r) * (capOn && cp != null && String(a) === String(cp) ? 2 : 1);
  if (co != null) pts += cj(co, r);
  for (const s of subsFor({ lu, bn, rl }, { played: has, done: done || (() => true), line: (b, rl2) => (rl2 && rl2[b]) || (base[b] && base[b].p) })) pts += pj(s.in, r);
  return pts;
}
const ctxOf = (season, base) => {
  const pj = (a, r) => ((season.pl && season.pl[a] && season.pl[a].j) || {})[r] || 0;
  const cj = (a, r) => { const t = base[a] && base[a].t; return ((season.coach && season.coach[t] && season.coach[t].j) || {})[r] || 0; };
  const has = (r) => (a) => { const j = season.pl && season.pl[a] && season.pl[a].j; return !!j && j[r] != null; };
  return { pj, cj, has };
};
const onceOf = (e, m) => (e && e.lu ? { lu: e.lu, cp: e.cp, co: e.co } : { lu: m.lineup || {}, cp: m.cap == null ? null : m.cap, co: m.coach == null ? null : m.coach });

// Liga creada con una jornada ya empezada: esa jornada no cuenta para nadie (la liga empieza en la siguiente).
// born = instante de creación de la liga (ms). Devuelve la primera jornada que cuenta (0 si no hay dato).
export function bornRound(matches, born) {
  if (!born) return 0;
  const f = {};
  for (const m of matches || []) { if (m.adv || m.r == null || !m.d) continue; const t = +new Date(m.d); if (f[m.r] == null || t < f[m.r]) f[m.r] = t; }
  let best = 0;
  for (const r of Object.keys(f)) if (f[r] < born && +r + 1 > best) best = +r + 1;
  return best;
}
// Jornadas cuyos partidos ADELANTADOS empezaron antes de crear la liga: esa primera parte no cuenta para la liga (vale 0).
export function bornAdvRounds(matches, born) {
  if (!born) return [];
  const f = {};
  for (const m of matches || []) { if (!m.adv || m.r == null || !m.d) continue; const t = +new Date(m.d); if (f[m.r] == null || t < f[m.r]) f[m.r] = t; }
  return Object.keys(f).filter((r) => f[r] < born).map(Number);
}
// Sube r0 hasta bornRound solo a quien aún no tiene ninguna jornada apuntada en ese tramo (no toca historiales ya cerrados).
export function bornAdjust(members, br) {
  if (!br) return members;
  const out = {};
  for (const [uid, m] of Object.entries(members)) {
    const rp = m.rp || {};
    out[uid] = (m.r0 != null && m.r0 < br && !Object.keys(rp).some((k) => +k >= m.r0 && +k < br)) ? { ...m, r0: br } : m;
  }
  return out;
}
// ---- Liga de ligas: media de puntos por mánager de una liga en cada jornada (lstats/{liga}) ----
// members con sus rp ya cerrados; br = primera jornada de la liga (bornRound). live = {r, pl:{a:pts}, coach:{equipo:pts}}
// con los puntos provisionales de la jornada en juego: se calcula la media provisional con la foto de la jornada (snaps[r]).
// Cuentan los mánagers desde su r0; quien no cumple (ok:false) suma 0, como al cerrar la jornada.
export function leagueStats({ members, matches, snaps = {}, season, base, capOn = false, live = null, br = 0 }) {
  const sums = {}, ns = {};
  const from = (m) => Math.max(m.r0 == null ? 1e9 : m.r0, br || 0);
  for (const m of Object.values(members)) {
    for (const [k, v] of Object.entries(m.rp || {})) { const r = +k; if (r < from(m) || v == null) continue; sums[r] = (sums[r] || 0) + (+v || 0); ns[r] = (ns[r] || 0) + 1; }
  }
  const avg = {}; for (const r of Object.keys(sums)) avg[r] = Math.round((sums[r] / ns[r]) * 10) / 10;
  let lv = null;
  if (live && live.r) {
    const r = live.r, sn = snaps[r] || {}, E = advTeams(matches)[r];
    const { pj, cj, has } = ctxOf(season, base);
    const lp = live.pl || {}, lc = live.coach || {};
    const pjL = (a, rr) => pj(a, rr) + (rr === r ? (lp[a] || 0) : 0);
    const cjL = (a, rr) => { const t = base[a] && base[a].t; return cj(a, rr) + (rr === r && t ? (lc[t] || 0) : 0); };
    const playedL = (a) => has(r)(a) || lp[a] != null;
    const doneT = (a) => { const t = base[a] && base[a].t; const ms = (matches || []).filter((m) => m.r === r && (m.h === t || m.a === t)); return ms.length > 0 && ms.every((m) => m.st === 'post'); };
    let s = 0, n = 0;
    for (const [uid, m] of Object.entries(members)) {
      if (r < from(m)) continue;
      if ((m.rp || {})[r] != null) { s += +m.rp[r] || 0; n++; continue; }
      const e = sn[uid]; if (!e) continue; // sin foto de la jornada: entró tarde, no puntúa
      let pts = E ? ((m.adv || {})[r] || 0) : 0;
      if (e.ok !== false) pts += scoreOnce({ L: onceOf(e, m), bn: e.bn, rl: e.rl, r, capOn, pj: pjL, cj: cjL, has: playedL, base, E, part: E ? 'rest' : null, done: doneT });
      s += pts; n++;
    }
    if (n) lv = { r, avg: Math.round((s / n) * 10) / 10, n };
  }
  return { avg, live: lv };
}
// members: {uid:{rp,adv,r0,lineup,cap,coach,tot}}, snaps: {round:{uid:{ok,lu,cp,co}}}, season: {pl:{a:{j}},coach:{team:{j}}}, base: {a:{t}}
// Devuelve {uid:{rp:{r:pts}, tot, j}} solo con las jornadas que faltaban.
// Si la jornada tuvo partidos adelantados, su primera parte ya está en m.adv[r] y aquí solo se suma el resto de equipos.
export function planSettle({ matches, now = Date.now(), members, snaps = {}, season, base, capOn = false }) {
  const done = doneRounds(matches, now), out = {}, advT = advTeams(matches);
  const { pj, cj, has } = ctxOf(season, base);
  for (const [uid, m] of Object.entries(members)) {
    if (m.r0 == null) continue;
    const rp = { ...(m.rp || {}) }; let add = false;
    for (const r of done) {
      if (r < m.r0 || rp[r] != null) continue;
      const e = (snaps[r] || {})[uid], E = advT[r];
      let pts = E ? ((m.adv || {})[r] || 0) : 0;
      if (!(e && e.ok === false)) {
        const L = onceOf(e, m);
        pts += scoreOnce({ L, bn: e && e.bn, rl: e && e.rl, r, capOn, pj, cj, has: has(r), base, E, part: E ? 'rest' : null });
      }
      rp[r] = pts; add = true;
    }
    if (!add) continue;
    const ks = Object.keys(rp).map(Number).sort((x, y) => x - y);
    out[uid] = { rp, tot: totalPts(rp, m.adv), j: rp[ks[ks.length - 1]], added: ks.filter((k) => (m.rp || {})[k] == null) };
  }
  return out;
}

// Cierre de la PRIMERA PARTE de las jornadas con partidos adelantados: cuando todos los adelantados de la jornada han
// terminado y sus puntos ya están guardados (scored(id)). Cuenta solo a los jugadores/entrenadores de esos equipos,
// con el once de la foto hecha al empezar el primer adelantado. Devuelve {uid:{adv:{r:pts}, tot, added:[r]}}.
export function planAdvSettle({ matches, members, snaps = {}, season, base, capOn = false, scored }) {
  const advT = advTeams(matches), out = {}, ready = [];
  for (const r of Object.keys(advT).map(Number)) {
    const ms = matches.filter((m) => m.adv && m.r === r && m.st !== 'ppd');
    if (ms.length && ms.every((m) => m.st === 'post' && (!scored || scored(m.id)))) ready.push(r);
  }
  if (!ready.length) return out;
  const { pj, cj, has } = ctxOf(season, base);
  for (const [uid, m] of Object.entries(members)) {
    if (m.r0 == null) continue;
    const adv = { ...(m.adv || {}) }; let add = false;
    for (const r of ready) {
      if (r < m.r0 || adv[r] != null || (m.rp && m.rp[r] != null)) continue; // jornada ya cerrada entera: nada que añadir
      const sn = snaps[r] || {}, e = sn[uid];
      let pts = 0;
      if (Object.keys(sn).length && !e) pts = 0;                  // entró en la liga después de la foto: no puntúa esa parte
      else if (!(e && e.ok === false)) pts = scoreOnce({ L: onceOf(e, m), bn: e && e.bn, rl: e && e.rl, r, capOn, pj, cj, has: has(r), base, E: advT[r], part: 'only' });
      adv[r] = pts; add = true;
    }
    if (!add) continue;
    out[uid] = { adv, tot: totalPts(m.rp, adv), added: ready.filter((r) => (m.adv || {})[r] == null && adv[r] != null) };
  }
  return out;
}

// Prima por puntos: al cerrar cada jornada se ingresa «puntos × prima» (la prima la fija el admin).
// members: {uid:{rp,r0,cash,bp,rev}}  → {uid:{cash, bp, credit, rounds}}  (cada jornada se paga una sola vez)
export function planBonus({ matches, now = Date.now(), members, bonus }) {
  const out = {};
  if (!(bonus > 0)) return out;
  const done = new Set(doneRounds(matches, now));
  for (const [uid, m] of Object.entries(members)) {
    if (m.r0 == null) continue;
    const bp = { ...(m.bp || {}) }, rounds = []; let credit = 0;
    for (const [r, pts] of Object.entries(m.rp || {})) {
      if (!done.has(+r) || +r < m.r0 || bp[r]) continue;
      credit += Math.max(0, +pts || 0) * bonus; bp[r] = true; rounds.push(+r);
    }
    if (!rounds.length) continue;
    credit = Math.round(credit * 100) / 100;
    out[uid] = { cash: Math.round(((+m.cash || 0) + credit) * 100) / 100, bp, credit, rounds: rounds.sort((a, b) => a - b) };
  }
  return out;
}

// ---- 11 ideal: el mejor once de cada jornada entre TODOS los jugadores (1 portero + la mejor formación posible).
export const FORMS = { '4-4-2': [4, 4, 2], '4-3-3': [4, 3, 3], '3-5-2': [3, 5, 2], '3-4-3': [3, 4, 3], '4-5-1': [4, 5, 1], '5-3-2': [5, 3, 2], '5-4-1': [5, 4, 1] };
// season.pl:{a:{j:{r:pts}}}, base:{a:{p}} → {f, ids:[a...], pts} o null si no hay once completo
export function idealXI(season, base, round) {
  const by = { POR: [], DEF: [], MED: [], DEL: [] };
  for (const [a, x] of Object.entries(season.pl || {})) {
    const pos = base[a] && base[a].p, v = x && x.j && x.j[round];
    if (by[pos] && v != null) by[pos].push({ a: +a, v });
  }
  for (const k in by) by[k].sort((x, y) => y.v - x.v || x.a - y.a);
  let best = null;
  for (const [f, [d, m, l]] of Object.entries(FORMS)) {
    if (by.POR.length < 1 || by.DEF.length < d || by.MED.length < m || by.DEL.length < l) continue;
    const pick = [...by.POR.slice(0, 1), ...by.DEF.slice(0, d), ...by.MED.slice(0, m), ...by.DEL.slice(0, l)];
    const pts = pick.reduce((s, x) => s + x.v, 0);
    if (!best || pts > best.pts) best = { f, ids: pick.map((x) => x.a), pts };
  }
  return best;
}
// Calcula los onces ideales de las jornadas terminadas que faltan. have: {r:{...}} ya guardados.
export function planIdeal({ matches, now = Date.now(), season, base, have = {} }) {
  const out = {};
  for (const r of doneRounds(matches, now)) { if (have[r]) continue; const x = idealXI(season, base, r); if (x) out[r] = x; }
  return out;
}
// Plantilla de un mánager en la foto de la jornada (once + banquillo al empezar). Con la plantilla bloqueada, un jugador
// fichado a mitad de jornada sigue siendo del mánager de origen hasta que acaba. Sin foto con banquillo: null.
export function snapSquad(e) {
  if (!e || !e.lu || !Array.isArray(e.bn)) return null;
  const s = new Set();
  for (const p of ['POR', 'DEF', 'MED', 'DEL']) for (const x of e.lu[p] || []) if (x != null) s.add(String(x));
  for (const x of e.bn) if (x != null) s.add(String(x));
  return s;
}
// Paga por cada jugador de la plantilla que está en el once ideal. members:{uid:{squad,r0,cash,ip}}, ideal:{r:{ids}}, per: M por jugador
// snaps: {r:{uid:foto}}: se usa la plantilla de la foto de esa jornada (si no hay, la actual).
// Cada jornada se trata una sola vez (ip[r] = nº de jugadores cobrados; 0 si el admin no tenía prima activada).
export function payIdeal({ members, ideal, per, snaps = {} }) {
  const out = {};
  for (const [uid, m] of Object.entries(members)) {
    if (m.r0 == null) continue;
    const ip = { ...(m.ip || {}) }, rounds = []; let credit = 0, n = 0;
    const sq = new Set((m.squad || []).map(String));
    for (const r of Object.keys(ideal).map(Number).sort((a, b) => a - b)) {
      if (r < m.r0 || ip[r] != null) continue;
      const own = snapSquad((snaps[r] || {})[uid]) || sq;
      const c = ideal[r].ids.filter((a) => own.has(String(a))).length;
      ip[r] = per > 0 ? c : 0;
      if (per > 0 && c) { credit += c * per; n += c; rounds.push({ r, c }); }
      else if (per <= 0 || !c) rounds.push({ r, c: 0, none: true });
    }
    if (!rounds.length) continue;
    credit = Math.round(credit * 100) / 100;
    out[uid] = { ip, credit, n, rounds: rounds.filter((x) => !x.none), cash: Math.round(((+m.cash || 0) + credit) * 100) / 100 };
  }
  return out;
}
