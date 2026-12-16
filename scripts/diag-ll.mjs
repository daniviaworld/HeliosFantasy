// SOLO LECTURA: Liga de ligas (lstats, lclash) y estado del directo. No escribe nada.
import admin from 'firebase-admin';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const T = (t) => new Date(t).toLocaleString('es-ES', { timeZone: 'Europe/Madrid', weekday: 'short', day: '2-digit', month: '2-digit', hour: '2-digit', minute: '2-digit', second: '2-digit' });
console.log('ahora', T(Date.now()));
const fx = (await db.doc('catalog/fixtures').get());
const ms = (fx.data().matches || []).filter((m) => m.r === 16);
console.log('fixtures escrito', T(fx.updateTime.toMillis()), ms.map((m) => `${m.h}-${m.a}[${m.st}] ${m.hs ?? ''}-${m.as ?? ''}`).join(' · '));
const lv = await db.doc('points/live').get(); const L = lv.data() || {};
console.log('points/live escrito', T(lv.updateTime.toMillis()), 'claves', Object.keys(L).join(','));
for (const [k, v] of Object.entries(L.m || L.matches || {})) console.log('  live', k, JSON.stringify({ r: v.r, st: v.st, h: v.h, a: v.a, n: Object.keys(v.pl || {}).length }));
const ps = await db.doc('points/season').get(); console.log('points/season escrito', T(ps.updateTime.toMillis()));
const cl = await db.collection('lclash').get();
cl.forEach((d) => console.log('lclash', d.id, JSON.stringify(d.data())));
const ls = await db.collection('lstats').get();
ls.forEach((d) => console.log('lstats', d.id, 'escrito', T(d.updateTime.toMillis()), JSON.stringify(d.data())));
for (const L of (await db.collection('leagues').get()).docs) {
  const ms = await L.ref.collection('market').doc('state').get();
  const x = ms.data() || {};
  console.log('mercado', L.data().name, 'escrito', ms.exists ? T(ms.updateTime.toMillis()) : '-', '· cierre', x.end ? T(x.end) : '-', '· ronda', x.round);
}
