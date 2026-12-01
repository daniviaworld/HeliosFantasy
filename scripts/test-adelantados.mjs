import { markAdvanced, advTeams, coreMatches, currentRound, planSuspensions } from './results-lib.mjs';
import { doneRounds, planAdvRound, planAdvSettle, planSettle, totalPts } from './rounds-lib.mjs';
let fail = 0; const ok = (c, m) => { if (!c) { fail++; console.log('FALLO', m); } else console.log('ok', m); };
const T = Array.from({ length: 20 }, (_, i) => 'T' + i); T[0] = 'RSO'; T[1] = 'RMA'; T[2] = 'FCB'; T[3] = 'ATM';
const D = (s, h = 19) => new Date(s + `T${String(h).padStart(2, '0')}:00:00Z`).toISOString();
let id = 0;
const rnd = (r, date, st, skip = []) => { const out = []; for (let k = 0; k < 10; k++) { const h = T[k * 2], a = T[k * 2 + 1]; if (skip.includes(h) || skip.includes(a)) continue; out.push({ id: String(++id), r, d: D(date), h, a, st }); } return out; };
const past = []; for (let r = 1; r <= 13; r++) past.push(...rnd(r, `2026-${r < 6 ? '09' : r < 11 ? '10' : '11'}-${String(5 + r).padStart(2, '0')}`, 'post'));
const r14 = rnd(14, '2026-12-05', 'pre'), r15 = rnd(15, '2026-12-12', 'pre');
// jornada 23: los partidos de RSO-RMA y FCB-ATM se juegan antes (2 dic); los otros 8 en enero
const full23 = rnd(23, '2027-01-17', 'pre');
const early = full23.filter((m) => ['RSO', 'RMA', 'FCB', 'ATM'].includes(m.h) && ['RSO', 'RMA', 'FCB', 'ATM'].includes(m.a));
// con estos códigos los emparejamientos son RSO-RMA (k=0) y FCB-ATM (k=1)
ok(early.length === 2, 'hay 2 partidos adelantados en el calendario de prueba');
early.forEach((m) => { m.d = D('2026-12-02', m.h === 'RSO' ? 19 : 21); });
const jan = full23.filter((m) => !early.includes(m));
const clone = (a) => a.map((m) => ({ ...m }));

// --- 1) detección (antes de enero: la 23 solo tiene los 2 adelantados)
let M = clone([...past, ...r14, ...r15, ...early]);
let adv = markAdvanced(M);
ok(adv.length === 2 && adv.every((m) => m.r === 23), 'detecta los 2 adelantados aunque la jornada 23 aún no tenga el resto');
ok(M.filter((m) => m.adv).length === 2, 'solo esos 2 llevan la marca');
// con el calendario completo de enero
M = clone([...past, ...r14, ...r15, ...early, ...jan]); adv = markAdvanced(M);
ok(adv.length === 2, 'con enero ya cargado siguen siendo solo 2');
// aplazado de una jornada anterior jugado más tarde NO es adelantado
let P = clone([...past, ...r14]); P[3].d = D('2026-12-03'); P[3].st = 'pre';
ok(markAdvanced(P).length === 0, 'un aplazado de una jornada pasada no se marca como adelantado');
// jornada normal sin nada raro
ok(markAdvanced(clone([...past, ...r14, ...r15])).length === 0, 'calendario normal: ningún adelantado');
// idempotente
const again = markAdvanced(M); ok(again.length === 2, 'marcar dos veces da lo mismo');

