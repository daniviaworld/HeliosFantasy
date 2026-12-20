// Lógica pura de resultados y puntos (sin red ni Firebase) a partir de los datos de ESPN.
import { norm } from './lib.mjs';

// ---- Fórmula Helios (la misma que se ve en Ajustes de la app)
export const FORMULA = {
  goal: { POR: 6, DEF: 6, MED: 5, DEL: 4, ENT: 0 },
  assist: 3, minutes60: 2, cleanSheet: 4, penScored: 3, penMissed: -2, yellow: -1, red: -3, ownGoal: -2,
};
// Reglas nuevas (goles en contra y puntos Helios): solo cuentan desde esta jornada, las anteriores no se tocan.
export const V2_FROM = 11;
export const COACH = { win: 5, draw: 2, loss: 0 };
// Reglas de LaLiga Fantasy (con las estadísticas detalladas de ESPN): desde esta jornada. Las anteriores no se tocan.
export const V3_FROM = 16;
export const FANTASY = {
  goal: { POR: 6, DEF: 6, MED: 5, DEL: 4, ENT: 0 }, cleanSheet: { POR: 4, DEF: 3, MED: 2, DEL: 1, ENT: 0 },
  concEvery: 2, conc: { POR: -2, DEF: -2, MED: -1, DEL: -1, ENT: 0 }, lostEvery: { POR: 8, DEF: 8, MED: 10, DEL: 12, ENT: 99 },
  assist: 3, chance: 1, penMissed: -2, penSaved: 5, penWon: 2, penConceded: -2, yellow: -1, secondYellow: -1, red: -3, ownGoal: -2,
  savesEvery: 2, sotEvery: 2, dribblesEvery: 2, crossesEvery: 2, recEvery: 5, clearEvery: 3,
};

// Goles en contra (POR/DEF con >60': -1 por cada 2 encajados) y puntos Helios 0-4 (paradas, tiros a puerta, faltas recibidas, victoria).
export function extras(s, pos) {
  if (!s || !s.v2) return { conc: 0, hel: 0, cg: 0 };
  const min = s.minutes || 0, cg = s.conceded | 0;
  const conc = ((pos === 'POR' || pos === 'DEF') && min > 60) ? -Math.floor(cg / 2) : 0;
  let h = 0;
  const sv = s.saves | 0; if (pos === 'POR') h += sv >= 7 ? 3 : sv >= 5 ? 2 : sv >= 3 ? 1 : 0;
  const sot = Math.max(0, (s.sot | 0) - (s.goals | 0)); h += sot >= 3 ? 2 : sot === 2 ? 1 : 0;
  if ((s.fsuf | 0) >= 3) h += 1;
  if (s.win && min >= 90) h += 1;
  return { conc, hel: Math.max(0, Math.min(4, h)), cg };
}
// Desglose con las reglas de Fantasy: [clave, cantidad, puntos]. La web y la app enseñan lo mismo a partir de statArr.
export function fantasyRows(s, pos) {
  const F = FANTASY, m = s.minutes || 0, x = s.x || {}, cg = s.cg | 0, k = (n, e) => Math.floor((n || 0) / e);
  const red = (s.red || 0) - (x.y2 || 0) > 0 ? 1 : 0; // la doble amarilla no cuenta como roja directa
  return [
    ['min', m, m > 0 ? (m >= 60 ? 2 : 1) : 0],
    ['gol', s.goals || 0, (s.goals || 0) * (F.goal[pos] || 0)],
    ['asis', s.assists || 0, (s.assists || 0) * F.assist],
    ['ocas', x.ch || 0, (x.ch || 0) * F.chance],
    ['cent', x.cr || 0, k(x.cr, F.crossesEvery)],
    ['ppro', x.pw || 0, (x.pw || 0) * F.penWon],
    ['pcom', x.pc || 0, (x.pc || 0) * F.penConceded],
    ['ppar', x.ps || 0, (x.ps || 0) * F.penSaved],
    ['par', x.sv || 0, pos === 'POR' ? k(x.sv, F.savesEvery) : 0],
    ['desp', x.cl || 0, k(x.cl, F.clearEvery)],
    ['pfal', s.penMissed || 0, (s.penMissed || 0) * F.penMissed],
    ['prop', s.ownGoals || 0, (s.ownGoals || 0) * F.ownGoal],
    ['enc', cg, m >= 60 && cg === 0 ? (F.cleanSheet[pos] || 0) : k(cg, F.concEvery) * (F.conc[pos] || 0)],
    ['ama', Math.max(0, (s.yellow || 0) - (x.y2 || 0)), Math.max(0, (s.yellow || 0) - (x.y2 || 0)) * F.yellow],
    ['ama2', x.y2 || 0, (x.y2 || 0) * F.secondYellow],
    ['roja', red, red * F.red],
    ['tiro', x.sot || 0, k(x.sot, F.sotEvery)],
    ['reg', x.dr || 0, k(x.dr, F.dribblesEvery)],
    ['rec', x.rc || 0, k(x.rc, F.recEvery)],
    ['perd', x.lo || 0, -k(x.lo, F.lostEvery[pos] || 99)],
    ['dazn', x.dz || 0, x.dz || 0],
  ];
}
export function playerPoints(s, pos) {
  if (s && s.v3) return fantasyRows(s, pos).reduce((a, r) => a + r[2], 0);
  const g = FORMULA.goal[pos] || 0;
  let p = 0;
  p += (s.goals || 0) * g;
  p += (s.assists || 0) * FORMULA.assist;
  if ((s.minutes || 0) > 60) p += FORMULA.minutes60;
  if (s.cleanSheet && (pos === 'POR' || pos === 'DEF') && (s.minutes || 0) > 60) p += FORMULA.cleanSheet;
  p += (s.penScored || 0) * FORMULA.penScored + (s.penMissed || 0) * FORMULA.penMissed;
  p += (s.yellow || 0) * FORMULA.yellow + (s.red || 0) * FORMULA.red;
  p += (s.ownGoals || 0) * FORMULA.ownGoal;
  const x = extras(s, pos); p += x.conc + x.hel;
  return p;
}
// Estadísticas de un jugador en un partido, en formato compacto para guardar (desglose de puntos en la app):
// [minutos, goles, asistencias, penaltis marcados, penaltis fallados, amarillas, rojas, goles en propia, portería a cero]
// Desde la jornada 11 se añaden 3 valores: [9] puntos por goles en contra, [10] puntos Helios, [11] goles encajados.
// Desde la jornada 16 (reglas de Fantasy) se añaden más valores: [12] = 3 (marca de versión), [13] ocasiones (asistencias sin gol),
// [14] balones al área, [15] penaltis provocados, [16] penaltis cometidos, [17] penaltis parados, [18] paradas, [19] despejes,
// [20] segundas amarillas, [21] tiros a puerta, [22] regates, [23] recuperaciones, [24] posesiones perdidas, [25] puntos DAZN.
// En esas filas [9] y [10] valen 0 y [11] son los goles encajados con el jugador en el campo.
export function statArr(s) {
  const a = [s.minutes | 0, s.goals | 0, s.assists | 0, s.penScored | 0, s.penMissed | 0, s.yellow | 0, s.red | 0, s.ownGoals | 0, s.cleanSheet ? 1 : 0];
  if (s.v3) { const x = s.x || {}; a.push(0, 0, s.cg | 0, 3, x.ch | 0, x.cr | 0, x.pw | 0, x.pc | 0, x.ps | 0, x.sv | 0, x.cl | 0, x.y2 | 0, x.sot | 0, x.dr | 0, x.rc | 0, x.lo | 0, x.dz | 0); }
  else if (s.v2) { const x = extras(s, s.pos); a.push(x.conc, x.hel, x.cg); }
  return a;
}
// Inversa de statArr para una fila de las reglas de Fantasy (la usa el desglose de la web y la app).
export function statObj(a) {
  return { v3: true, minutes: a[0] | 0, goals: a[1] | 0, assists: a[2] | 0, penScored: a[3] | 0, penMissed: a[4] | 0, yellow: a[5] | 0, red: a[6] | 0, ownGoals: a[7] | 0, cg: a[11] | 0,
    x: { ch: a[13] | 0, cr: a[14] | 0, pw: a[15] | 0, pc: a[16] | 0, ps: a[17] | 0, sv: a[18] | 0, cl: a[19] | 0, y2: a[20] | 0, sot: a[21] | 0, dr: a[22] | 0, rc: a[23] | 0, lo: a[24] | 0, dz: a[25] | 0 } };
}
// Suma dos filas de estadísticas (jugador con dos partidos en la misma jornada).
export function addStat(a, b) {
  if (!a) return b.slice();
  const n = Math.max(a.length, b.length), o = [];
  for (let i = 0; i < n; i++) o.push(i === 8 || i === 11 || i === 12 ? Math.max(a[i] || 0, b[i] || 0) : (a[i] || 0) + (b[i] || 0));
  return o;
}
export function coachPoints(own, other) { return own > other ? COACH.win : own === other ? COACH.draw : COACH.loss; }

