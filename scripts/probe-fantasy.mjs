// Prueba (solo lee, no guarda nada): puntos de la jornada 15 con las reglas de LaLiga Fantasy a partir de las
// estadísticas detalladas de ESPN, comparados con las puntuaciones que guarda Biwenger para cada partido.
import { norm } from './lib.mjs';
const H = { 'User-Agent': 'Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/124 Safari/537.36', Accept: 'application/json' };
const g = async (u, n = 3) => { for (let i = 0; i < n; i++) { try { const r = await fetch(u, { headers: H }); if (r.ok) return await r.json(); } catch {} await new Promise((r) => setTimeout(r, 800)); } return null; };
const pool = async (xs, k, f) => { const out = []; let i = 0; await Promise.all(Array.from({ length: k }, async () => { while (i < xs.length) { const j = i++; out[j] = await f(xs[j]); } })); return out; };
const DAYS = (process.env.DAYS || '20261128,20261129,20261130,20261201,20261202,20261203,20261205,20261206,20261207').split(',');
const POS = { G: 'POR', D: 'DEF', M: 'MED', F: 'DEL' };
const names = new Set();
// ---- ESPN
const rows = [];
for (const d of DAYS) {
  const sb = await g(`https://site.api.espn.com/apis/site/v2/sports/soccer/esp.1/scoreboard?dates=${d}`);
  for (const ev of (sb && sb.events) || []) {
    const comp = ev.competitions[0]; if (!comp.status.type.completed) continue;
    for (const c of comp.competitors) {
      const ros = await g(`https://sports.core.api.espn.com/v2/sports/soccer/leagues/esp.1/events/${ev.id}/competitions/${comp.id}/competitors/${c.id}/roster?lang=es&limit=60`);
      const ents = (ros && ros.entries) || [];
      await pool(ents, 8, async (e) => {
        const st = e.statistics && await g(e.statistics.$ref); if (!st) return;
        const s = {}; for (const k of (st.splits && st.splits.categories) || []) for (const x of k.stats || []) { s[x.name] = +x.value || 0; names.add(x.name); }
        if (!s.minutes) return;
        const at = e.athlete && await g(e.athlete.$ref);
        const pos = POS[(at && at.position && at.position.abbreviation || '').slice(0, 1)] || 'MED';
        rows.push({ date: d, team: c.team ? c.team.displayName : c.id, teamId: c.id, name: (at && at.displayName) || e.playerId, pos, s, ev: ev.name });
      });
    }
  }
}
console.log('ESTADISTICAS ESPN:', [...names].sort().join(' '));
// ---- reglas Fantasy (sin Puntos DAZN)
const GOAL = { POR: 6, DEF: 6, MED: 5, DEL: 4 }, CS = { POR: 4, DEF: 3, MED: 2, DEL: 1 }, LOST = { POR: 8, DEF: 8, MED: 10, DEL: 12 };
function fantasy(s, pos) {
  const b = {}; const m = s.minutes;
  b.min = m >= 60 ? 2 : 1;
  b.gol = (s.totalGoals || 0) * GOAL[pos];
  b.asis = (s.goalAssists || 0) * 3;
  b.asisSin = Math.max(0, (s.bigChanceCreated || 0) - (s.goalAssists || 0));
  b.cero = m >= 60 && !s.goalsConceded ? CS[pos] : 0;
  b.penFall = -2 * (s.penaltyKickMissed || s.penaltyMissed || 0);
  b.penPar = 5 * (s.penaltyKicksSaved || 0);
  b.penProv = 2 * (s.penaltyKickWon || s.penaltyWon || s.wonPenalty || 0);
  b.penCom = -2 * (s.penaltyKickConceded || 0);
  b.encaj = -Math.floor((s.goalsConceded || 0) / 2) * (pos === 'POR' || pos === 'DEF' ? 2 : 1);
  const dbl = s.secondYellow || 0;
  b.tarj = dbl ? -1 - 1 : -(s.yellowCards || 0) + (s.redCards && !dbl ? -3 : 0);
  b.paradas = pos === 'POR' ? Math.floor((s.saves || 0) / 2) : 0;
  b.tiros = Math.floor((s.shotsOnTarget || 0) / 2);
  b.regates = Math.floor((s.wonContest || 0) / 2);
  b.centros = Math.floor((s.accurateCrosses || 0) / 2);
  b.recup = Math.floor(((s.ballRecovery || 0) + (s.interceptions || 0)) / 5);
  b.despejes = Math.floor((s.effectiveClearance || s.totalClearance || 0) / 3);
  b.perd = -Math.floor(((s.inaccuratePasses || 0) + (s.turnover || 0) + Math.max(0, (s.totalContest || 0) - (s.wonContest || 0))) / LOST[pos]);
  b.og = -2 * (s.ownGoals || 0);
  return { b, t: Object.values(b).reduce((a, x) => a + x, 0) };
}
// ---- Biwenger (puntuaciones guardadas por partido)
const bw = await g('https://cf.biwenger.com/api/v2/competitions/la-liga/data?lang=es&score=5');
const bteams = bw.data.teams, bpl = Object.values(bw.data.players);
const tk = (s) => norm(s).replace(/\b(fc|cf|rcd|rc|cd|ud|sd|ca|real|club|de|deportivo|balompie)\b/g, '').replace(/\s+/g, ' ').trim();
const teamOf = {}; for (const t of Object.values(bteams)) teamOf[t.id] = tk(t.name);
const findBw = (r) => {
  const rt = tk(r.team), n = norm(r.name), last = n.split(' ').pop();
  const same = bpl.filter((p) => { const t = teamOf[p.teamID] || ''; return t && (rt.includes(t) || t.includes(rt) || rt.split(' ')[0] === t.split(' ')[0]); });
  return same.find((p) => norm(p.name) === n) || same.find((p) => norm(p.name).split(' ').pop() === last) || same.find((p) => n.includes(norm(p.name)) || norm(p.name).includes(last));
};
const out = [];
await pool(rows, 6, async (r) => {
  const p = findBw(r); if (p && p.position >= 1 && p.position <= 4) r.pos = ['', 'POR', 'DEF', 'MED', 'DEL'][p.position]; const f = fantasy(r.s, r.pos); let sc = null;
  if (p) {
    const j = await g(`https://cf.biwenger.com/api/v2/players/la-liga/${p.slug}?lang=es&fields=*,reports(rawStats,match(date,round))`);
    const reps = ((j && j.data && j.data.reports) || []).filter((x) => x.match && x.match.date && Math.abs(x.match.date * 1000 - Date.UTC(+r.date.slice(0, 4), +r.date.slice(4, 6) - 1, +r.date.slice(6, 8), 12)) < 36 * 3600e3);
    if (reps[0]) sc = reps[0].rawStats;
  }
  out.push({ ...r, f, sc, bwName: p && p.name });
});
// ¿qué score de Biwenger encaja con "reglas Fantasy + 0..4 puntos DAZN"?
for (const k of ['score1', 'score2', 'score3', 'score5', 'score6', 'score7', 'score8']) {
  const v = out.filter((o) => o.sc && o.sc[k] != null); const d = v.map((o) => o.sc[k] - o.f.t);
  const inR = d.filter((x) => x >= 0 && x <= 4).length, ex = d.filter((x) => Math.abs(x) <= 1).length;
  console.log(`${k}: ${v.length} jugadores · diferencia en 0..4: ${inR} (${Math.round(100 * inR / v.length)}%) · media ${(d.reduce((a, x) => a + x, 0) / v.length).toFixed(2)}`);
}
const RAW = ['minutes','ballRecovery','interceptions','possWonDef3rd','possWonMid3rd','possWonAtt3rd','effectiveTackles','totalTackles','effectiveClearance','totalClearance','turnover','inaccuratePasses','totalContest','wonContest','timesTackled','duelsLost','aerialsLost','inaccurateCrosses','inaccurateLongBalls','offsides','saves','goalsConceded','shotsOnTarget','bigChanceCreated','shotAssists','accurateCrosses','totalCrosses','touches','accuratePasses','totalPasses'];
for (const o of out) if (/Danjuma|Oblak|Lejeune|Raphinha|Pedri|Kound|Pepelu|Diomande|Mbapp|Vin.cius|Courtois/.test(o.name)) console.log('RAW', o.name, o.pos, 'base=' + o.f.t, 'sofa=' + (o.sc && o.sc.sofascore), 'picas=' + (o.sc && o.sc.picas), Object.entries(o.f.b).filter(([, x]) => x).map(([k, x]) => k + ':' + x).join(' '), '||', RAW.map((k) => k + '=' + (o.s[k] || 0)).join(' '));
for (const o of out) if (o.sc && o.sc.sofascore) console.log('DUMP ' + JSON.stringify({ n: o.name, d: o.date, pos: o.pos, sofa: o.sc.sofascore, s: o.s }));
out.sort((a, b) => (b.sc && b.sc.score1 || -99) - (a.sc && a.sc.score1 || -99));
console.log('\nJUGADOR | POS | MIN | REGLAS(sin DAZN) | s1 s8 | desglose');
for (const o of out) console.log(`${o.name} (${o.bwName || '?'}) | ${o.pos} | ${o.s.minutes} | ${o.f.t} | ${o.sc ? o.sc.score1 + ' ' + o.sc.score8 : '-'} | ${Object.entries(o.f.b).filter(([, x]) => x).map(([k, x]) => k + ':' + x).join(' ')}`);