// --- 2) núcleo, jornada actual y jornadas terminadas
M = clone([...past, ...r14, ...r15, ...early]); markAdvanced(M);
const t = (s, h = 12) => +new Date(D(s, h));
ok(currentRound(M, t('2026-12-01')) === 14, 'el 1 dic la jornada actual sigue siendo la 14');
ok(coreMatches(M, t('2026-12-01')).every((m) => !m.adv), 'los adelantados no están en el núcleo');
ok(JSON.stringify(doneRounds(M, t('2026-12-01'))) === JSON.stringify([1,2,3,4,5,6,7,8,9,10,11,12,13]), 'jornadas terminadas: 1-13');
M.filter((m) => m.adv).forEach((m) => { m.st = 'post'; });
ok(currentRound(M, t('2026-12-03')) === 14 && !doneRounds(M, t('2026-12-03')).includes(23), 'tras los adelantados la 23 NO se da por terminada');
// enero completo
let J = clone([...past, ...r14, ...r15, ...early, ...jan]); markAdvanced(J); J.forEach((m) => { m.st = 'post'; });
ok(doneRounds(J, t('2027-01-19')).includes(23), 'cuando se juega el resto en enero, la 23 se cierra');
let J2 = clone([...past, ...r14, ...r15, ...early, ...jan]); markAdvanced(J2); J2.forEach((m) => { m.st = 'post'; }); J2.find((m) => !m.adv && m.r === 23).st = 'in';
ok(!doneRounds(J2, t('2027-01-19')).includes(23), 'si falta un partido de enero la 23 sigue abierta');

// --- 3) foto del once de la primera parte
const lu = { POR: [3], DEF: [4], MED: [2, 5], DEL: [1, 6] };
const members0 = { u1: { r0: 5, rp: { 1: 7 }, lineup: lu, cap: 1, coach: -1, squad: [1, 2, 3, 4, 5, 6, 7, 8], role: {}, bo: [], cash: 5 }, u2: { r0: 5, rp: {}, lineup: lu, cap: null, coach: null, squad: [1, 2, 3, 4, 5, 6, 7, 8], cash: -1 } };
let C = clone([...past, ...r14, ...r15, ...early]); markAdvanced(C);
ok(planAdvRound({ now: t('2026-12-02', 18), matches: C, members: members0, done: new Map() }).length === 0, 'antes del primer adelantado no hay foto');
const pl = planAdvRound({ now: +new Date(D('2026-12-02', 19)) + 60000, matches: C, members: members0, done: new Map() });
ok(pl.length === 1 && pl[0].round === 23 && pl[0].elig.u1.lu.DEL[0] === 1, 'a las 19:00 se hace la foto del once de la jornada 23 (1ª parte)');
ok(pl[0].elig.u2.ok === false, 'saldo negativo en la foto: no puntúa esa parte');
ok(planAdvRound({ now: t('2026-12-03'), matches: C, members: members0, done: new Map([[23, true]]) }).length === 0, 'no se repite la foto');

