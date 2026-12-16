// Quita de points/season los puntos de jornadas con reglas de Fantasy (desde V3_FROM) de jugadores con 0 minutos
// (tarjeta en el banquillo, portero suplente con goles encajados). Sus estadísticas se quedan (cuentan para sanciones).
// Con APLICAR distinto de "si" solo enseña lo que haría. No toca a los mánagers (sus puntos de jornada ya cerrados no cambian).
import admin from 'firebase-admin';
import { V3_FROM } from './results-lib.mjs';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const GO = process.env.APLICAR === 'si';
const cat = (await db.doc('catalog/main').get()).data(); const byA = {}; for (const p of cat.players) byA[p.a] = p;
const sref = db.doc('points/season'), season = (await sref.get()).data() || {};
const upd = {};
for (const d of (await db.collection('points').get()).docs) {
  const m = /^s(\d+)$/.exec(d.id); if (!m || +m[1] < V3_FROM) continue; const r = m[1];
  for (const [a, st] of Object.entries((d.data() || {}).pl || {})) {
    if ((st[0] | 0) > 0) continue;
    const e = (season.pl || {})[a]; if (!e || !e.j || e.j[r] == null) continue;
    const j = { ...e.j }; delete j[r];
    console.log(`${byA[a] ? byA[a].n + ' (' + byA[a].t + ')' : a}: J${r} ${e.j[r]} pts sin haber jugado → se quita`);
    if (Object.keys(j).length) { upd[`pl.${a}.j.${r}`] = admin.firestore.FieldValue.delete(); upd[`pl.${a}.t`] = Object.values(j).reduce((x, y) => x + y, 0); }
    else upd[`pl.${a}`] = admin.firestore.FieldValue.delete();
  }
}
if (!Object.keys(upd).length) console.log('Nada que corregir.');
else if (!GO) console.log('PRUEBA: no se ha escrito nada. Cambios:', Object.keys(upd).join(', '));
else { await sref.update(upd); console.log('Corregido en points/season:', Object.keys(upd).join(', ')); }
