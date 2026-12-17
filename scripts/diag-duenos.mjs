// SOLO LECTURA: quién tiene a los jugadores con precio dudoso, su valor, cláusula y las noticias de sus fichajes. No escribe nada.
import admin from 'firebase-admin';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const cat = (await db.doc('catalog/main').get()).data(); const byA = {}; for (const p of cat.players) byA[p.a] = p;
const ps = (await db.doc('points/season').get()).data() || {};
const Q = ['baena', 'kang-in', 'giuliano simeone', 'barrios', 'fortuno', 'dituro', 'zabiri', 'mario soriano', 'aubameyang', 'budimir', 'isco', 'berenguer', 'bartra', 'cabrera', 'nino heredia', 'de la fuente', 'vicente', 'yeremay', 'camello', 'canales', 'dimitrievski', 'angel perez', 'david soria'];
const nn = (s) => String(s || '').toLowerCase().normalize('NFD').replace(/[\u0300-\u036f]/g, '');
const tgt = cat.players.filter((p) => p.p !== 'ENT' && Q.some((q) => nn(p.n).includes(q)) && !(p.x));
const E = (m) => Math.round(m * 1e6).toLocaleString('es-ES') + ' €';
for (const L of (await db.collection('leagues').get()).docs) {
  const st = (await L.ref.collection('market').doc('state').get()).data() || {}; const V = st.values || {};
  const mem = (await L.ref.collection('members').get()).docs.map((d) => ({ id: d.id, ...d.data() }));
  const ns = (await L.ref.collection('news').get()).docs.map((d) => d.data());
  const list = new Set((st.listings || []).map((x) => String(x.a ?? x)));
  console.log(`\n===== ${L.data().name}`);
  for (const p of tgt) {
    const own = mem.filter((m) => (m.squad || []).map(String).includes(String(p.a)));
    const v = V[p.a] ?? p.v;
    const hist = ns.filter((x) => String(x.a) === String(p.a) && !x.undone && !x.to).sort((a, b) => a.ts - b.ts).slice(-3).map((x) => new Date(x.ts).toISOString().slice(5, 10) + ' ' + String(x.x || '').slice(0, 110));
    const lu = (m) => ['POR', 'DEF', 'MED', 'DEL'].some((q) => ((m.lineup || {})[q] || []).map(String).includes(String(p.a)));
    console.log(`  ${p.n} (${p.t} ${p.p}) · valor ${E(v)} · pts ${(ps.pl[p.a] || {}).t ?? 0} · ${own.length ? 'lo tiene ' + own.map((m) => `${m.name}${lu(m) ? ' (titular)' : ''}${(m.pm || {})[p.a] && m.pm[p.a].c != null ? ' cláusula ' + E(m.pm[p.a].c) : ''}${(m.selling || {})[p.a] != null ? ' EN VENTA ' + E(m.selling[p.a]) : ''}`).join(', ') : 'libre'}${list.has(String(p.a)) ? ' · en el mercado' : ''}`);
    for (const h of hist) console.log('      ' + h);
  }
}