// --- 4) cierre de la primera parte
const base = { 1: { t: 'RMA', p: 'DEL' }, 2: { t: 'RMA', p: 'MED' }, 3: { t: 'FCB', p: 'POR' }, 4: { t: 'T5', p: 'DEF' }, 5: { t: 'T6', p: 'MED' }, 6: { t: 'T7', p: 'DEL' }, 7: { t: 'RMA', p: 'MED' }, 8: { t: 'T5', p: 'MED' }, '-1': { t: 'RMA', p: 'ENT' } };
const season = { pl: { 1: { j: { 23: 10 } }, 3: { j: { 23: 5 } }, 7: { j: { 23: 6 } } }, coach: { RMA: { j: { 23: 5 } } } };
const snaps = { 23: { u1: { ok: true, lu, cp: 1, co: -1, bn: [7, 8], rl: {} }, u2: { ok: false, lu, cp: null, co: null, bn: [], rl: {} } } };
const mem = { u1: { ...members0.u1 }, u2: { ...members0.u2 } };
let notYet = planAdvSettle({ matches: C, members: mem, snaps, season, base, capOn: true, scored: () => true });
ok(Object.keys(notYet).length === 0, 'mientras los adelantados no han terminado no se cierra nada');
C.filter((m) => m.adv).forEach((m) => { m.st = 'post'; });
ok(Object.keys(planAdvSettle({ matches: C, members: mem, snaps, season, base, capOn: true, scored: (i) => i !== early[0].id })).length === 0, 'si los puntos de un adelantado aún no se han guardado, espera');
const a1 = planAdvSettle({ matches: C, members: mem, snaps, season, base, capOn: true, scored: () => true });
// u1: portero 3 → 5 · MED 2 (RMA, no jugó) · DEL 1 capitán ×2 → 20 · entrenador RMA 5 · suplente MED 7 (RMA) entra por 2 → 6  = 36
ok(a1.u1 && a1.u1.adv[23] === 36, 'primera parte de u1 = 36 (solo jugadores de los 4 equipos, capitán x2, entrenador, suplente) → ' + (a1.u1 && a1.u1.adv[23]));
ok(a1.u2 && a1.u2.adv[23] === 0, 'u2 con saldo negativo: 0 en la primera parte');
ok(a1.u1.tot === 7 + 36, 'el total incluye la primera parte ya cerrada: ' + a1.u1.tot);
mem.u1.adv = a1.u1.adv; mem.u2.adv = a1.u2.adv;
ok(Object.keys(planAdvSettle({ matches: C, members: mem, snaps, season, base, capOn: true, scored: () => true })).length === 0, 'no se vuelve a cerrar la primera parte');
// un mánager que entra después de la foto no puntúa esa parte
const late = planAdvSettle({ matches: C, members: { ...mem, u3: { r0: 5, rp: {}, lineup: lu, squad: [1] } }, snaps, season, base, capOn: true, scored: () => true });
ok(late.u3 && late.u3.adv[23] === 0, 'quien no está en la foto: 0');
ok(totalPts({ 1: 7 }, { 23: 36 }) === 43 && totalPts({ 1: 7, 23: 50 }, { 23: 36 }) === 57, 'totalPts no cuenta dos veces una jornada ya cerrada');

// --- 5) cierre de la jornada completa en enero
Object.assign(season.pl, { 4: { j: { 23: 3 } }, 5: { j: { 23: 4 } }, 6: { j: { 23: 7 } }, 8: { j: { 23: 2 } } });
const snaps2 = { ...snaps, 23: { u1: { ok: true, lu, cp: 1, co: -1, bn: [7, 8], rl: {} }, u2: { ok: true, lu, cp: null, co: null, bn: [], rl: {} } } };
const o = planSettle({ matches: J, now: t('2027-01-19'), members: mem, snaps: snaps2, season, base, capOn: true });
ok(o.u1 && o.u1.rp[23] === 36 + 14, 'jornada 23 completa de u1 = 36 (diciembre) + 14 (enero, sin repetir a los 4 equipos) = 50 → ' + (o.u1 && o.u1.rp[23]));
ok(o.u1.tot === 7 + 50, 'total u1 tras cerrar = 57 → ' + o.u1.tot);
ok(o.u2.rp[23] === 0 + 14, 'u2: 0 en la primera parte + 14 en enero → ' + o.u2.rp[23]);
// quien no puntúa en enero (saldo negativo en la foto de enero) conserva su primera parte
const snaps3 = { 23: { u1: { ok: false, lu, cp: 1, co: -1, bn: [7, 8], rl: {} }, u2: snaps2[23].u2 } };
const o3 = planSettle({ matches: J, now: t('2027-01-19'), members: mem, snaps: snaps3, season, base, capOn: true });
ok(o3.u1.rp[23] === 36, 'si en enero no puntúa, mantiene lo de diciembre → ' + o3.u1.rp[23]);

// --- 6) tarjetas: las amarillas del adelantado siguen contando cuando el último partido es de otra jornada
let S = clone([...past, ...r14, ...r15, ...early]); markAdvanced(S);
S.filter((m) => m.adv).forEach((m) => { m.st = 'post'; }); S.filter((m) => m.r === 14 && (m.h === 'RMA' || m.a === 'RMA')).forEach((m) => { m.st = 'post'; });
const stats = { 3: { 9: [0, 0, 0, 0, 0, 1] }, 5: { 9: [0, 0, 0, 0, 0, 1] }, 7: { 9: [0, 0, 0, 0, 0, 1] }, 14: { 9: [0, 0, 0, 0, 0, 1] }, 23: { 9: [0, 0, 0, 0, 0, 1] } };
const sus = planSuspensions({ matches: S, stats, base: { 9: { t: 'RMA', p: 'DEL' } } });
ok(sus[9] && sus[9].k === 'amarillas' && sus[9].y === 5, 'amarillas: la 5.ª (una fue en el adelantado) sanciona → ' + JSON.stringify(sus[9]));

