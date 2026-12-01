// Las jornadas normales (sin adelantados) deben dar EXACTAMENTE lo mismo que antes del cambio.
// Uso: node scripts/test-regresion-jornadas.mjs <ruta-a-rounds-lib-antigua.mjs> <ruta-a-results-lib-antigua.mjs>
import { planSettle as newSettle, planRound as newRound, doneRounds as newDone } from './rounds-lib.mjs';
import { coreMatches as newCore, currentRound as newCur, planSuspensions as newSus } from './results-lib.mjs';
const [oldR, oldL] = process.argv.slice(2);
const { planSettle: oldSettle, planRound: oldRound, doneRounds: oldDone } = await import(oldR);
const { coreMatches: oldCore, currentRound: oldCur, planSuspensions: oldSus } = await import(oldL);
let seed = 12345; const rnd = () => (seed = (seed * 1103515245 + 12345) % 2147483648) / 2147483648;
const ri = (a, b) => a + Math.floor(rnd() * (b - a + 1));
const TEAMS = Array.from({ length: 20 }, (_, i) => 'T' + i);
let fails = 0, runs = 0;
for (let it = 0; it < 300; it++) {
  // calendario: 8 jornadas, a veces con algún aplazado, estados mezclados
  const matches = []; let id = 0;
  for (let r = 1; r <= 8; r++) for (let k = 0; k < 10; k++) {
    const base = Date.UTC(2026, 9, 1 + r * 7) + ri(0, 3) * 864e5 + ri(0, 4) * 36e5 * 3;
    matches.push({ id: String(++id), r, d: new Date(base).toISOString(), h: TEAMS[k * 2], a: TEAMS[k * 2 + 1], st: r < ri(5, 9) ? 'post' : (rnd() < 0.1 ? 'ppd' : 'pre') });
  }
  if (rnd() < 0.5) { const m = matches[ri(0, 79)]; m.d = new Date(+new Date(m.d) + ri(5, 20) * 864e5).toISOString(); } // aplazado
  const now = Date.UTC(2026, 9, 1 + ri(7, 63));
  const base = {}, pl = {}; const apis = [];
  for (let a = 1; a <= 60; a++) { base[a] = { t: TEAMS[ri(0, 19)], p: ['POR', 'DEF', 'MED', 'DEL'][ri(0, 3)] }; const j = {}; for (let r = 1; r <= 8; r++) if (rnd() < 0.7) j[r] = ri(-3, 15); pl[a] = { j }; apis.push(a); }
  base['-1'] = { t: 'T0', p: 'ENT' };
  const season = { pl, coach: { T0: { j: { 1: 5, 2: 2, 3: 0, 4: 5, 5: 2 } } } };
  const pick = (n) => Array.from({ length: n }, () => (rnd() < 0.1 ? null : apis[ri(0, 59)]));
  const members = {}, snaps = {};
  for (let u = 0; u < 6; u++) {
    members['u' + u] = { r0: ri(1, 3), rp: rnd() < 0.5 ? { 1: 7 } : {}, lineup: { POR: pick(1), DEF: pick(4), MED: pick(4), DEL: pick(2) }, cap: rnd() < 0.5 ? apis[ri(0, 59)] : null, coach: rnd() < 0.5 ? -1 : null, squad: apis.slice(0, 20), cash: ri(-1, 9) };
  }
  for (let r = 1; r <= 8; r++) { snaps[r] = {}; for (const u of Object.keys(members)) if (rnd() < 0.8) snaps[r][u] = { ok: rnd() < 0.85, lu: members[u].lineup, cp: members[u].cap, co: members[u].coach, bn: apis.slice(20, 26), rl: {} }; }
  const stats = { 1: { 5: [0, 0, 0, 0, 0, 1, 0, 0, 0] }, 3: { 5: [0, 0, 0, 0, 0, 2, 0, 0, 0] }, 5: { 5: [0, 0, 0, 0, 0, 2, 0, 0, 0] } };
  const cmp = (name, a, b) => { runs++; if (JSON.stringify(a) !== JSON.stringify(b)) { fails++; if (fails < 5) console.log('DIFERENCIA en', name, 'iteración', it, '\n  antes:', JSON.stringify(a).slice(0, 300), '\n  ahora:', JSON.stringify(b).slice(0, 300)); } };
  cmp('coreMatches', oldCore(matches, now), newCore(matches, now));
  cmp('currentRound', oldCur(matches, now), newCur(matches, now));
  cmp('doneRounds', oldDone(matches, now), newDone(matches, now));
  cmp('planSettle', oldSettle({ matches, now, members, snaps, season, base, capOn: it % 2 === 0 }), newSettle({ matches, now, members, snaps, season, base, capOn: it % 2 === 0 }));
  cmp('planRound', oldRound({ now, matches, members, done: new Map() }), newRound({ now, matches, members, done: new Map() }));
  cmp('planSuspensions', oldSus({ matches, stats, base }), newSus({ matches, stats, base }));
}
console.log(fails ? `FALLO: ${fails} diferencias en ${runs} comparaciones` : `ok: ${runs} comparaciones idénticas (jornadas normales intactas)`);
process.exit(fails ? 1 : 0);
