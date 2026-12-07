// Sonda: ¿responden las fotos de Biwenger de todos los jugadores y entrenadores? Solo lee.
const H = { 'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/124 Safari/537.36' };
const bw = await (await fetch('https://cf.biwenger.com/api/v2/competitions/la-liga/data?lang=es&score=5', { headers: { ...H, Accept: 'application/json' } })).json();
const ps = Object.values(bw.data.players);
let ok = 0; const bad = []; let i = 0;
await Promise.all(Array.from({ length: 8 }, async () => {
  while (i < ps.length) {
    const p = ps[i++];
    let st = 0; for (let k = 0; k < 3 && st !== 200; k++) { try { const r = await fetch(`https://cdn.biwenger.com/i/p/${p.id}.png`, { headers: H }); st = r.status; await r.arrayBuffer(); } catch { st = -1; } }
    if (st === 200) ok++; else bad.push(`${p.name} (${p.id}) → ${st}`);
  }
}));
console.log(`FOTOS: ${ok} de ${ps.length} responden`); for (const b of bad) console.log('  SIN FOTO', b);
