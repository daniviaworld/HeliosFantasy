// SOLO LECTURA: busca varios nombres en el catálogo (separados por comas) y lista los no emparejados de una jornada.
import admin from 'firebase-admin';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const cat = (await db.doc('catalog/main').get()).data();
const norm = (s) => (s || '').normalize('NFD').replace(/[̀-ͯ]/g, '').toLowerCase();
const [qs, rr] = (process.env.NOMBRE || '').split('|');
for (const q of qs.split(',').map((x) => norm(x.trim())).filter(Boolean)) {
  const h = cat.players.filter((p) => norm(p.n).includes(q));
  console.log(`"${q}": ${h.length ? h.map((p) => `${p.n} [${p.t} ${p.p}] a=${p.a}${p.x ? ' NO DISPONIBLE' : ''}`).join(' | ') : 'nada'}`);
}
const R = +(rr || 16), un = ((await db.doc('points/unmatched').get()).data() || {}).items || [];
for (const u of un.filter((u) => u.r === R)) console.log(`sin emparejar J${R}: ${u.code} ${u.names[0]} (ESPN ${u.espnId}) ${u.pos} · ${u.s && u.s.minutes}' · partido ${u.m}`);
