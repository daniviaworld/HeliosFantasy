// Sonda: ¿qué estadísticas por jugador da ESPN (API "core") en un partido de LaLiga? Solo lee.
const H = { 'User-Agent': 'Mozilla/5.0', Accept: 'application/json' };
const g = async (u) => (await fetch(u, { headers: H })).json();
const sb = await g('https://site.api.espn.com/apis/site/v2/sports/soccer/esp.1/scoreboard?dates=20261205');
const ev = (sb.events || []).find((e) => /Barcelona/.test(e.name)) || (sb.events || [])[0];
console.log('PARTIDO', ev && ev.id, ev && ev.name);
const comp = ev.competitions[0];
for (const c of comp.competitors) {
  const ros = await g(`https://sports.core.api.espn.com/v2/sports/soccer/leagues/esp.1/events/${ev.id}/competitions/${comp.id}/competitors/${c.id}/roster?lang=es`);
  const ents = ros.entries || [];
  console.log('EQUIPO', c.team && c.team.displayName, ents.length, 'jugadores');
  if (ents[0]) console.log('  claves', Object.keys(ents[0]).join(','));
  for (const e of ents.slice(0, 40)) {
    if (!e.displayName && e.athlete && e.athlete.$ref) { try { e.displayName = (await g(e.athlete.$ref)).displayName; } catch {} }
    if (!/Raphinha|Pedri|Kound|Szcz|Garc|Oblak|Vin/.test(e.displayName || '')) continue;
    const st = e.statistics && e.statistics.$ref; if (!st) { console.log(' ', e.displayName, 'sin stats'); continue; }
    const s = await g(st);
    const cats = (s.splits && s.splits.categories) || [];
    console.log(`\n## ${e.displayName}`);
    for (const k of cats) console.log('  [' + k.name + '] ' + (k.stats || []).filter((x) => x.value).map((x) => x.name + '=' + x.value).join(' '));
    console.log('  TODAS:', cats.flatMap((k) => (k.stats || []).map((x) => x.name)).join(','));
  }
}