// ---- Caso real: un partido antiguo suelto de una jornada ya terminada (J6, septiembre) NO es adelantado
{
  const mk = (id, r, d, st = 'post') => ({ id, r, d, st, h: { n: 'H' + id }, a: { n: 'A' + id } });
  const ms = [];
  for (let i = 0; i < 9; i++) ms.push(mk('j6_' + i, 6, '2026-09-25T18:00:00Z'));
  ms.push(mk('j6early', 6, '2026-09-03T19:00:00Z'));
  for (let i = 0; i < 10; i++) ms.push(mk('j7_' + i, 7, '2026-10-02T18:00:00Z'));
  for (let i = 0; i < 10; i++) ms.push(mk('j15_' + i, 15, '2026-12-05T20:00:00Z', 'pre'));
  ms.push(mk('a1', 23, '2026-12-02T18:00:00Z', 'pre'), mk('a2', 23, '2026-12-02T20:30:00Z', 'pre'));
  const fl = markAdvanced(ms);
  ok(fl.length === 2 && fl.every((m) => m.r === 23), 'solo se marcan los de la J23, no el de la J6 (' + fl.map((m) => m.id) + ')');
  // enero: J23 completa y jugada; sigue marcada gracias a advRounds guardado
  for (const m of ms) m.st = 'post';
  for (let i = 0; i < 8; i++) ms.push(mk('j23_' + i, 23, '2027-01-10T18:00:00Z'));
  ok(markAdvanced(ms, new Set([23])).length === 2, 'tras jugarse todo, la J23 sigue con sus 2 adelantados (advRounds)');
}

// ---- Amarillas anuladas (caso Konaté): ESPN cuenta 5, una está anulada → no hay sanción; con la siguiente (ESPN 6 = 5 reales) sí
{
  const mk = (id, r, d, st, h, a) => ({ id, r, d, st, h, a });
  const ms = [mk('1', 14, '2026-11-29T18:00:00Z', 'post', 'RMA', 'GET'), mk('2', 15, '2026-12-05T18:00:00Z', 'pre', 'RMA', 'SEV')];
  const base = { 7: { t: 'RMA', p: 'DEF' } };
  const stats = { 5: { 7: [0, 0, 0, 0, 0, 4, 0] }, 14: { 7: [0, 0, 0, 0, 0, 1, 0] } };   // 5 amarillas en ESPN, la última en la J14
  ok(planSuspensions({ matches: ms, stats, base })[7] && planSuspensions({ matches: ms, stats, base })[7].k === 'amarillas', 'sin ajuste: sancionado (ESPN 5)');
  ok(!planSuspensions({ matches: ms, stats, base, adj: { 7: 1 } })[7], 'con 1 anulada: no sancionado');
  const ms2 = [mk('1', 14, '2026-11-29T18:00:00Z', 'post', 'RMA', 'GET'), mk('3', 15, '2026-12-05T18:00:00Z', 'post', 'RMA', 'SEV'), mk('2', 16, '2026-12-12T18:00:00Z', 'pre', 'RMA', 'BAR')];
  const st2 = { 5: { 7: [0, 0, 0, 0, 0, 4, 0] }, 14: { 7: [0, 0, 0, 0, 0, 1, 0] }, 15: { 7: [0, 0, 0, 0, 0, 1, 0] } }; // ESPN 6 = 5 reales
  ok(planSuspensions({ matches: ms2, stats: st2, base, adj: { 7: 1 } })[7], 'la siguiente amarilla (5 reales) sí sanciona');
}
console.log(fail ? `\n${fail} FALLOS` : '\nTodo correcto'); process.exit(fail ? 1 : 0);
