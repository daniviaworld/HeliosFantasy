import assert from 'node:assert/strict';
import fs from 'node:fs';
import { playerPoints, coachPoints, parseScoreboard, assignRounds, currentRound, makeTeamMap, makeMatcher, scoreMatch, finalizePoints, resolveUnmatched } from './results-lib.mjs';
const wanted = JSON.parse(fs.readFileSync(new URL('./laliga-teams.json', import.meta.url), 'utf8'));
const teams = [{ i: 529, c: 'BAR', n: 'Barcelona' }, { i: 543, c: 'BET', n: 'Real Betis' }, { i: 541, c: 'REA', n: 'Real Madrid' }, { i: 530, c: 'ATL', n: 'Atlético de Madrid' }];
const players = [
  { a: 1, n: 'Lamine Yamal', t: 'BAR', p: 'DEL' }, { a: 2, n: 'Jules Koundé', t: 'BAR', p: 'DEF' }, { a: 3, n: 'Joan García', t: 'BAR', p: 'POR' },
  { a: 4, n: 'Álvaro Valles', t: 'BET', p: 'POR' }, { a: 5, n: 'Isco', t: 'BET', p: 'MED' }, { a: 6, n: 'Pedri', t: 'BAR', p: 'MED' },
];
// ---- fórmula
assert.equal(playerPoints({ goals: 1, minutes: 90 }, 'DEL'), 4 + 2);
assert.equal(playerPoints({ goals: 1, assists: 1, minutes: 70 }, 'DEF'), 6 + 3 + 2);
assert.equal(playerPoints({ cleanSheet: true, minutes: 90 }, 'POR'), 2 + 4);
assert.equal(playerPoints({ cleanSheet: true, minutes: 50 }, 'DEF'), 0, 'sin 60 minutos no hay portería a cero');
assert.equal(playerPoints({ cleanSheet: true, minutes: 90 }, 'MED'), 2);
assert.equal(playerPoints({ yellow: 1, red: 1, minutes: 30 }, 'DEF'), -4);
assert.equal(playerPoints({ penScored: 1, goals: 1, penMissed: 1, ownGoals: 1, minutes: 90 }, 'DEL'), 4 + 3 - 2 - 2 + 2);
assert.equal(coachPoints(2, 0), 5); assert.equal(coachPoints(1, 1), 2); assert.equal(coachPoints(0, 3), 0);
// ---- equipos
const tc = makeTeamMap(wanted, teams);
assert.equal(tc('Barcelona'), 'BAR'); assert.equal(tc('Real Betis'), 'BET'); assert.equal(tc('Atlético Madrid'), 'ATL'); assert.equal(tc('Equipo X'), null);
// ---- calendario y jornadas
const sb = (id, d, h, a, hs, as, done) => ({ id, date: d, status: { type: { completed: done, state: done ? 'post' : 'pre' } }, competitions: [{ competitors: [{ homeAway: 'home', score: String(hs), team: { id: h[0], displayName: h[1] } }, { homeAway: 'away', score: String(as), team: { id: a[0], displayName: a[1] } }] }] });
const ms = parseScoreboard({ events: [
  sb('10', '2026-10-17T16:30Z', ['543', 'Real Betis'], ['529', 'Barcelona'], 2, 5, true),
  sb('11', '2026-10-24T16:30Z', ['529', 'Barcelona'], ['541', 'Real Madrid'], 0, 0, false),
  sb('9', '2026-10-10T16:30Z', ['541', 'Real Madrid'], ['530', 'Atlético Madrid'], 1, 1, true),
] });
assert.equal(ms.length, 3); assert.equal(ms[0].st, 'post'); assert.equal(ms[1].st, 'pre'); assert.equal(ms[0].h.s, 2);
const rs = assignRounds(ms, 1);
assert.deepEqual(rs.map((m) => m.id + ':' + m.r), ['9:1', '10:2', '11:3'], 'rondas por ventana de fechas');
assert.equal(currentRound(rs), 3);
// ---- resumen de un partido (forma de ESPN)
const ath = (id, full, short, pos) => ({ id, fullName: full, displayName: full, shortName: short, position: { abbreviation: pos } });
const pr = (id, full, short, pos, o = {}) => ({ starter: !!o.starter, subbedIn: !!o.subbedIn, subbedOut: !!o.subbedOut, athlete: ath(id, full, short, pos), stats: o.stats || [] });
const summary = {
  rosters: [
    { team: { id: '543' }, roster: [pr('283892', 'Álvaro Valles', 'Á. Valles', 'G', { starter: true }), pr('77', 'Isco', 'Isco', 'M', { starter: true, subbedOut: true })] },
    { team: { id: '529' }, roster: [
      pr('362150', 'Lamine Yamal', 'L. Yamal', 'F', { starter: true }),
      pr('231692', 'Jules Koundé', 'J. Koundé', 'D', { starter: true, stats: [{ name: 'yellowCards', value: 1 }] }),
      pr('400', 'Joan García', 'J. García', 'G', { starter: true }),
      pr('401', 'Pedri', 'Pedri', 'M', { subbedIn: true }),
    ] },
  ],
  keyEvents: [
    { type: { type: 'kickoff' }, text: 'First Half begins.' },
    { type: { type: 'goal' }, clock: { value: 600 }, text: 'Goal! Real Betis 0, Barcelona 1. Lamine Yamal (Barcelona) left footed shot. Assisted by Jules Koundé.', participants: [{ athlete: { id: '362150' } }, { athlete: { id: '231692' } }] },
    { type: { type: 'yellow-card' }, clock: { value: 1500 }, text: 'Jules Koundé (Barcelona) is shown the yellow card.', participants: [{ athlete: { id: '231692' } }] },
    { type: { type: 'substitution' }, clock: { value: 4200 }, text: 'Substitution, Real Betis. Pedro replaces Isco because of an injury.', participants: [] },
    { type: { type: 'substitution' }, clock: { value: 4500 }, text: 'Substitution, Barcelona. Pedri replaces Lamine Yamal.', participants: [{ athlete: { id: '401' } }, { athlete: { id: '362150' } }] },
  ],
};
const match = { id: '10', h: { id: '543', n: 'Real Betis', s: 2 }, a: { id: '529', n: 'Barcelona', s: 5 }, st: 'post', r: 2 };
const matcher = makeMatcher(players);
assert.equal(matcher('BET', ['á valles', 'a valles']), 4, 'Álvaro Valles por nombre completo');
assert.equal(matcher('BAR', ['l yamal']), 1, 'inicial + apellido');
assert.equal(matcher('BAR', ['pedri']), 6);
assert.equal(matcher('BAR', ['desconocido x']), null);
const res = scoreMatch({ match, summary, teamCode: tc, matcher });
const pts = finalizePoints(res, Object.fromEntries(players.map((p) => [p.a, p])));
assert.equal(pts[1], 4 + 2 - 0, 'Yamal: gol de delantero + 2 por minutos (>60) = 6 (salió al 75)');
assert.equal(pts[2], 3 + 2 - 1, 'Koundé: asistencia + minutos - amarilla');
assert.equal(pts[3], 2, 'portero del Barça: minutos, encaja 2 así que no hay portería a cero');
assert.equal(pts[6], 0, 'Pedri entró al 75: no llega a 60 minutos');
assert.ok(res.pl[4] && res.pl[4].cleanSheet === false);
const ISCO = res.pl[5]; assert.ok(ISCO && ISCO.minutes === 70, 'Isco sale al 70 (' + (ISCO && ISCO.minutes) + ')');
// portería a cero
const sum0 = { rosters: [{ team: { id: '529' }, roster: [pr('231692', 'Jules Koundé', 'J. Koundé', 'D', { starter: true }), pr('400', 'Joan García', 'J. García', 'G', { starter: true })] }, { team: { id: '543' }, roster: [] }], keyEvents: [] };
const m0 = { id: '12', h: { id: '529', n: 'Barcelona', s: 1 }, a: { id: '543', n: 'Real Betis', s: 0 }, st: 'post', r: 1 };
const r0 = scoreMatch({ match: m0, summary: sum0, teamCode: tc, matcher });
const p0 = finalizePoints(r0, Object.fromEntries(players.map((p) => [p.a, p])));
assert.equal(p0[2], 2 + 4, 'defensa con portería a cero'); assert.equal(p0[3], 2 + 4, 'portero con portería a cero');
// emparejado ampliado
{
  const P2 = [
    { a: 101, n: 'Vinícius José Paixão de Oliveira Júnior', t: 'RMA', p: 'DEL' },
    { a: 102, n: 'Robert Lewandowski', t: 'BAR', p: 'DEL' },
    { a: 103, n: 'Jules Koundé', t: 'BAR', p: 'DEF' },
    { a: 104, n: 'Nico Williams', t: 'ATH', p: 'DEL' },
    { a: 105, n: 'Iñaki Williams', t: 'ATH', p: 'DEL' },
    { a: 106, n: 'Ferran Torres', t: 'BAR', p: 'DEL' },
  ];
  const m = makeMatcher(P2, { 777: 105 });
  assert.equal(m('BAR', ['robert lewandowsky']), 102, 'una letra de diferencia');
  assert.equal(m('BAR', ['lewandowski']), 102, 'solo apellido único');
  assert.equal(m('ATH', ['williams']), null, 'apellido repetido no se adivina');
  assert.equal(m('ATH', ['williams'], 777), 105, 'el alias por id de ESPN manda');
  assert.equal(m('RMA', ['jules kounde']), 103, 'jugador que ha cambiado de club: nombre completo único');
  assert.equal(m('BAR', ['x y z']), null);
  // pendientes
  const cat = Object.fromEntries(P2.map((p) => [p.a, p]));
  const items = [{ m: '1', r: 3, code: 'ATH', espnId: '999', names: ['nico williams'], pos: 'MED', s: { goals: 1, minutes: 90 } }, { m: '1', r: 3, code: 'ATH', espnId: '555', names: ['williams'], pos: 'DEL', s: { goals: 1, minutes: 90 } }];
  const rs = resolveUnmatched(items, m, cat);
  assert.equal(rs.resolved.length, 1, 'se resuelve el que ya se puede emparejar');
  assert.equal(rs.resolved[0].api, 104); assert.equal(rs.resolved[0].pts, 4 + 2, 'puntos con la posición real del catálogo (DEL: gol 4 + minutos 2)');
  assert.equal(rs.left.length, 1, 'el ambiguo sigue pendiente');
  const rs2 = resolveUnmatched(rs.left, makeMatcher(P2, { 555: 105 }), cat);
  assert.equal(rs2.resolved.length, 1, 'al añadir el alias se resuelve');
}
console.log('Todas las pruebas de resultados pasan.');
// jornada de fin de semana + aplazado
{
  const t = (id, d, h, a) => ({ id, d, h: { id: h }, a: { id: a }, st: 'post' });
  const w = assignRounds([t('1', '2026-08-15T18:00Z', 'a', 'b'), t('2', '2026-08-16T18:00Z', 'c', 'd'), t('3', '2026-08-17T18:00Z', 'e', 'f'), t('4', '2026-08-22T18:00Z', 'a', 'c'), t('5', '2026-08-23T18:00Z', 'b', 'd')], 2);
  assert.deepEqual(w.map((m) => m.r), [1, 1, 1, 2, 2]);
}
// aplazado: el partido e-f de la J1 se juega el 3 de octubre y no debe desplazar la numeración
{
  const t = (id, d, h, a, st = 'post') => ({ id, d, h: { id: h }, a: { id: a }, st });
  const w = assignRounds([
    t('1', '2026-08-15T18:00Z', 'a', 'b'), t('2', '2026-08-16T18:00Z', 'c', 'd'),
    t('3', '2026-08-22T18:00Z', 'a', 'c'), t('4', '2026-08-23T18:00Z', 'b', 'd'), t('5', '2026-08-23T20:00Z', 'e', 'f'),
    t('6', '2026-08-29T18:00Z', 'a', 'd'), t('7', '2026-08-30T18:00Z', 'b', 'c'), t('8', '2026-08-30T20:00Z', 'e', 'f'),
    t('9', '2026-10-03T18:00Z', 'e', 'f', 'pre'),
  ], 2);
  const by = Object.fromEntries(w.map((m) => [m.id, m.r]));
  assert.equal(by['1'], 1); assert.equal(by['3'], 2); assert.equal(by['6'], 3);
  assert.equal(by['9'], 1, 'el aplazado va a la jornada donde faltaba');
  assert.equal(currentRound(w), 3, 'el aplazado no cuenta como jornada actual');
}
console.log('rounds ok');
// ancla por clasificación
{
  const { medianPlayed, shiftRounds, lastCompleteRound } = await import('./results-lib.mjs');
  const entries = Array.from({ length: 20 }, (_, i) => ({ stats: [{ name: 'gamesPlayed', value: i === 3 ? 8 : 9 }] }));
  assert.equal(medianPlayed({ children: [{ standings: { entries } }] }), 9);
  assert.equal(medianPlayed({}), null);
  const ms = Array.from({ length: 6 }, () => ({ r: 12, d: '2026-10-17T10:00Z', st: 'post' })).concat([{ r: 13, d: '2026-10-24T10:00Z', st: 'pre' }]);
  assert.equal(lastCompleteRound(ms, +new Date('2026-10-20')), 12);
  shiftRounds(ms, 9 - 12);
  assert.deepEqual(ms.map((m) => m.r), [9, 9, 9, 9, 9, 9, 10]);
}
console.log('anchor ok');