// ---- equipos de ESPN -> siglas del catálogo
export function makeTeamMap(wanted, catalogTeams) {
  const byLabel = {};
  for (const t of catalogTeams) byLabel[norm(t.n)] = t.c;
  const m = {};
  for (const w of wanted) {
    const code = byLabel[norm(w.label)];
    if (!code) continue;
    for (const n of w.names.concat([w.label])) m[norm(n)] = code;
  }
  return (name) => m[norm(name)] || null;
}

// ---- calendario
export function parseScoreboard(json) {
  const out = [];
  for (const e of (json && json.events) || []) {
    const c = e.competitions && e.competitions[0];
    if (!c || !c.competitors) continue;
    const home = c.competitors.find((x) => x.homeAway === 'home'), away = c.competitors.find((x) => x.homeAway === 'away');
    if (!home || !away) continue;
    const t = (e.status && e.status.type) || (c.status && c.status.type) || {};
    const stt = e.status || c.status || {};
    let min = null;
    if (/HALF/i.test(t.name || '') && !/FIRST|SECOND|2ND|1ST/i.test(t.name || '')) min = 45;
    else if (typeof stt.clock === 'number' && stt.clock > 0) min = Math.floor(stt.clock / 60) + (stt.clock % 60 ? 1 : 0);
    else { const mm = /(\d+)(?:\s*'?\s*\+\s*(\d+))?/.exec(stt.displayClock || ''); if (mm) min = +mm[1] + (+mm[2] || 0); }
    out.push({
      min,
      id: String(e.id), d: e.date,
      h: { id: String(home.team.id), n: home.team.displayName, s: +home.score || 0 },
      a: { id: String(away.team.id), n: away.team.displayName, s: +away.score || 0 },
      st: t.completed ? 'post' : (/POSTPONED|CANCEL|SUSPENDED|ABANDON/i.test(t.name || '') ? 'ppd' : (t.state === 'in' ? 'in' : 'pre')),
    });
  }
  return out;
}

// Jornada = número de partido de cada equipo (aguanta aplazamientos de forma aproximada).
// Jornadas: 1) se agrupan los partidos por ventanas de fechas (<=4 días desde el primero y sin repetir equipo);
// 2) los grupos "completos" (>=6 partidos) son las jornadas reales, numeradas por orden;
// 3) un partido suelto (aplazado) se asigna a la primera jornada real en la que ninguno de sus dos equipos jugó;
//    si no hay ninguna (final del calendario aún incompleto) abre una jornada nueva.
export function assignRounds(matches, minFull = 6) {
  const sorted = matches.slice().sort((x, y) => x.d.localeCompare(y.d) || x.id.localeCompare(y.id));
  const DAY = 86400000, clusters = [];
  for (const m of sorted) {
    const t = +new Date(m.d);
    let c = null;
    for (let i = clusters.length - 1; i >= 0 && i >= clusters.length - 2; i--) {
      const C = clusters[i];
      if (t - C.start <= 4 * DAY && !C.teams.has(m.h.id) && !C.teams.has(m.a.id)) { c = C; break; }
    }
    if (!c) { c = { start: t, teams: new Set(), ms: [] }; clusters.push(c); }
    c.teams.add(m.h.id); c.teams.add(m.a.id); c.ms.push(m);
  }
  const rounds = [];            // jornadas reales
  const loose = [];
  for (const c of clusters) {
    if (c.ms.length >= minFull) rounds.push({ teams: new Set(c.teams), ms: c.ms.slice() });
    else loose.push(...c.ms);
  }
  const extra = [];             // jornadas nuevas al final
  for (const m of loose.sort((x, y) => x.d.localeCompare(y.d))) {
    let r = rounds.find((R) => !R.teams.has(m.h.id) && !R.teams.has(m.a.id));
    if (!r) r = extra.find((R) => !R.teams.has(m.h.id) && !R.teams.has(m.a.id));
    if (!r) { r = { teams: new Set(), ms: [] }; extra.push(r); }
    r.teams.add(m.h.id); r.teams.add(m.a.id); r.ms.push(m);
  }
  const all = rounds.concat(extra);
  all.forEach((R, i) => R.ms.forEach((m) => { m.r = i + 1; }));
  return sorted;
}
// Un partido pendiente cuya hora ya pasó hace horas, o marcado como aplazado, se considera aplazado.
export function isLate(m, now = Date.now()) {
  return m.st === 'ppd' || (m.st === 'pre' && +new Date(m.d) < now - 6 * 3600e3);
}
// Partidos "de la jornada" (no aplazados): a <=4 días del primero de su jornada y no aplazados.
export function coreMatches(matches, now = Date.now()) {
  const first = {};
  for (const m of matches) { if (m.adv || isLate(m, now)) continue; const t = +new Date(m.d); if (first[m.r] == null || t < first[m.r]) first[m.r] = t; }
  return matches.filter((m) => !m.adv && !isLate(m, now) && first[m.r] != null && +new Date(m.d) - first[m.r] <= 4 * 86400000);
}
// ---- Partidos ADELANTADOS: un partido de la jornada R que se juega antes de que empiece una jornada anterior
// (p. ej. los de la 23 que se juegan en diciembre por la Supercopa). Son la «primera parte» de su jornada:
// no forman parte de su núcleo (la jornada se cierra con el resto), tienen su propia foto del once y su propio cierre.
// Marca m.adv = true. Una jornada anterior solo cuenta como referencia si tiene >= 6 partidos.
export function markAdvanced(matches, keep = new Set()) {
  const start = {}, cnt = {};
  for (const m of matches) { if (m.st === 'ppd') continue; const t = +new Date(m.d); cnt[m.r] = (cnt[m.r] || 0) + 1; if (start[m.r] == null || t < start[m.r]) start[m.r] = t; }
  const full = Object.keys(cnt).map(Number).filter((r) => cnt[r] >= 6).sort((x, y) => x - y);
  // jornadas ya terminadas por completo (>= 6 partidos, todos jugados): sus partidos sueltos antiguos NO son adelantados (no se toca el pasado)
  // salvo las que ya estaban marcadas como adelantadas cuando aún estaban pendientes (keep), para que sigan así hasta cerrar.
  let maxDone = 0;
  for (const r of full) if (matches.filter((m) => m.r === r && m.st !== 'ppd').every((m) => m.st === 'post')) maxDone = Math.max(maxDone, r);
  const out = [];
  for (const m of matches) {
    delete m.adv;
    if (m.st === 'ppd') continue;
    const t = +new Date(m.d);
    if ((m.r > maxDone || keep.has(m.r)) && full.some((r) => r < m.r && start[r] > t + 2 * 86400000)) { m.adv = true; out.push(m); }
  }
  return out;
}
// { jornada: Set(códigos de equipo) } de los equipos que juegan algún partido adelantado de esa jornada
export function advTeams(matches) {
  const out = {};
  for (const m of matches || []) if (m && m.adv) { const s = (out[m.r] = out[m.r] || new Set()); s.add(m.h); s.add(m.a); }
  return out;
}
// Última jornada completa: todos sus partidos "de la jornada" terminados (solo cuentan jornadas con >=6 partidos).
export function lastCompleteRound(matches, now = Date.now()) {
  const core = coreMatches(matches, now), by = {};
  for (const m of core) { const b = (by[m.r] = by[m.r] || { n: 0, d: 0 }); b.n++; if (m.st === 'post') b.d++; }
  const done = Object.keys(by).map(Number).filter((r) => by[r].n >= 6 && by[r].d === by[r].n).sort((a, b) => a - b);
  return done.length ? done[done.length - 1] : 0;
}
// Partidos jugados por equipo según la clasificación de ESPN -> mediana (= última jornada completa real).
export function medianPlayed(standings) {
  const gp = [];
  const walk = (o) => {
    if (!o || typeof o !== 'object') return;
    if (Array.isArray(o.entries)) for (const e of o.entries) {
      const st = (e.stats || []).find((x) => x.name === 'gamesPlayed' || x.abbreviation === 'GP');
      if (st && Number.isFinite(+st.value)) gp.push(+st.value);
    }
    for (const k of Object.keys(o)) if (o[k] && typeof o[k] === 'object') walk(o[k]);
  };
  walk(standings);
  if (gp.length < 10) return null;
  gp.sort((a, b) => a - b);
  return gp[Math.floor(gp.length / 2)];
}
export function shiftRounds(matches, off) {
  if (!off) return matches;
  if (Math.min(...matches.map((m) => m.r)) + off < 1) return matches;
  for (const m of matches) m.r += off;
  return matches;
}
export function currentRound(matches, now = Date.now()) {
  const open = coreMatches(matches, now).filter((m) => m.st !== 'post');
  if (open.length) return Math.min(...open.map((m) => m.r));
  return matches.length ? Math.max(...matches.map((m) => m.r)) : 1;
}

// ---- resumen de un partido
const clockMin = (ev) => {
  const c = ev && ev.clock;
  if (!c) return null;
  if (typeof c.value === 'number') return Math.floor(c.value / 60);
  const m = /(\d+)/.exec(c.displayValue || '');
  return m ? +m[1] : null;
};
const POSMAP = { G: 'POR', GK: 'POR', D: 'DEF', CD: 'DEF', LB: 'DEF', RB: 'DEF', M: 'MED', F: 'DEL', CF: 'DEL', ST: 'DEL' };
const statVal = (p, name) => { const s = (p.stats || []).find((x) => x.name === name); return s ? +s.value || 0 : 0; };

// Devuelve, por equipo (id ESPN), la lista de jugadores con sus estadísticas del partido.
// core: estadísticas detalladas de ESPN por jugador ({idAtleta: {minutes, saves, ...}}, ver loadCore). Si no hay, se puntúa como antes.
export function parseSummary(sum, match, core = null) {
  const ev = sum.keyEvents || [];
  const v3 = (match.r | 0) >= V3_FROM && !!core;
  const penWon = penaltiesWon(sum);
  const teams = {};
  const conceded = { [match.h.id]: match.a.s, [match.a.id]: match.h.s };
  const per = {}; // espnAthleteId -> stats
  const get = (id) => (per[id] = per[id] || { goals: 0, assists: 0, penScored: 0, penMissed: 0, yellow: 0, red: 0, ownGoals: 0, inMin: null, outMin: null });
  const pid = (x) => x && x.athlete && String(x.athlete.id);
  for (const e of ev) {
    const type = String((e.type && (e.type.type || e.type.text)) || '').toLowerCase().replace(/\s+/g, '-');
    const parts = e.participants || [];
    const first = pid(parts[0]);
    const min = clockMin(e);
    if (type.includes('own')) { if (first) get(first).ownGoals++; continue; }
    if (type.includes('penalty') && /miss|saved|off-target|wide|hit/.test(type + ' ' + (e.text || '').toLowerCase()) && !type.includes('scored')) { if (first) get(first).penMissed++; continue; }
    if (type.includes('penalty') && type.includes('scored')) { if (first) { get(first).goals++; get(first).penScored++; } continue; }
    if (type === 'goal' || type.startsWith('goal')) {
      if (first) get(first).goals++;
      const a = pid(parts[1]);
      if (a) get(a).assists++;
      continue;
    }
    if (type.includes('yellow') && type.includes('red')) { if (first) { get(first).yellow++; get(first).red++; } continue; }
    if (type.includes('yellow')) { if (first) get(first).yellow++; continue; }
    if (type.includes('red')) { if (first) get(first).red++; continue; }
    if (type.includes('substitution')) {
      // texto: "Substitution, Team. X replaces Y." -> entra X, sale Y
      const m = /(?:\.|,)\s*([^.]+?) replaces ([^.]+?)(?:\.| because|$)/i.exec(e.text || '');
      e._sub = { min, inName: m && norm(m[1]), outName: m && norm(m[2]), parts: parts.map(pid) };
    }
  }
  for (const side of sum.rosters || []) {
    const tid = String(side.team && side.team.id);
    const list = [];
    for (const p of side.roster || []) {
      const a = p.athlete || {};
      const id = String(a.id);
      const st = get(id);
      const names = [a.fullName, a.displayName, a.shortName].map(norm);
      // minutos
      let inMin = p.starter ? 0 : null, outMin = null;
      for (const e of ev) {
        if (!e._sub) continue;
        const nm = names;
        if (e._sub.inName && nm.some((n) => n && (n === e._sub.inName || e._sub.inName.endsWith(n) || n.endsWith(e._sub.inName)))) inMin = e._sub.min;
        if (e._sub.outName && nm.some((n) => n && (n === e._sub.outName || e._sub.outName.endsWith(n) || n.endsWith(e._sub.outName)))) outMin = e._sub.min;
      }
      let minutes = 0;
      // en directo solo cuentan los minutos transcurridos (nunca 90 si el partido sigue)
      const live = match.st === 'in';
      const el = live ? Math.min(90, Math.max(1, match.min != null ? match.min : 45)) : 90;
      if (p.starter) minutes = p.subbedOut ? Math.min(el, outMin != null ? outMin : 55) : el;
      else if (p.subbedIn || statVal(p, 'subIns') > 0) minutes = Math.max(0, el - (inMin != null ? inMin : 70));
      const pos = POSMAP[(a.position && a.position.abbreviation) || ''] || null;
      // los goles/asistencias/tarjetas de la plantilla (stats) respaldan a keyEvents si faltan
      const goals = Math.max(st.goals, statVal(p, 'totalGoals') - st.ownGoals * 0);
      const assists = Math.max(st.assists, statVal(p, 'goalAssists'));
      const yellow = Math.max(st.yellow, statVal(p, 'yellowCards'));
      const red = Math.max(st.red, statVal(p, 'redCards'));
      const c = v3 ? (core[id] || {}) : null;
      if (c && c.minutes > 0 && !live) minutes = Math.min(120, c.minutes);
      list.push({
        espnId: id, names, pos, minutes: Math.max(0, minutes), played: minutes > 0,
        goals, assists, penScored: st.penScored, penMissed: st.penMissed, yellow, red, ownGoals: Math.max(st.ownGoals, statVal(p, 'ownGoals')),
        cleanSheet: (conceded[tid] === 0),
        v2: (match.r | 0) >= V2_FROM, conceded: conceded[tid] | 0,
        saves: statVal(p, 'saves'), sot: statVal(p, 'shotsOnTarget'), fsuf: statVal(p, 'foulsSuffered'),
        win: tid === String(match.h.id) ? match.h.s > match.a.s : match.a.s > match.h.s,
        ...(c ? fantasyExtra(c, pos || 'MED', conceded[tid] | 0, Math.max(0, minutes), names.some((n) => n && penWon.has(n)) ? 1 : 0) : {}),
      });
      if (c) { const L = list[list.length - 1]; L.yellow = Math.max(L.yellow, c.yellowCards | 0); L.goals = Math.max(L.goals, c.totalGoals | 0); L.assists = Math.max(L.assists, c.goalAssists | 0); }
    }
    teams[tid] = list;
  }
  return teams;
}

// ---- reglas de Fantasy: estadísticas detalladas de ESPN ("core")
// Lee las estadísticas de todos los jugadores de un partido. getJson(url) → objeto o null. Devuelve null si falla algo,
// para no puntuar un partido con datos a medias (se reintenta en la siguiente pasada).
export async function loadCore(getJson, eventId, teamIds, pool = 8) {
  const B = 'https://sports.core.api.espn.com/v2/sports/soccer/leagues/esp.1';
  const out = {};
  for (const tid of teamIds) {
    const ros = await getJson(`${B}/events/${eventId}/competitions/${eventId}/competitors/${tid}/roster?lang=es&limit=60`);
    if (!ros || !Array.isArray(ros.entries)) return null;
    const ents = ros.entries.filter((e) => e.statistics && e.statistics.$ref);
    let i = 0, fail = 0;
    await Promise.all(Array.from({ length: pool }, async () => {
      while (i < ents.length) {
        const e = ents[i++];
        const st = await getJson(e.statistics.$ref.replace(/^http:/, 'https:'));
        if (!st) { if (e.starter === true) fail++; continue; } // sin los titulares no se puntúa; un suplente sin datos no bloquea
        out[String(e.playerId)] = parseCoreStats(st);
      }
    }));
    if (fail) return null;
  }
  return out;
}
// ESPN publica la estadística detallada con retraso: justo al acabar el partido puede venir sin minutos.
// Lista = al menos los 22 titulares con minutos. Si no, se espera a la siguiente pasada (si no, se usan minutos aproximados).
export function coreReady(core) { return !!core && Object.values(core).filter((c) => (c && c.minutes) > 0).length >= 22; }
export function parseCoreStats(st) {
  const o = {};
  for (const k of (st && st.splits && st.splits.categories) || []) for (const x of k.stats || []) { const v = +x.value; if (v) o[x.name] = v; }
  return o;
}
// Penaltis provocados: ESPN no los cuenta; salen del texto de la narración ("X draws a foul in the penalty area").
export function penaltiesWon(sum) {
  const set = new Set();
  const txt = [...(sum.commentary || []).map((c) => c.text), ...(sum.keyEvents || []).map((e) => e.text)];
  for (const t of txt) { const m = /Penalty [^.]+\.\s*([^.]+?) draws a foul in the penalty area/i.exec(t || ''); if (m) set.add(norm(m[1].replace(/\s*\([^)]*\)\s*$/, ''))); }
  return set;
}
// Valores de las reglas de Fantasy para un jugador (se guardan en s.x; ver fantasyRows y statArr).
export function fantasyExtra(c, pos, teamConceded, minutes, pw) {
  const x = {
    ch: c.bigChanceCreated | 0, cr: c.accurateCrosses | 0, pw: pw | 0, pc: c.penaltyKickConceded | 0, ps: c.penaltyKicksSaved | 0,
    sv: c.saves | 0, cl: c.effectiveClearance | 0, y2: c.secondYellow | 0, sot: c.shotsOnTarget | 0, dr: c.wonContest | 0,
    rc: (c.ballRecovery | 0) + (c.interceptions | 0), lo: (c.inaccuratePasses | 0) + (c.turnover | 0) + Math.max(0, (c.totalContest | 0) - (c.wonContest | 0)),
  };
  x.dn = minutes > 0 ? daznSum(c) : null; // nota sin la base por posición (la posición buena es la del catálogo: ver setDazn)
  x.dz = setDazn(x, pos);
  return { v3: true, x, cg: c.goalsConceded != null ? (c.goalsConceded | 0) : teamConceded };
}
// Puntos DAZN (0 a 4): nota propia con las mismas estadísticas que describe Fantasy (portería, defensa, distribución, ataque y
// negativas), ajustada con las notas de SofaScore de varias jornadas. Ver dazn-fit en docs/contexto-helios.md.
// Nota de 0 a 10 (como SofaScore) = base por posición + suma de estadísticas × peso; luego cortes a 0..4.
export const DAZN_BASE = { POR: 5.633, DEF: 6.544, MED: 6.622, DEL: 6.581 };
export const DAZN_W = { saves: 0.307, smothers: -0.181, crossesCaught: 0.112, accurateKeeperSweeper: 0.058, goodHighClaim: -0.054, punches: -0.009, duelsWon: 0.072, duelsLost: -0.057, interceptions: 0.013, effectiveClearance: 0.042, effectiveTackles: 0.033, ballRecovery: 0.006, touches: -0.012, inaccuratePasses: 0.002, accuratePasses: 0.011, accurateCrosses: 0.075, successfulFinalThirdPasses: 0.022, accurateLongBalls: 0.036, accurateThroughBalls: 0.025, bigChanceCreated: 0.073, wonContest: 0.056, totalGoals: 0.784, goalAssists: 0.323, shotsOnTarget: 0.137, shotAssists: 0.035, foulsCommitted: -0.019, yellowCards: -0.058, redCards: -0.492, goalsConceded: -0.172, bigChanceMissed: -0.187, minutes: 0.003 };
export const DAZN_CUTS = [6.2, 6.6, 7.0, 7.8]; // por debajo de 6,2 → 0; 6,2 → 1; 6,6 → 2; 7,0 → 3; 7,8 o más → 4
export function daznSum(c) {
  let n = 0;
  for (const [k, w] of Object.entries(DAZN_W)) n += (+c[k] || 0) * w;
  return Math.round(n * 1000) / 1000;
}
export function daznNote(c, pos) { return Math.round(((DAZN_BASE[pos] != null ? DAZN_BASE[pos] : DAZN_BASE.MED) + daznSum(c)) * 100) / 100; }
export function daznCut(n) { let d = 0; for (const t of DAZN_CUTS) if (n >= t) d++; return d; }
export function dazn(c, pos, minutes) { return (!(minutes > 0) || !c) ? 0 : daznCut(daznNote(c, pos)); }
// Recalcula la nota 0..4 con la posición indicada (x.dn = suma de estadísticas × peso).
export function setDazn(x, pos) {
  if (!x || x.dn == null) return 0;
  return (x.dz = daznCut((DAZN_BASE[pos] != null ? DAZN_BASE[pos] : DAZN_BASE.MED) + x.dn));
}

// ---- emparejar jugadores de ESPN con los del catálogo (por club y nombre)
const lev = (a, b) => {
  if (a === b) return 0;
  const m = a.length, n = b.length; if (!m || !n) return Math.max(m, n);
  let prev = Array.from({ length: n + 1 }, (_, j) => j);
  for (let i = 1; i <= m; i++) {
    const cur = [i];
    for (let j = 1; j <= n; j++) cur[j] = Math.min(prev[j] + 1, cur[j - 1] + 1, prev[j - 1] + (a[i - 1] === b[j - 1] ? 0 : 1));
    prev = cur;
  }
  return prev[n];
};
// aliases: {espnId: apiId} para los casos que no se pueden adivinar por el nombre (fichero aliases.json)
export function makeMatcher(players, aliases = {}) {
  const byTeam = {}, all = [];
  for (const p of players) if (p.p !== 'ENT') all.push({ ...p, nn: norm(p.n), toks: norm(p.n).split(' ') });
  for (const p of players) { if (p.p === 'ENT') continue; (byTeam[p.t] = byTeam[p.t] || []).push({ ...p, nn: norm(p.n), toks: norm(p.n).split(' ') }); }
  return function match(code, names, espnId) {
    if (espnId != null && aliases[espnId] != null) return Number(aliases[espnId]);
    const list = byTeam[code] || [];
    const ns = names.filter(Boolean);
    for (const n of ns) { const h = list.filter((p) => p.nn === n); if (h.length === 1) return h[0].a; }
    for (const n of ns) {
      const nt = n.split(' ');
      const h = list.filter((p) => {
        const a = nt.length <= p.toks.length ? nt : p.toks, b = nt.length <= p.toks.length ? p.toks : nt;
        return a.length >= 1 && a.every((t) => b.includes(t)) && (a.length >= 2 || (a[0].length > 3));
      });
      if (h.length === 1) return h[0].a;
    }
    // apellido + inicial: "A. Valles" vs "Alvaro Valles"
    for (const n of ns) {
      const nt = n.split(' ');
      if (nt.length < 2) continue;
      const last = nt[nt.length - 1], ini = nt[0][0];
      const h = list.filter((p) => p.toks[p.toks.length - 1] === last && p.toks[0][0] === ini);
      if (h.length === 1) return h[0].a;
    }
    // solo apellido (único en el club)
    for (const n of ns) {
      const nt = n.split(' '), last = nt[nt.length - 1];
      if (last.length < 4) continue;
      const h = list.filter((p) => p.toks.includes(last));
      if (h.length === 1) return h[0].a;
    }
    // nombres casi iguales (una letra de diferencia: acentos raros, erratas)
    for (const n of ns) {
      if (n.length < 7) continue;
      const lim = n.length >= 12 ? 2 : 1;
      const h = list.filter((p) => lev(p.nn, n) <= lim);
      if (h.length === 1) return h[0].a;
    }
    // jugador que ha cambiado de club: nombre completo único en toda la liga
    for (const n of ns) {
      if (n.split(' ').length < 2) continue;
      const h = all.filter((p) => p.nn === n);
      if (h.length === 1) return h[0].a;
    }
    return null;
  };
}

// Puntos de un partido: devuelve { pl: {apiId: {p, ...}}, coach: {code: pts}, unmatched: [...] }
export function scoreMatch({ match, summary, teamCode, matcher, core = null }) {
  const teams = parseSummary(summary, match, core);
  const pl = {}, unmatched = [], um = [];
  for (const [tid, list] of Object.entries(teams)) {
    const side = match.h.id === tid ? match.h : match.a;
    const code = teamCode(side.n);
    if (!code) { unmatched.push(`equipo ${side.n}`); continue; }
    for (const p of list) {
      if (!p.played && !p.goals && !p.assists && !p.yellow && !p.red && !p.ownGoals) continue;
      const api = matcher(code, p.names, p.espnId);
      if (api == null) {
        unmatched.push(`${code}:${p.names[0]} (ESPN ${p.espnId})`);
        // se guardan sus estadísticas para acreditarle los puntos cuando se pueda emparejar
        um.push({ code, espnId: p.espnId, names: p.names.filter(Boolean), pos: p.pos || 'MED', s: { goals: p.goals, assists: p.assists, penScored: p.penScored, penMissed: p.penMissed, yellow: p.yellow, red: p.red, ownGoals: p.ownGoals, minutes: p.minutes, cleanSheet: p.cleanSheet, v2: p.v2, conceded: p.conceded, saves: p.saves, sot: p.sot, fsuf: p.fsuf, win: p.win, ...(p.v3 ? { v3: true, x: p.x, cg: p.cg } : {}) } });
        continue;
      }
      const pos = p.pos || 'MED';
      const posReal = null;
      pl[api] = { pts: null, pos, ...p };
    }
  }
  return { pl, unmatched, um, teams };
}

// Aplica la posición real del catálogo para puntuar.
export function finalizePoints(res, catalogByApi) {
  const out = {};
  for (const [api, s] of Object.entries(res.pl)) {
    const pos = (catalogByApi[api] && catalogByApi[api].p) || s.pos;
    s.pos = pos;
    if (s.v3) setDazn(s.x, pos);
    if (noPlay(s)) continue; // reglas de Fantasy: quien no sale al campo no puntúa (ni tarjetas en el banquillo ni goles encajados)
    out[api] = playerPoints(s, pos);
  }
  return out;
}
// Reglas de Fantasy (desde V3_FROM): un jugador con 0 minutos no puntúa. Sus tarjetas se siguen guardando en el desglose
// (cuentan para las sanciones), pero no tiene puntos en la jornada (la app lo muestra como "no ha jugado").
export function noPlay(s) { return !!(s && s.v3 && !((s.minutes || 0) > 0)); }

// Reintenta emparejar los jugadores pendientes. items: [{m, r, code, espnId, names, pos, s}]
// Devuelve { resolved: [{api, r, pts, item}], left: [...] }
export function resolveUnmatched(items, matcher, catalogByApi) {
  const resolved = [], left = [];
  for (const it of items || []) {
    const api = matcher(it.code, it.names || [], it.espnId);
    if (api == null || !catalogByApi[api]) { left.push(it); continue; }
    it.s.pos = catalogByApi[api].p || it.pos;
    if (it.s.v3) setDazn(it.s.x, it.s.pos);
    resolved.push({ api, r: it.r, pts: noPlay(it.s) ? null : playerPoints(it.s, catalogByApi[api].p || it.pos), item: it });
  }
  return { resolved, left };
}

// ---- Sanciones e lesiones (para avisar antes de alinear)
// Sanción = el jugador vio roja en el último partido de su equipo, o con ese partido llegó a un múltiplo de 5 amarillas.
// stats: { ronda: { api: statArr } }  matches: [{id,d,h,a,st,r}]  base: { api: {t} }
export function planSuspensions({ matches, stats, base, adj = {} }) {
  const byTeam = {};
  for (const m of matches || []) {
    if (!m || !m.h || !m.a || m.st === 'ppd') continue;
    for (const t of [m.h, m.a]) (byTeam[t] = byTeam[t] || []).push(m);
  }
  const advT = advTeams(matches);
  const info = {};
  for (const [t, ms] of Object.entries(byTeam)) {
    ms.sort((x, y) => +new Date(x.d) - +new Date(y.d));
    const done = ms.filter((m) => m.st === 'post'), pend = ms.filter((m) => m.st !== 'post');
    if (done.length && pend.length) info[t] = { last: done[done.length - 1], next: pend[0] };
  }
  const apis = new Set();
  for (const pl of Object.values(stats || {})) for (const a of Object.keys(pl || {})) apis.add(a);
  const out = {};
  for (const a of apis) {
    const t = base[a] && base[a].t, inf = t && info[t];
    if (!inf) continue;
    const lastR = inf.last.r;
    let y = 0;
    for (const [r, pl] of Object.entries(stats)) if ((+r <= lastR || (advT[r] && advT[r].has(t))) && pl[a]) y += pl[a][5] | 0;
    y = Math.max(0, y - (adj[a] | 0)); // amarillas anuladas por el Comité (scripts/sanciones-anuladas.json)
    const row = (stats[lastR] || {})[a];
    if (!row) continue;
    if ((row[6] | 0) > 0) out[a] = { k: 'roja', r: inf.next.r, d: inf.next.d };
    else if ((row[5] | 0) > 0 && y > 0 && y % 5 === 0) out[a] = { k: 'amarillas', r: inf.next.r, d: inf.next.d, y, ld: inf.last.d };
  }
  return out;
}
// Sanciones que solo conoce Biwenger (castigos de varias jornadas, amarillas que ESPN no recoge, Comité de Competición).
// Devuelve { add: {api: {k:'manual', r, n, src:'bw'}}, miss: [nombres sin emparejar] }. Solo añade jugadores que no estén ya en sus.
// r = hasta qué jornada se pierde: la mayor jornada citada en el motivo ("Sancionado jornadas 15, 16 y 17") o el próximo partido del equipo.
export function planBwSanctions({ bwJ, matches, base, players, sus = {}, teamCode, matcher }) {
  const add = {}, miss = [];
  const d = (bwJ && bwJ.data) || bwJ || {}, bt = d.teams || {}, nextR = {};
  for (const m of (matches || []).filter((x) => x.st !== 'post' && x.st !== 'ppd' && !x.adv && x.r != null && x.d).sort((x, y) => +new Date(x.d) - +new Date(y.d))) for (const t of [m.h, m.a]) if (t && !nextR[t]) nextR[t] = { r: m.r, d: m.d };
  const fix = { racing: 'SAN', athletic: 'BIL', atletico: 'ATM', 'athletic club': 'BIL', 'atletico madrid': 'ATM', 'racing santander': 'SAN' };
  for (const p of Object.values(d.players || {})) {
    if (!p || String(p.status || '').toLowerCase() !== 'sanctioned') continue;
    const tn = (bt[p.teamID] || bt[String(p.teamID)] || {}).name || '';
    const tc = teamCode(tn) || fix[norm(tn)] || '';
    const nn = norm(p.name || '');
    let api = tc ? matcher(tc, [nn], null) : null;
    if (api == null && tc && nn.length >= 4) { // "Requena" en Biwenger y "Reque" en el catálogo
      const h = (players || []).filter((c) => c.t === tc && c.p !== 'ENT' && !c.x && norm(c.n).length >= 4 && (nn.startsWith(norm(c.n)) || norm(c.n).startsWith(nn)));
      if (h.length === 1) api = h[0].a;
    }
    if (api == null || !base[api]) { miss.push(`${p.name} (${tn})`); continue; }
    if (sus[api] || add[api]) continue;
    const nx = nextR[base[api].t] || nextR[tc]; if (!nx) continue;
    const info = String(typeof p.statusInfo === 'string' ? p.statusInfo : '').replace(/\s+/g, ' ').trim();
    const js = /jornada/i.test(info) ? [...info.matchAll(/\d+/g)].map((x) => +x[0]).filter((x) => x >= 1 && x <= 38) : [];
    add[api] = { k: 'manual', r: js.length ? Math.max(nx.r, ...js) : nx.r, n: (info || 'Sancionado').slice(0, 60), src: 'bw' };
  }
  return { add, miss };
}
// Datos de lesión de un jugador de la plantilla de ESPN
export function injuryInfo(i) {
  if (!i) return null;
  const det = i.details || {};
  const s = String(i.status || (i.type && (i.type.description || i.type.name)) || 'Lesionado');
  const n = String(i.shortComment || i.longComment || det.detail || det.type || '').replace(/\s+/g, ' ').trim().slice(0, 140);
  const ret = det.returnDate || i.returnDate || null;
  return { s, n, ret };
}
// Plantilla de ESPN → jugadores con lesión activa: [{espnId, names, info}]
export function parseInjuries(roster) {
  const flat = [];
  for (const x of (roster && roster.athletes) || []) { if (x && Array.isArray(x.items)) flat.push(...x.items); else flat.push(x); }
  const out = [];
  for (const a of flat) {
    if (!a || !Array.isArray(a.injuries) || !a.injuries.length) continue;
    const info = injuryInfo(a.injuries[0]);
    if (!info) continue;
    out.push({ espnId: a.id != null ? String(a.id) : null, names: [norm(a.fullName || ''), norm(a.displayName || '')].filter(Boolean), info });
  }
  return out;
}

// Respuesta de API-Football /injuries → { [idJugador]: {s, n} } con las bajas de partidos próximos (las ids son las del catálogo)
export function parseApiInjuries(j, nowMs) {
  const out = {}, best = {};
  for (const r of (j && j.response) || []) {
    const p = r && r.player; if (!p || p.id == null) continue;
    const t = r.fixture && r.fixture.date ? +new Date(r.fixture.date) : NaN;
    if (!isFinite(t) || t < nowMs - 36 * 3600e3) continue;
    const reason = String(p.reason || '').replace(/\s+/g, ' ').trim().slice(0, 140);
    if (/suspen|red card|yellow card|card/i.test(reason)) continue; // las sanciones ya salen de las tarjetas
    if (best[p.id] != null && best[p.id] <= t) continue;
    best[p.id] = t;
    out[p.id] = { s: /question|doubt/i.test(String(p.type || '')) ? 'Duda' : 'Out', n: reason };
  }
  return out;
}

// ---- Lesionados al instante desde fuentes públicas sin clave (Biwenger y LaLiga Fantasy)
const injKind = (st) => {
  const s = String(st || '').toLowerCase();
  if (/injur|lesion|^out$|baja/.test(s)) return 'Out';
  if (/doubt|duda|question/.test(s)) return 'Duda';
  return null; // ok, sancionado, apercibido… no cuentan como lesión
};
// Biwenger: { data: { teams: {id:{name}}, players: {id:{name, teamID, status, statusInfo}} } } → [{team, names, info}]
export function parseBiwenger(j) {
  const d = (j && j.data) || j || {}, teams = d.teams || {}, out = [];
  for (const p of Object.values(d.players || {})) {
    if (!p) continue;
    const s = injKind(p.status); if (!s) continue;
    const t = teams[p.teamID] || teams[String(p.teamID)];
    out.push({ team: (t && t.name) || '', names: [norm(p.name || '')].filter(Boolean), info: { s, n: String(p.statusInfo || '').replace(/\s+/g, ' ').trim().slice(0, 140) } });
  }
  return out;
}
// LaLiga Fantasy: [{ nickname, name, team:{name}, playerStatus }] → [{team, names, info}]
export function parseLaLigaFantasy(j) {
  const arr = Array.isArray(j) ? j : (j && (j.players || j.data)) || [], out = [];
  for (const p of arr) {
    if (!p) continue;
    const s = injKind(p.playerStatus || p.status); if (!s) continue;
    out.push({ team: (p.team && (p.team.name || p.team.shortName)) || '', names: [norm(p.name || ''), norm(p.nickname || '')].filter(Boolean), info: { s, n: '' } });
  }
  return out;
}

// Biwenger: estado de TODOS los jugadores (ok, injured, doubt, sanctioned, warned…) → [{team, names, status}]
// Sirve para cruzar las sanciones por amarillas: ESPN sigue contando las que el Comité anula.
export function parseBiwengerStatus(j) {
  const d = (j && j.data) || j || {}, teams = d.teams || {}, out = [];
  for (const p of Object.values(d.players || {})) {
    if (!p) continue;
    const t = teams[p.teamID] || teams[String(p.teamID)];
    out.push({ team: (t && t.name) || '', names: [norm(p.name || '')].filter(Boolean), status: String(p.status == null ? '' : p.status).toLowerCase() });
  }
  return out;
}
