// Publica firestore.rules del repositorio como reglas de Firestore.
// DRY_RUN=1 (por defecto en el workflow): enseña las diferencias con las publicadas y comprueba que compilan
// (crea un conjunto de reglas sin activarlo), pero NO las publica.
import admin from 'firebase-admin';
import { readFileSync } from 'node:fs';
admin.initializeApp({ credential: admin.credential.cert(JSON.parse(process.env.FIREBASE_SERVICE_ACCOUNT)) });
const DRY = !!process.env.DRY_RUN;
const src = readFileSync(new URL('../firestore.rules', import.meta.url), 'utf8');
const sr = admin.securityRules();
let cur = '';
try { const rs = await sr.getFirestoreRuleset(); cur = rs.source.map((f) => f.content).join('\n'); console.log(`Publicadas ahora: ${rs.name} (${rs.createTime})`); }
catch (e) { console.log('No se pudieron leer las reglas publicadas:', e.message); }
const a = cur.split('\n'), b = src.split('\n');
const sa = new Set(a), sb = new Set(b);
const quit = a.filter((l) => !sb.has(l) && l.trim()), add = b.filter((l) => !sa.has(l) && l.trim());
console.log(`\nLíneas que se quitan (${quit.length}):`); quit.forEach((l) => console.log('  - ' + l));
console.log(`Líneas que se añaden (${add.length}):`); add.forEach((l) => console.log('  + ' + l));
if (!quit.length && !add.length) { console.log('\nLas publicadas ya son iguales a las del repositorio. Nada que hacer.'); process.exit(0); }
if (DRY) {
  const rs = await sr.createRuleset(admin.securityRules().createRulesFileFromSource('firestore.rules', src));
  console.log(`\nCompilan bien (conjunto de prueba ${rs.name}, NO activado). SOLO PRUEBA: no se publica nada.`);
} else {
  const rs = await sr.releaseFirestoreRulesetFromSource(src);
  console.log(`\nPUBLICADAS: ${rs.name}`);
}
