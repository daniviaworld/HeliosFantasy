// SOLO LECTURA. Para el bucle de resultados (results-loop.yml): mira el calendario y dice
//   cerca → hay un partido en juego, empezando en ≤20 min o terminado hace <4 h (pasada cada 4 min)
//   lejos → quedan partidos en los próximos 3 días pero ninguno cerca (pasada cada 30 min)
//   fin   → no queda nada pendiente en 3 días: el bucle se para y no se relanza
import admin from 'firebase-admin';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const fx = (await admin.firestore().doc('catalog/fixtures').get()).data() || {};
const now = Date.now(), ms = (fx.matches || []).filter((m) => !m.adv);
const t = (m) => +new Date(m.d);
const near = ms.some((m) => m.st === 'in' || (t(m) <= now + 20 * 60e3 && t(m) >= now - 4 * 3600e3) || (m.st !== 'post' && t(m) < now && t(m) > now - 12 * 3600e3));
const soon = ms.some((m) => m.st !== 'post' && t(m) > now && t(m) <= now + 3 * 86400e3);
console.log(near ? 'cerca' : soon ? 'lejos' : 'fin');
process.exit(0);