// aplazados: un partido pendiente con fecha pasada no bloquea la jornada actual
{
  const { isLate, lastCompleteRound } = await import('./results-lib.mjs');
  const now = +new Date('2026-10-21T12:00Z');
  const mk = (id, r, d, st) => ({ id, r, d, st, h: { id: id + 'h' }, a: { id: id + 'a' } });
  const rs = [];
  for (let i = 0; i < 9; i++) rs.push(mk('a' + i, 8, '2026-10-10T18:00Z', 'post'));
  rs.push(mk('p', 8, '2026-10-10T18:00Z', 'pre'));           // aplazado que conserva su fecha antigua
  for (let i = 0; i < 10; i++) rs.push(mk('b' + i, 9, '2026-10-17T18:00Z', 'post'));
  for (let i = 0; i < 10; i++) rs.push(mk('c' + i, 10, '2026-10-24T18:00Z', 'pre'));
  assert.equal(isLate(rs.find((m) => m.id === 'p'), now), true);
  assert.equal(currentRound(rs, now), 10);
  assert.equal(lastCompleteRound(rs, now), 9);
}
console.log('late ok');
{
  const { statArr, addStat } = await import('./results-lib.mjs');
  const a = statArr({ minutes: 90, goals: 1, assists: 0, penScored: 1, yellow: 1, cleanSheet: true });
  assert.deepEqual(a, [90, 1, 0, 1, 0, 1, 0, 0, 1]);
  assert.deepEqual(addStat(a, [20, 0, 1, 0, 0, 0, 0, 0, 0]), [110, 1, 1, 1, 0, 1, 0, 0, 1]);
  assert.deepEqual(addStat(undefined, a), a);
}
console.log('stats ok');

