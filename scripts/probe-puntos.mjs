// Sonda: ¿qué puntos por jornada publica Biwenger para un jugador según el modo de puntuación (score=N)? Solo lee.
const H = { 'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Safari/537.36', Accept: 'application/json' };
for (const slug of ['raphinha', 'franco-mastantuono', 'pedri']) {
  for (const sc of [1, 2, 3, 4, 5, 6]) {
    const u = `https://cf.biwenger.com/api/v2/players/la-liga/${slug}?lang=es&score=${sc}&fields=*,reports(points,home,events,rawStats,match(*,round,home,away))`;
    try {
      const r = await fetch(u, { headers: H }); const j = await r.json(); const d = j.data || {};
      const reps = (d.reports || []).slice(-3).map((x) => `${x.match && x.match.round && x.match.round.name}: ${x.points}${x.rawStats ? ' raw=' + JSON.stringify(x.rawStats).slice(0, 300) : ''}`);
      console.log(`${slug} score=${sc}: HTTP ${r.status} · ${d.name || ''} · campos: ${Object.keys(d).slice(0, 30).join(',')} · últimas: ${reps.join(' | ')}`);
    } catch (e) { console.log(slug, sc, 'falló', e.message); }
  }
}
