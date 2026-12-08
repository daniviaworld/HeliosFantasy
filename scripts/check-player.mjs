// SOLO LECTURA: valor de un jugador en cada liga, su historial (vh), sus puntos por jornada y quién lo tiene.
import admin from 'firebase-admin';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const Q = (process.env.NOMBRE || 'Mbapp').toLowerCase();
const cat = (await db.doc('catalog/main').get()).data();
const ps = (await db.doc('points/season').get()).data() || {};
const hits = cat.players.filter((p) => (p.n || '').toLowerCase().includes(Q));
for (const p of hits) {
  console.log(`\n### ${p.n} (a=${p.a}, ${p.t} ${p.p}) · valor base catálogo ${p.v} M${p.x ? ' · NO DISPONIBLE' : ''}`);
  const j = ((ps.pl || {})[p.a] || {}).j || {};
  console.log('  puntos por jornada:', Object.entries(j).map(([r, v]) => `J${r}:${v}`).join(' '));
  const leagues = await db.collection('leagues').get();
  for (const L of leagues.docs) {
    const st = (await L.ref.collection('market').doc('state').get()).data() || {};
    const v = (st.values || {})[p.a], vh = (st.vh || {})[p.a];
    const own = [];
    for (const m of (await L.ref.collection('members').get()).docs) { const d = m.data(); if ((d.squad || []).map(String).includes(String(p.a))) own.push(d.name || m.id); }
    const inList = (st.listings || []).some((x) => String(x.a ?? x) === String(p.a));
    console.log(`  Liga ${L.data().name}: valor ${v ?? '(base) ' + p.v} M · vr ${st.vr} · ronda mercado ${st.round} · en el mercado: ${inList} · lo tiene: ${own.join(', ') || 'nadie'}`);
    console.log(`    historial últimos cierres: ${vh ? vh.join(' → ') : '-'}`);
    const mem = {}; for (const m of (await L.ref.collection('members').get()).docs) mem[m.id] = m.data();
    for (const rd of (await L.ref.collection('rounds').get()).docs.filter((d) => /^\d+$/.test(d.id)).sort((x, y) => +y.id - +x.id).slice(0, 3)) {
      const el = rd.data().elig || {}, r = rd.id;
      for (const [uid, e] of Object.entries(el)) {
        const inLu = ['POR', 'DEF', 'MED', 'DEL'].some((q) => ((e.lu || {})[q] || []).map(String).includes(String(p.a))), inBn = (e.bn || []).map(String).includes(String(p.a));
        if (!inLu && !inBn) continue;
        const d = mem[uid] || {};
        console.log(`    foto J${r}: lo tenía ${d.name || uid} (${inLu ? 'once' : 'banquillo'}) · ok:${e.ok} alineados:${e.n} saldoNeg:${!!e.neg} · puntos J${r}: ${(d.rp || {})[r]} · 11 ideal cobrados J${r}: ${(d.ip || {})[r]}`);
      }
      for (const [uid, d] of Object.entries(mem)) if ((d.ip || {})[r] != null && (d.squad || []).map(String).includes(String(p.a))) console.log(`    ahora lo tiene ${d.name || uid}: 11 ideal cobrados J${r}: ${d.ip[r]}`);
    }
  }
}