// Reglas de Fantasy: un jugador con 0 minutos (amarilla en el banquillo, portero suplente) no puntúa
{
  const { noPlay } = await import('./results-lib.mjs');
  assert.equal(noPlay({ v3: true, minutes: 0, yellow: 1 }), true);
  assert.equal(noPlay({ v3: true, minutes: 1 }), false);
  assert.equal(noPlay({ minutes: 0, yellow: 1 }), false, 'antes de las reglas de Fantasy la amarilla en el banquillo sí contaba');
  const res = { pl: { 1: { v3: true, minutes: 0, yellow: 1, cg: 3, x: {}, pos: 'POR' }, 2: { v3: true, minutes: 90, cg: 3, x: {}, pos: 'POR' } } };
  const pts = finalizePoints(res, { 1: { p: 'POR' }, 2: { p: 'POR' } });
  assert.equal(pts[1], undefined, 'el portero suplente no tiene puntos');
  assert.equal(typeof pts[2], 'number');
  const rr = resolveUnmatched([{ code: 'LEV', names: ['x'], r: 16, s: { v3: true, minutes: 0, yellow: 1, x: {} } }], () => 1, { 1: { p: 'POR' } });
  assert.equal(rr.resolved[0].pts, null);
  console.log('Jugadores sin minutos (reglas de Fantasy): OK');
}

// coreReady: estadística detallada de ESPN completa (22 titulares con minutos)
{
  const { coreReady } = await import('./results-lib.mjs');
  const full = {}; for (let i = 0; i < 22; i++) full['p' + i] = { minutes: 90 }; full.sub = {};
  const half = {}; for (let i = 0; i < 22; i++) half['p' + i] = i < 5 ? { minutes: 90 } : { saves: 1 };
  if (!coreReady(full)) throw new Error('coreReady: completa debería estar lista');
  if (coreReady(half)) throw new Error('coreReady: sin minutos no debería estar lista');
  if (coreReady(null)) throw new Error('coreReady: null no está lista');
  console.log('ok coreReady');
}
