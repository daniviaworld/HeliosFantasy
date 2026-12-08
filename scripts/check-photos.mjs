// SOLO LECTURA: qué jugadores del catálogo (sin los «No disponible») no tienen foto real.
// API-Football devuelve una imagen genérica «NO PHOTO YET» (HTTP 200) cuando no tiene foto: se detecta comparando con ella.
import admin from 'firebase-admin';
import { createHash } from 'node:crypto';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const cat = (await db.doc('catalog/main').get()).data();
const IMGP = 'https://media.api-sports.io/football/';
const url = (q) => (q.b && (Math.abs(q.a) >= 1e7 || q.pb)) ? 'https://cdn.biwenger.com/i/p/' + q.b + '.png' : IMGP + (q.p === 'ENT' ? 'coachs/' + (-q.a) : 'players/' + q.a) + '.png';
const H = { 'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/124 Safari/537.36' };
async function get(u) {
  for (let i = 0; i < 3; i++) {
    try { const r = await fetch(u, { headers: H }); const b = Buffer.from(await r.arrayBuffer()); return { st: r.status, h: createHash('md5').update(b).digest('hex'), n: b.length }; }
    catch (e) { await new Promise((s) => setTimeout(s, 800)); }
  }
  return { st: 0, h: '', n: 0 };
}
const ph = new Set();
for (const u of [IMGP + 'players/999999991.png', IMGP + 'players/999999992.png', IMGP + 'coachs/999999991.png']) { const r = await get(u); if (r.st === 200) ph.add(r.h); console.log('genérica', u, r.st, r.n, r.h); }
const list = cat.players;
const all = []; let i = 0;
async function worker() {
  while (i < list.length) {
    const p = list[i++], u = url(p), r = await get(u);
    all.push({ p, u, r });
  }
}
await Promise.all(Array.from({ length: 8 }, worker));
// la imagen genérica se repite: cualquier imagen idéntica en 3 o más jugadores es la de «sin foto»
const freq = {}; for (const x of all) if (x.r.st === 200) freq[x.r.h] = (freq[x.r.h] || 0) + 1;
for (const [h, n] of Object.entries(freq)) if (n >= 3) { ph.add(h); console.log('imagen repetida', n, 'veces:', h); }
const bad = [];
for (const { p, u, r } of all) { const why = r.st !== 200 ? 'HTTP ' + r.st : ph.has(r.h) ? 'genérica' : r.n < 1500 ? 'muy pequeña' : null; if (why) bad.push({ p, u, why }); }
bad.sort((x, y) => (x.p.t + x.p.n).localeCompare(y.p.t + y.p.n));
console.log(`\nRevisados ${list.length} · SIN FOTO: ${bad.length} (de ellos «No disponible»: ${bad.filter((x) => x.p.x).length})`);
for (const { p, u, why } of bad) console.log(`  ${p.x ? '[NO DISP] ' : ''}${p.t} · ${p.n} (${p.p}) · a=${p.a}${p.b ? ' · biwenger ' + p.b : ' · sin id de Biwenger'} · ${why}`);
// ¿tendrían foto en Biwenger? (para los que hoy usan API-Football)
let alt = 0;
for (const { p } of bad) if (p.b && Math.abs(p.a) < 1e7) { const r = await get('https://cdn.biwenger.com/i/p/' + p.b + '.png'); if (r.st === 200 && r.n > 1500) { alt++; console.log(`  ✓ en Biwenger sí hay foto: ${p.n} (${p.b})`); } }
console.log(`\nDe esos, con foto disponible en Biwenger: ${alt}`);
