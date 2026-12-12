// SOLO LECTURA: de dónde salen los puntos de un mánager en una jornada (once de la foto, capitán, entrenador, suplentes automáticos).
import admin from 'firebase-admin';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const Q = (process.env.NOMBRE || '').toLowerCase(), R = +(process.env.RONDA || 16);
const cat = (await db.doc('catalog/main').get()).data(); const byA = {}; for (const p of cat.players) byA[p.a] = p;
const ps = (await db.doc('points/season').get()).data() || {}, lv = (await db.doc('points/live').get()).data() || {};
const fx = (await db.doc('catalog/fixtures').get()).data() || {};
const live = {}, liveC = {}; for (const m of Object.values(lv.m || {})) if (m.r === R) { for (const [a, p] of Object.entries(m.pl || {})) live[a] = (live[a] || 0) + p; for (const [c, p] of Object.entries(m.coach || {})) liveC[c] = p; }
const st = {}; for (const m of (fx.matches || []).filter((m) => m.r === R)) { st[m.h] = m.st; st[m.a] = m.st; }
const nm = (a) => (byA[a] ? `${byA[a].n} (${byA[a].t} ${byA[a].p})` : a);
const pts = (a) => { const j = ps.pl && ps.pl[a] && ps.pl[a].j; const s = j && j[R] != null ? j[R] : null; return { s, l: live[a] ?? null }; };
const show = (a) => { const p = pts(a), t = byA[a] && byA[a].t; return `${nm(a)} · partido ${st[t] || '?'} · guardado ${p.s ?? '–'} · en directo ${p.l ?? '–'}`; };
for (const L of (await db.collection('leagues').get()).docs) {
  const snap = (await L.ref.collection('rounds').get()).docs.map((d) => d.data()).find((x) => x.round === R);
  for (const d of (await L.ref.collection('members').get()).docs) {
    const m = d.data(); if (!(m.name || '').toLowerCase().includes(Q)) continue;
    const e = snap && snap.elig && snap.elig[d.id];
    console.log(`\n== ${L.data().name} · ${m.name} · foto J${R}: ${e ? 'sí (ok ' + e.ok + ', alineados ' + e.n + ')' : 'NO'} · puntos J${R} guardados en el mánager: ${JSON.stringify((m.rp || {})[R] ?? null)}`);
    const lu = e ? e.lu : m.lineup; let tot = 0;
    for (const p of ['POR', 'DEF', 'MED', 'DEL']) for (const a of lu[p] || []) if (a != null) { const x = pts(a); const v = (x.s || 0) + (x.l || 0); const c = e && String(e.cp) === String(a) ? 2 : 1; tot += v * c; console.log(`  ${p} ${show(a)}${c === 2 ? ' · CAPITÁN x2' : ''}`); }
    const co = e ? e.co : m.coach; if (co != null) { const t = byA[co] && byA[co].t; const cs = ps.coach && ps.coach[t] && ps.coach[t].j && ps.coach[t].j[R]; const v = (cs || 0) + (liveC[t] || 0); tot += v; console.log(`  ENT ${nm(co)} · guardado ${cs ?? '–'} · en directo ${liveC[t] ?? '–'}`); }
    console.log(`  suplentes (orden): ${((e && e.bn) || []).map((a) => show(a)).join('\n                    ') || 'ninguno'}`);
    console.log(`  suma de once + capitán + entrenador (sin suplentes): ${tot}`);
  }
}
