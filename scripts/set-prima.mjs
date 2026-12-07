// Cambia la prima por punto de TODAS las ligas que la tengan en 0,1 M a 0,05 M (puntuación tipo Fantasy desde la J16:
// los puntos se duplican, así que la prima se reduce a la mitad) y deja una noticia en cada liga. DRY_RUN=1: no escribe.
import admin from 'firebase-admin';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const db = admin.firestore();
const DRY = !!process.env.DRY_RUN, FROM = 0.1, TO = 0.05;
const NEWS = [
  'Desde la jornada 16 la puntuación es la de LaLiga Fantasy (más parámetros y los puntos casi se duplican). Por eso la prima por punto baja de 0,1 M a 0,05 M.',
  'También cambian las subidas y bajadas de valor por jornada (Ajustes) y 52 jugadores pasan a su posición real (Lamine Yamal, Gordon, Brahim: DEL; Valverde: MED).',
];
const leagues = await db.collection('leagues').get();
for (const L of leagues.docs) {
  const d = L.data(), b = (d.rules || {}).bonus;
  if (b !== FROM) { console.log(`${d.name}: prima ${b ?? '-'} → no se toca`); continue; }
  console.log(`${d.name}: prima ${b} → ${TO}${DRY ? ' (PRUEBA, no se escribe)' : ''}`);
  for (const x of NEWS) console.log('   noticia: ' + x + ` (${x.length})`);
  if (DRY) continue;
  const batch = db.batch(), now = Date.now();
  batch.update(L.ref, { 'rules.bonus': TO });
  NEWS.forEach((x, i) => batch.set(L.ref.collection('news').doc(), { ts: now + i, k: 'admin', to: null, a: null, x }));
  await batch.commit();
  console.log('   hecho');
}
