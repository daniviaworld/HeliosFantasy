// Sonda: puntuaciones por partido que guarda Biwenger (score1..score8) para comparar con LaLiga Fantasy. Solo lee.
const H = { 'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Safari/537.36', Accept: 'application/json' };
const bw = await (await fetch('https://cf.biwenger.com/api/v2/competitions/la-liga/data?lang=es&score=5', { headers: H })).json();
const all = Object.values(bw.data.players);
const want = ['raphinha', 'pedri', 'lamine', 'mbappe', 'vinicius', 'oblak', 'courtois', 'diomande', 'koundé', 'kounde', 'giuliano'];
const pick = all.filter((p) => want.some((w) => String(p.slug).includes(w))).slice(0, 12);
for (const p of pick) {
  const u = `https://cf.biwenger.com/api/v2/players/la-liga/${p.slug}?lang=es&fields=*,reports(points,rawStats,match(date,round,home,away))`;
  try {
    const j = await (await fetch(u, { headers: H })).json(); const reps = (j.data && j.data.reports) || [];
    reps.sort((a, b) => (a.match && a.match.date || 0) - (b.match && b.match.date || 0));
    console.log(`\n## ${p.name} (${p.slug}) · ${reps.length} partidos`);
    for (const x of reps.slice(-5)) {
      const r = x.rawStats || {}; const sc = [1, 2, 3, 4, 5, 6, 7, 8].map((n) => `s${n}=${r['score' + n] ?? '-'}`).join(' ');
      const d = x.match && x.match.date ? new Date(x.match.date * 1000).toISOString().slice(0, 10) : '?';
      const extra = Object.entries(r).filter(([k]) => !/^score|^pos|price|roundPhase|home|away|Score$/.test(k)).map(([k, v]) => k + ':' + v).join(' ');
      console.log(`  ${d} ${x.match && x.match.round && x.match.round.name} · ${sc} · ${extra}`);
    }
  } catch (e) { console.log(p.slug, 'falló', e.message); }
}
