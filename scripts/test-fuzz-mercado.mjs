// Fuzz del cierre de mercado: dinero y propiedad se conservan, nadie ficha de un mánager sin aceptar, sin duplicados.
import { planClose } from './market-lib.mjs';
let seed = 99; const rnd = () => ((seed = (seed * 1664525 + 1013904223) >>> 0) / 4294967296);
let bad = 0, runs = 0; const ko = (m, x) => { bad++; if (bad < 6) console.log('FALLO:', m, x || ''); };
for (let it = 0; it < 3000; it++) {
  const base = {}; for (let a = 1; a <= 120; a++) base[a] = { n: 'J' + a, v: 1 + rnd() * 10, t: 'T' + (a % 7), p: ['POR', 'DEF', 'MED', 'DEL'][a % 4] };
  const nm = 2 + Math.floor(rnd() * 4), members = {}; let next = 1;
  for (let i = 0; i < nm; i++) { const sq = []; const k = 11 + Math.floor(rnd() * 14); for (let j = 0; j < k; j++) sq.push(next++); const sell = {}; for (const a of sq) if (rnd() < 0.25) sell[a] = +(1 + rnd() * 8).toFixed(2); members['u' + i] = { name: 'M' + i, cash: +(rnd() * 60 - 5).toFixed(2), squad: sq, lineup: { POR: [], DEF: [], MED: [], DEL: [] }, role: {}, selling: sell, pm: {}, rev: 0 }; }
  const listings = []; for (let j = 0; j < 12; j++) listings.push(next++);
  const bids = {}; for (const u of Object.keys(members)) { bids[u] = {}; for (let j = 0; j < 6; j++) { const a = rnd() < 0.5 ? pickL(listings) : pickAny(members); if (a != null) bids[u][a] = +(rnd() * 14).toFixed(2); } }
  function pickL(l) { return l[Math.floor(rnd() * l.length)]; }
  function pickAny(ms) { const m = Object.values(ms)[Math.floor(rnd() * Object.keys(ms).length)]; return m.squad[Math.floor(rnd() * m.squad.length)]; }
  const before = JSON.parse(JSON.stringify(members));
  const debt = pickL([0, 0, 20]);
  const r = planClose({ now: 1e9, state: { end: 1000, round: 1, values: {}, listings }, members, bids, base, perDay: 12, debtPct: debt, rng: rnd, minSquad: 11, clubMax: pickL([0, 0, 3]) });
  runs++;
  const after = {}; for (const [u, m] of Object.entries(before)) after[u] = r.memberUpdates[u] ? { ...m, ...r.memberUpdates[u] } : m;
  // 1) un jugador solo en una plantilla
  const seen = new Map(); for (const [u, m] of Object.entries(after)) for (const a of m.squad) { if (seen.has(a)) ko('jugador duplicado', a); seen.set(a, u); }
  // 2) un jugador de mánager NO cambia de dueño sin aceptación
  for (const [u, m] of Object.entries(before)) for (const a of m.squad) if (seen.get(a) !== u) ko('jugador de mánager cambió de dueño sin oferta aceptada', a);
  // 3) dinero: solo cambia por compras a la liga
  const cpuSpent = r.sold.filter((s) => listings.includes(s.a)).reduce((s, x) => s + x.amt, 0);
  const sum = (o) => Object.values(o).reduce((s, m) => s + m.cash, 0);
  if (Math.abs(sum(before) - cpuSpent - sum(after)) > 0.02) ko('dinero no cuadra', [sum(before), cpuSpent, sum(after)]);
  // 4) tamaños y saldos
  for (const [u, m] of Object.entries(after)) { if (m.squad.length > 26) ko('plantilla > 26', u); if (m.cash < -0.011 - (before[u].cash < 0 ? -before[u].cash : 0) - (debt ? 1e9 : 0)) ko('saldo imposible', m.cash); }
  // 5) cada oferta: comprador ≠ vendedor, existe, el jugador sigue siendo del vendedor y ya no está en venta
  for (const o of r.offers) { if (o.buyer === o.seller) ko('oferta a sí mismo'); if (!after[o.seller].squad.includes(o.a)) ko('oferta de jugador que no es del vendedor'); if (after[o.seller].selling && after[o.seller].selling[o.a] != null) ko('sigue en venta con oferta'); }
  // 6) las ofertas solo si hay una puja >= mínimo
  for (const o of r.offers) { const ask = Math.min(before[o.seller].selling[o.a], Math.round(base[o.a].v * 1.25 * 100) / 100); if (!(o.amount >= ask - 1e-9) || bids[o.buyer][o.a] !== o.amount) ko('oferta inconsistente con la puja', o); }
}
console.log(bad ? 'FALLOS ' + bad : `ok: ${runs} cierres aleatorios sin incoherencias`); process.exit(bad ? 1 : 0);
