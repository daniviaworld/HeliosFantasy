// market-run con Firestore falso: foto de los adelantados (a23) solo al empezar el primero, una sola vez, y sin tocar la jornada normal
import { runMarket } from './market-run.mjs';
import { makeDb } from './fakedb.mjs';
let fail = 0; const ok = (c, m) => { console.log((c ? 'ok: ' : 'FALLO: ') + m); if (!c) fail++; };
const base = [{ a: 1, n: 'A', t: 'RMA', p: 'DEL', v: 5 }, { a: 2, n: 'B', t: 'GET', p: 'DEF', v: 3 }];
const mk = (id, r, d, h, a, st = 'pre', adv) => ({ id, r, d, h, a, st, hn: h, an: a, hs: 0, as: 0, ...(adv ? { adv: true } : {}) });
const matches = [];
for (let i = 0; i < 10; i++) matches.push(mk('p' + i, 14, '2026-11-28T18:00:00Z', 'X' + i, 'Y' + i, 'post'));
for (let i = 0; i < 10; i++) matches.push(mk('q' + i, 15, '2026-12-05T18:00:00Z', 'X' + i, 'Y' + i, 'pre'));
matches.push(mk('a1', 23, '2026-12-02T18:00:00Z', 'RSO', 'RMA', 'pre', true), mk('a2', 23, '2026-12-02T20:30:00Z', 'BAR', 'ATM', 'pre', true));
const lu = { POR: [], DEF: [], MED: [], DEL: [] };
const db = makeDb({
  'catalog/main': { players: base },
  'catalog/fixtures': { matches },
  'leagues/L1': { name: 'Liga', rules: {}, memberUids: ['u1'] },
  'leagues/L1/market/draft': { status: 'done' },
  'leagues/L1/market/state': { end: Date.parse('2027-01-01T00:00:00Z'), round: 1, values: {}, listings: Array.from({ length: 18 }, (_, i) => 100 + i) },
  'leagues/L1/members/u1': { name: 'Fran', cash: 10, squad: [1, 2], lineup: lu, role: {}, selling: {} },
});
const quiet = () => {};
const t = (s) => Date.parse(s);
let r = await runMarket({ db, now: t('2026-12-02T17:30:00Z'), log: quiet });
ok(![...db.store.keys()].some((k) => k.includes('/rounds/')), 'antes de las 19:00 no hay ninguna foto');
r = await runMarket({ db, now: t('2026-12-02T18:00:30Z'), log: quiet });
const a23 = db.store.get('leagues/L1/rounds/a23');
ok(!!a23 && a23.adv === true && a23.ar === 23 && a23.elig && a23.elig.u1, 'a las 19:00 se hace la foto a23 con el mánager');
ok(!db.store.get('leagues/L1/rounds/15') && !db.store.get('leagues/L1/rounds/14'), 'no se hace foto de jornadas normales');
const at1 = a23.at;
await runMarket({ db, now: t('2026-12-02T18:05:00Z'), log: quiet });
ok(db.store.get('leagues/L1/rounds/a23').at === at1 || !a23.elig.u1.lu, 'segunda ejecución no repite la foto');
// el once cambia después: la foto no se toca
db.store.get('leagues/L1/members/u1').cash = -5;
await runMarket({ db, now: t('2026-12-02T19:00:00Z'), log: quiet });
ok(db.store.get('leagues/L1/rounds/a23').at === at1, 'la foto no se sobreescribe');
console.log(JSON.stringify(a23.elig.u1));
console.log(fail ? 'FALLOS ' + fail : 'TODO OK'); process.exit(fail ? 1 : 0);
