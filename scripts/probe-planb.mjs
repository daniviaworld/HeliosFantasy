// Sonda de fuentes alternativas de plantillas (plan B si Biwenger falla). Solo lee y cuenta; no guarda nada.
const H = { 'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124 Safari/537.36', Accept: 'application/json' };
const urls = [
  ['LaLiga Fantasy v3', 'https://api-fantasy.llt-services.com/api/v3/players?x-lang=es'],
  ['LaLiga Fantasy v4', 'https://api-fantasy.llt-services.com/api/v4/players?x-lang=es'],
  ['LaLiga Fantasy v3 /teams', 'https://api-fantasy.llt-services.com/api/v3/teams?x-lang=es'],
  ['SofaScore plantilla R. Madrid', 'https://api.sofascore.com/api/v1/team/2829/players'],
  ['SofaScore www plantilla R. Madrid', 'https://www.sofascore.com/api/v1/team/2829/players'],
  ['FotMob equipo R. Madrid', 'https://www.fotmob.com/api/teams?id=8633'],
  ['football-data.org sin clave', 'https://api.football-data.org/v4/competitions/PD/teams'],
  ['ESPN plantilla R. Madrid', 'https://site.api.espn.com/apis/site/v2/sports/soccer/esp.1/teams/86/roster'],
];
for (const [n, u] of urls) {
  try {
    const r = await fetch(u, { headers: H }); const t = await r.text(); let info = '';
    try { const j = JSON.parse(t); const arr = Array.isArray(j) ? j : (j.players || j.athletes || j.teams || j.squad || null);
      info = Array.isArray(arr) ? `${arr.length} elementos · campos: ${Object.keys(arr[0] || {}).slice(0, 25).join(', ')}` : 'claves: ' + Object.keys(j).slice(0, 15).join(', ');
    } catch (e) { info = 'no es JSON: ' + t.slice(0, 80).replace(/\s+/g, ' '); }
    console.log(`${n}: HTTP ${r.status} · ${info}`);
  } catch (e) { console.log(`${n}: falló ${e.message}`); }
}
