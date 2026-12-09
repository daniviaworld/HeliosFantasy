package com.daniviaworld.helios

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.firestore.WriteBatch
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

/* Ajustes de la liga y herramientas del administrador (viewSet / viewAdm de la web). */

// ---------- piezas ----------
@Composable
fun SetRow(t: String, d: String, last: Boolean = false, right: @Composable () -> Unit) { UiState.ver;
    Row(Modifier.fillMaxWidth().padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f)) { Text(t, fontWeight = FontWeight.Bold, color = C.fg, fontSize = 15.sp); if (d.isNotEmpty()) Small(d, modifier = Modifier.padding(top = 3.dp)) }
        right()
    }
    if (!last) Hr()
}
@Composable
fun MiniPick(opts: List<Pair<String, String>>, sel: String, enabled: Boolean = true, onSel: (String) -> Unit) { UiState.ver;
    var open by remember { mutableStateOf(false) }
    val r = RoundedCornerShape(12.dp)
    Box {
        Row(Modifier.heightIn(min = 40.dp).clip(r).background(if (C.dark) Color.White.copy(alpha = 0.05f) else Color(0xFFF7F9FF)).border(1.dp, C.line, r)
            .clickable(enabled = enabled) { open = true }.padding(horizontal = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(opts.firstOrNull { it.first == sel }?.second ?: sel, color = if (enabled) C.fg else C.muted, fontSize = 15.sp); Text(" ▾", color = C.muted)
        }
        DropdownMenu(open, { open = false }, Modifier.background(C.surface)) {
            for ((k, l) in opts) DropdownMenuItem(text = { Text(l, color = if (k == sel) C.hot else C.fg) }, onClick = { open = false; onSel(k) })
        }
    }
}
private fun numKey(x: Any?): String { val d = numDn(x) ?: 0.0; return if (d == Math.floor(d)) d.toLong().toString() else d.toString() }
private fun setRule(k: String, v: Any?) { if (!S.lg.admin) { toast("Solo el administrador puede cambiar las reglas"); render(); return }; S.rules[k] = v; Cloud.rulesChanged(); render() }
private fun numRule(k: String, s: String) = setRule(k, jsNum(s.toDoubleOrNull() ?: 0.0))

// ---------- ajustes ----------
@Composable
fun ViewSet() {
    UiState.ver
    if (S.admOpen && S.lg.admin && REAL) { ViewAdm(); return }
    val adm = S.lg.admin
    H2("Ajustes de la liga")
    Small(S.lg.name + " · " + (if (adm) "Eres el administrador." else "Eres mánager de esta liga."), modifier = Modifier.padding(top = 2.dp))
    if (!adm) Text("Solo el administrador puede cambiar las reglas.", color = C.fg, fontSize = 14.sp, modifier = Modifier.padding(top = 10.dp).fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(C.surface2).padding(horizontal = 14.dp, vertical = 10.dp))
    if (adm && REAL) {
        H3("Administrar la liga")
        Panel(pad = true) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) { Text("Herramientas del administrador", fontWeight = FontWeight.Bold, color = C.fg); Small("Deshacer fichajes, saldos, plantillas, expulsar y reiniciar.") }
                Btn("Abrir", sm = true) { S.admOpen = true; render() }
            }
        }
    }
    H3("Invitar amigos")
    Panel(pad = true) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) { Small("Código de la liga"); Text(S.lg.code, fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 24.sp, letterSpacing = 2.9.sp, style = androidx.compose.ui.text.TextStyle(brush = SunBrush)) }
            Btn("Copiar", sm = true) { Ui.copy(S.lg.code, "Código copiado") }
        }
    }
    val R = S.rules
    H3("Reglas de mercado")
    Panel {
        SetRow("Ofertas anónimas", "Las ofertas de otros mánagers no muestran quién las hace.") { Sw(truthy(R["anon"])) { if (adm) setRule("anon", !truthy(R["anon"])) } }
        SetRow("Jugadores al día en el mercado", "Cuántos salen cada noche de LaLiga.") {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val pd = numI(R["perDay"])
                Btn("−", sm = true, enabled = adm) { setRule("perDay", minOf(40, maxOf(18, pd - 1)).toLong()) }
                Text(pd.toString(), fontWeight = FontWeight.Bold, color = C.fg, fontSize = 17.sp, modifier = Modifier.padding(horizontal = 10.dp))
                Btn("+", sm = true, enabled = adm) { setRule("perDay", minOf(40, maxOf(18, pd + 1)).toLong()) }
            }
        }
        SetRow("Prima por punto", "Dinero que cobra cada mánager por punto de su alineación.") {
            MiniPick(listOf("0" to "Sin primas", "0.01" to "0,01 M", "0.02" to "0,02 M", "0.05" to "0,05 M", "0.1" to "0,1 M (60 pts = 6 M)", "0.15" to "0,15 M", "0.2" to "0,2 M"), numKey(R["bonus"]), adm) { numRule("bonus", it) }
        }
        SetRow("Premio 11 ideal", "Dinero por cada jugador de tu plantilla que esté en el mejor once de la jornada.") {
            MiniPick(listOf("0" to "Sin premio", "0.25" to "0,25 M", "0.5" to "0,5 M", "1" to "1 M", "2" to "2 M", "5" to "5 M"), numKey(R["ideal"]), adm) { numRule("ideal", it) }
        }
        SetRow("Límite por club", "Máximo de jugadores del mismo club en una plantilla. Las pujas, ofertas y clausulazos que lo superen se bloquean.") {
            MiniPick(listOf("0" to "Sin límite") + listOf(2, 3, 4, 5, 6, 8, 11).map { it.toString() to it.toString() }, numKey(R["clubMax"]), adm) { numRule("clubMax", it) }
        }
        SetRow("Caducidad de ofertas", "Días que tiene el dueño para responder a una oferta antes de que caduque.") {
            MiniPick(listOf("1" to "1 día", "2" to "2 días", "3" to "3 días", "5" to "5 días", "7" to "7 días"), numKey(R["offerDays"]), adm) { numRule("offerDays", it) }
        }
        SetRow("Protección tras fichar", "Días que un jugador recién fichado no se puede clausular.") {
            MiniPick(listOf("0" to "Sin protección", "3" to "3 días", "7" to "7 días", "14" to "14 días", "21" to "21 días", "30" to "30 días"), numKey(R["lockDays"]), adm) { numRule("lockDays", it) }
        }
        SetRow("Multiplicador de cláusula", "Cláusula de los jugadores que aún no ha fichado nadie: su valor por este número. Al fichar, la cláusula queda en lo pagado y sube sola si el valor la supera.") {
            MiniPick(listOf("1.2" to "×1,2", "1.5" to "×1,5", "2" to "×2", "3" to "×3"), numKey(R["clauseMult"]), adm) { numRule("clauseMult", it) }
        }
        SetRow("Presupuesto inicial", "Dinero de cada mánager nuevo. Escribe los millones que quieras.", last = true) {
            var b by remember(R["budget"]) { mutableStateOf(numD(R["budget"]).let { if (it == Math.floor(it)) it.toLong().toString() else it.toString().replace('.', ',') }) }
            Column(horizontalAlignment = Alignment.End) {
                Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.width(110.dp)) { Inp(b, { b = it }, Modifier.padding(top = 0.dp), kb = KeyboardType.Decimal) }; Text(" M", fontWeight = FontWeight.Bold, color = C.fg) }
                if (adm) Btn("Guardar", sm = true, modifier = Modifier.padding(top = 6.dp)) {
                    val bv = parseM(b); if (!(bv > 0)) { toast("Escribe un número mayor que 0, por ejemplo 250"); return@Btn }
                    S.rules["budget"] = jsNum(bv); toast("Presupuesto inicial: " + fmt(bv)); Cloud.rulesChanged(); render()
                }
            }
        }
    }
    H3("Reglas de juego")
    Panel {
        SetRow("Endeudamiento", "Cuánto puede gastar un mánager por encima de su saldo, como porcentaje del valor de su equipo. Con saldo negativo al empezar la jornada no se puntúa.") {
            MiniPick(listOf(0, 10, 20, 30, 50).map { it.toString() to (if (it != 0) "$it %" else "Sin deuda") }, numI(R["debt"]).toString(), adm) { setRule("debt", (it.toIntOrNull() ?: 0).toLong()) }
        }
        SetRow("Capitán", "Cada mánager elige un capitán de su once. Sus puntos cuentan doble.") { Sw(rb("cap")) { if (adm) setRule("cap", !rb("cap")) } }
        val cl = rb("clause")
        SetRow("Clausulazos", "Pagar la cláusula de un jugador de otro mánager para llevártelo sin esperar al mercado. Cada jugador fichado queda protegido " + num(rn("lockDays")) + " días y se puede blindar 48 horas.", last = !cl) { Sw(cl) { if (adm) setRule("clause", !cl) } }
        if (cl) {
            val lim = listOf("0" to "Sin límite") + (1..5).map { it.toString() to "$it por semana" }
            SetRow("Clausulazos que puede hacer cada mánager", "De lunes a domingo. «Sin límite» deja hacer todos los que quiera.") { MiniPick(lim, numKey(R["clauseGiven"]), adm) { numRule("clauseGiven", it) } }
            SetRow("Clausulazos que puede recibir cada mánager", "Máximo que le pueden hacer a un mismo mánager en una semana.") { MiniPick(lim, numKey(R["clauseTaken"]), adm) { numRule("clauseTaken", it) } }
            SetRow("Cerrar antes de la jornada", "Desde 24 horas antes del primer partido de la jornada hasta que empieza ese partido no se puede clausurar, para no romper la jornada a nadie.") { Sw(R["clauseLock"] != false) { if (adm) setRule("clauseLock", !(R["clauseLock"] != false)) } }
            SetRow("Cláusula doble", "Al subir la cláusula de un jugador, sube el doble de lo que pagas: pagas 1.000.000 € y la cláusula sube 2.000.000 €.", last = true) { Sw(R["clauseDouble"] == true) { if (adm) setRule("clauseDouble", R["clauseDouble"] != true) } }
        }
    }
    CopaAdmin()
    H3("Origen de los puntos")
    val notes = mapOf("helios" to "Desde la jornada 16, las mismas reglas que LaLiga Fantasy con las estadísticas detalladas de cada partido. Las jornadas anteriores conservan los puntos que se dieron con la fórmula anterior.",
        "sofascore" to "Usa la nota de Sofascore convertida a puntos. Depende de una API no oficial y puede fallar.", "manual" to "El administrador introduce los puntos de cada jugador tras la jornada.")
    Panel(pad = true) {
        val src = R["src"]?.toString() ?: "helios"
        if (adm) Pick(listOf("helios" to "Fórmula Helios", "sofascore" to "Sofascore (no oficial)", "manual" to "Introducción manual"), src) { setRule("src", it) }
        else Text(mapOf("helios" to "Fórmula Helios", "sofascore" to "Sofascore (no oficial)", "manual" to "Introducción manual")[src] ?: src, color = C.fg, fontWeight = FontWeight.SemiBold)
        Small(notes[src] ?: "", modifier = Modifier.padding(top = 10.dp))
    }
    H3("Puntuación (desde la jornada 16)")
    Panel {
        for ((k, v) in listOf("Minutos jugados: menos de 60 / 60 o más" to "+1 / +2", "Gol de portero o defensa" to "+6", "Gol de centrocampista" to "+5", "Gol de delantero" to "+4",
            "Asistencia de gol" to "+3", "Asistencia sin gol (ocasión clara)" to "+1", "Portería a cero (60 min): POR / DEF / MED / DEL" to "+4 / +3 / +2 / +1", "Penalti parado / provocado" to "+5 / +2",
            "Penalti fallado / cometido" to "−2 / −2", "Goles en contra, cada 2: POR y DEF / MED y DEL" to "−2 / −1", "Amarilla / segunda amarilla / roja" to "−1 / −1 / −3", "Gol en propia puerta" to "−2",
            "Paradas del portero, cada 2" to "+1", "Tiros a puerta, regates y balones al área, cada 2" to "+1", "Balones recuperados, cada 5" to "+1", "Despejes, cada 3" to "+1",
            "Posesiones perdidas: cada 8 (POR y DEF), 10 (MED), 12 (DEL)" to "−1", "Nota del partido" to "0 a 4")) Kv(k, v)
    }
    H3("Cómo se mueven los precios")
    Panel(pad = true) {
        Small("Cada vez que un jugador de LaLiga se compra por encima de su valor, una parte de esa diferencia (10 %) se suma a su valor. Si nadie puja, baja un 3 %.", color = C.fg)
        Small("Máximo diario: +15 % o +0,25 M, lo que sea mayor. Mínimo: 0,16 M. Los traspasos entre mánagers no cambian el valor.", color = C.fg, modifier = Modifier.padding(top = 8.dp))
        Small("Según los puntos. Al terminar cada jornada, el valor de quien ha jugado cambia así: 19 puntos o más, +10 %; de 12 a 18, +6 %; de 8 a 11, +3 %; de 3 a 7, sin cambio; de −2 a 2, −3 %; −3 o menos, −6 % (tramos desde la jornada 16, con la puntuación de Fantasy). Quien no juega no cambia.", color = C.fg, modifier = Modifier.padding(top = 8.dp))
    }
}

// ---------- operaciones del administrador ----------
class AdmJob(val uid: String, val fn: (MutableMap<String, Any?>) -> Unit)
class AdmNews(val to: String?, val x: String, val a: Long? = null)
private class AdmFail(m: String) : Exception(m)

@Suppress("UNCHECKED_CAST")
private fun sqOf(x: MutableMap<String, Any?>): MutableList<Any?> = (x["squad"] as? MutableList<Any?>) ?: ArrayList<Any?>().also { x["squad"] = it }
private fun has(x: MutableMap<String, Any?>, a: Any?): Boolean = sqOf(x).any { it.toString() == a.toString() }
@Suppress("UNCHECKED_CAST")
fun dRm(x: MutableMap<String, Any?>, a: Long) {
    val s = a.toString()
    x["squad"] = sqOf(x).filter { it.toString() != s }.toMutableList()
    val L = (x["lineup"] as? MutableMap<String, Any?>) ?: LinkedHashMap()
    for (q in L.keys.toList()) L[q] = listOf0(L[q]).map { if (it != null && it.toString() == s) null else it }.toMutableList()
    x["lineup"] = L
    (x["role"] as? MutableMap<String, Any?>)?.remove(s); (x["selling"] as? MutableMap<String, Any?>)?.remove(s); (x["pm"] as? MutableMap<String, Any?>)?.remove(s)
    if (x["cap"] != null && x["cap"].toString() == s) x["cap"] = null
    if (x["coach"] != null && x["coach"].toString() == s) x["coach"] = sqOf(x).firstOrNull { (numL(it) ?: 0L) < 0 }
    (x["ln"] as? MutableMap<String, Any?>)?.remove(s)
    x["saved"] = false
}
fun dAdd(x: MutableMap<String, Any?>, a: Long) { x["squad"] = (sqOf(x) + a).toMutableList(); if (a < 0 && x["coach"] == null) x["coach"] = a; x["saved"] = false }
/** Jugador elegido en el draft: entra protegido como el equipo inicial. */
fun dAddD(x: MutableMap<String, Any?>, a: Long) { dAdd(x, a); val pm = LinkedHashMap(mapOf0(x["pm"])); pm[a.toString()] = LinkedHashMap(mapOf0(pm[a.toString()])).apply { put("l", now() + lockMsR()) }; x["pm"] = pm }
private fun dFin(x: MutableMap<String, Any?>): Map<String, Any?> {
    val sq = sqOf(x); x["pl"] = sq.size.toLong()
    var v = 0.0; for (a in sq) { val i = fromA(numL(a)); if (i != null && i < VAL.size) v += VAL[i] }; x["val"] = jsNum(r2(v))
    val u = LinkedHashMap<String, Any?>()
    for (k in listOf("cash", "squad", "lineup", "role", "selling", "pm", "cap", "coach", "saved", "pl", "val", "dr", "ln", "lo")) u[k] = x[k]
    for (k in listOf("ln", "lo", "lineup", "role", "selling", "pm")) if (u[k] == null) u[k] = LinkedHashMap<String, Any?>()
    u["rev"] = (numL(x["rev"]) ?: 0L) + 1
    return u
}
/** admRun de la web: lee los documentos de los mánagers, aplica los cambios y lo guarda todo junto. */
@Suppress("UNCHECKED_CAST")
fun admRun(jobs: List<AdmJob>, ok: String = "Hecho", news: List<AdmNews> = emptyList(), undoId: String? = null, then: (Boolean) -> Unit = {}) {
    val lid = S.lg.id; val u = S.user
    if (!REAL || !S.lg.admin || lid == null || u == null) { toast("Solo el administrador puede hacer esto"); return }
    val lref = Cloud.lg(lid); val col = lref.collection("members"); val nc = lref.collection("news")
    Cloud.scope.launch {
        try {
            val ds = jobs.map { col.document(it.uid).get().await() }
            val b = Cloud.db.batch()
            ds.forEachIndexed { i, d ->
                if (!d.exists()) throw AdmFail("Ese mánager ya no está en la liga")
                val x = deepMut(norm(d.data)) as MutableMap<String, Any?>
                if (x["squad"] == null) x["squad"] = ArrayList<Any?>()
                jobs[i].fn(x); b.update(col.document(jobs[i].uid), dFin(x))
            }
            for (n in news) b.set(nc.document(), linkedMapOf("ts" to now(), "k" to "admin", "to" to n.to, "by" to u.uid, "a" to n.a, "x" to n.x.take(190)))
            if (undoId != null) b.update(nc.document(undoId), "undone", true)
            b.commit().await()
            toast(ok); render(); then(true)
        } catch (e: Exception) { toast(if (e is AdmFail) e.message ?: "" else fbErr(e)); render(); then(false) }
    }
}

fun admMgrs(): List<Pair<String, String>> { val u = S.user ?: return emptyList(); return listOf(u.uid to u.name + " (tú)") + S.rv.map { it.uid to it.n } }
fun admSel(): String { val l = admMgrs(); val s = S.admMgr; return if (l.any { it.first == s }) s!! else l.firstOrNull()?.first ?: "" }

private fun undoTr(t: TrIt) {
    val a = t.a ?: return; val tr = t.tr; val i = pidOf(a); val pn = if (i != null) P[i].n else "el jugador"
    val to = tr["t"]?.toString(); val fr = tr["f"]?.toString()
    val bn = if (to != null) admName(to) else "la liga"; val sn_ = if (fr != null) admName(fr) else "el mercado"; val p = numD(tr["p"])
    val sw = tr["k"] == "swap" && tr["g"] != null; val g = numL(tr["g"])
    Ui.confirm("¿Deshacer el " + (if (tr["k"] == "swap") "intercambio" else "fichaje") + " de " + pn + "?\n" + sn_ + " recupera al jugador y " + bn + " recupera " + fmt(p) + ". El saldo puede quedar en negativo.") {
        if (to == null && ownedApi()[a] == true) { toast("Ese jugador ya pertenece a otro mánager"); return@confirm }
        val jobs = ArrayList<AdmJob>()
        if (to != null) jobs.add(AdmJob(to) { x ->
            if (!has(x, a)) throw AdmFail("$pn ya no está con $bn")
            if (sw && has(x, g)) throw AdmFail("El otro jugador del intercambio ya está en la plantilla de $bn")
            dRm(x, a); if (sw && g != null) dAdd(x, g); x["cash"] = jsNum(r2(numD(x["cash"]) + p))
        })
        if (fr != null) jobs.add(AdmJob(fr) { x ->
            if (has(x, a)) throw AdmFail("$pn ya está en la plantilla de $sn_")
            if (sw && !has(x, g)) throw AdmFail("El otro jugador del intercambio ya no está con $sn_")
            if (!sw && sqOf(x).size >= 26) throw AdmFail("La plantilla de $sn_ está completa (26)")
            dAdd(x, a); if (sw && g != null) dRm(x, g); x["cash"] = jsNum(r2(numD(x["cash"]) - p))
        })
        val news = arrayListOf(AdmNews(null, "El administrador ha deshecho el fichaje de $pn ($sn_ → $bn).", a))
        if (to != null) news.add(AdmNews(to, "El administrador ha deshecho tu fichaje de $pn: recuperas " + fmt(p) + ".", a))
        if (fr != null) news.add(AdmNews(fr, "El administrador ha deshecho la venta de $pn: el jugador vuelve a tu plantilla y devuelves " + fmt(p) + ".", a))
        admRun(jobs, "Fichaje deshecho", news, t.id)
    }
}
private fun admCash(raw0: String, set: Boolean) {
    val uid = admSel(); val raw = raw0.trim(); val neg = raw.startsWith("-"); var v = parseE(raw.removePrefix("-"))
    if (raw.isEmpty() || v.isNaN()) { toast("Escribe un importe válido, por ejemplo 25 o -3,5"); return }
    if (neg) v = -v
    val nm = admName(uid)
    val go = {
        admRun(listOf(AdmJob(uid) { x -> x["cash"] = jsNum(if (set) r2(v) else r2(numD(x["cash"]) + v)) }), "Saldo actualizado",
            listOf(AdmNews(null, "El administrador ha ajustado el saldo de $nm."), AdmNews(uid, "El administrador ha ajustado tu saldo" + (if (set) ": ahora es " + fmt(v) else ": " + (if (v >= 0) "+" else "") + fmt(v)) + ".")))
    }
    if (set) Ui.confirm("¿Fijar el saldo de $nm en " + fmt(v) + "?") { go() } else go()
}
private fun admAdd(a: Long) {
    val uid = admSel(); val i = pidOf(a) ?: return
    if (ownedApi()[a] == true) { toast("Ese jugador ya es de otro mánager"); return }
    if (admSquad(uid).size >= 26) { toast("Esa plantilla ya está completa (26)"); return }
    val nm = admName(uid); val pn = P[i].n
    admRun(listOf(AdmJob(uid) { x ->
        if (has(x, a)) throw AdmFail("Ya está en la plantilla")
        if (sqOf(x).size >= 26) throw AdmFail("La plantilla está completa (26)")
        dAdd(x, a)
    }), "$pn añadido", listOf(AdmNews(null, "El administrador ha añadido a $pn a la plantilla de $nm.", a), AdmNews(uid, "El administrador te ha añadido a $pn.", a)))
}
private fun admRm(a: Long) {
    val uid = admSel(); val i = pidOf(a); val pn = if (i != null) P[i].n else "el jugador"; val nm = admName(uid)
    Ui.confirm("¿Quitar a $pn de la plantilla de $nm? No recibe dinero a cambio.") {
        admRun(listOf(AdmJob(uid) { x -> dRm(x, a) }), "$pn quitado", listOf(AdmNews(null, "El administrador ha quitado a $pn de la plantilla de $nm.", a), AdmNews(uid, "El administrador te ha quitado a $pn.", a)))
    }
}
private fun admKick() {
    val uid = admSel(); val me = S.user?.uid ?: return; val lid = S.lg.id ?: return
    if (uid == me) { toast("No puedes expulsarte a ti mismo"); return }
    val nm = admName(uid)
    Ui.confirm("¿Expulsar a $nm de la liga? Su plantilla queda libre y no se puede deshacer.") {
        val lref = Cloud.lg(lid)
        Cloud.scope.launch {
            try {
                val d = lref.get().await()
                val l = listOf0(d.data?.get("memberUids")).filter { it != uid }
                lref.update("memberUids", l).await()
                val b = Cloud.db.batch()
                b.delete(lref.collection("members").document(uid)); b.delete(lref.collection("bids").document(uid)); b.delete(lref.collection("bidpub").document(uid))
                b.set(lref.collection("news").document(), linkedMapOf("ts" to now(), "k" to "admin", "to" to null, "by" to me, "a" to null, "x" to "El administrador ha expulsado a $nm de la liga."))
                b.commit().await()
                S.admMgr = me; toast("$nm ha sido expulsado"); render()
            } catch (e: Exception) { toast(fbErr(e)) }
        }
    }
}

// ---------- draft (administrador) ----------
private fun draftRandom(uid: String?, taken: Map<Long, Boolean>): Long? {
    val c = draftCounts(uid); val ok = P.filter { taken[it.a] != true && !it.x && (c[it.p] ?: 0) < (DSLOT[it.p] ?: 0) }
    return if (ok.isEmpty()) null else ok.random().a
}
private fun draftStart() {
    if (!S.lg.admin) return; val lid = S.lg.id ?: return
    Ui.confirm("¿Iniciar el draft?\nSe vacían las plantillas de todos los mánagers y se eligen jugadores por turnos (16 cada uno). No se puede deshacer.") {
        val uids = admMgrs().map { it.first }; val order = uids.shuffled()
        val jobs = uids.map { u -> AdmJob(u) { x ->
            val L = LinkedHashMap<String, Any?>()
            val old = mapOf0(x["lineup"]).ifEmpty { mapOf("POR" to listOf(null), "DEF" to listOf(null, null, null, null), "MED" to listOf(null, null, null), "DEL" to listOf(null, null, null)) }
            for ((q, arr) in old) L[q] = listOf0(arr).map { null }.toMutableList()
            x["squad"] = ArrayList<Any?>(); x["lineup"] = L; x["role"] = LinkedHashMap<String, Any?>(); x["selling"] = LinkedHashMap<String, Any?>(); x["pm"] = LinkedHashMap<String, Any?>()
            x["cap"] = null; x["coach"] = null; x["dr"] = true; x["saved"] = false
        } }
        val dref = Cloud.lg(lid).collection("market").document("draft")
        admRun(jobs, "Draft iniciado", listOf(AdmNews(null, "El administrador ha iniciado el draft: elegid jugadores por turnos."))) { okk ->
            if (!okk) return@admRun
            Cloud.scope.launch {
                try {
                    try { dref.delete().await() } catch (e: Exception) {}
                    dref.set(linkedMapOf("status" to "running", "order" to order, "pick" to 0L, "picks" to emptyList<Any>(), "per" to DTOTAL.toLong(), "startedAt" to now())).await()
                    S.admOpen = false; S.tab = "market"; S.mtab = "draft"; render()
                } catch (e: Exception) { toast(fbErr(e)) }
            }
        }
    }
}
private fun draftSkip() {
    val D = S.draft; val lid = S.lg.id ?: return
    if (!S.lg.admin || D == null || D["status"] != "running") return
    val uid = draftTurn(D) ?: return; val a = draftRandom(uid, draftTaken()); val i = a?.let { pidOf(it) }
    if (a == null || i == null) { toast("No hay jugadores disponibles"); return }
    val np = numI(D["pick"]) + 1; val done = np >= draftTotal(D); val nm = admName(uid)
    val picks = listOf0(D["picks"]) + listOf(linkedMapOf<String, Any?>("u" to uid, "a" to a, "t" to now(), "auto" to true))
    Cloud.lg(lid).collection("market").document("draft").update(mapOf("pick" to np.toLong(), "picks" to picks, "status" to if (done) "done" else "running"))
        .addOnSuccessListener {
            admRun(listOf(AdmJob(uid) { x -> dAddD(x, a); if (sqOf(x).size >= DTOTAL) x["dr"] = false }), "Turno saltado: $nm recibe a " + P[i].n,
                listOf(AdmNews(null, "El administrador elige al azar para $nm: " + P[i].n + ".", a)))
        }.addOnFailureListener { e -> toast(fbErr(e)) }
}
private fun draftFill() {
    val D = S.draft; val lid = S.lg.id ?: return
    if (!S.lg.admin || D == null || D["status"] != "running") return
    Ui.confirm("¿Completar el draft al azar? Se rellenan las plantillas que falten y el draft termina.") {
        val taken = draftTaken(); val jobs = ArrayList<AdmJob>(); val picks = ArrayList<Any?>(listOf0(D["picks"]))
        for (u in draftOrder(D)) {
            val c = draftCounts(u); val add = ArrayList<Long>()
            for (q in listOf("POR", "DEF", "MED", "DEL", "ENT")) for (k in (c[q] ?: 0) until (DSLOT[q] ?: 0)) {
                val cand = P.filter { taken[it.a] != true && !it.x && it.p == q }; if (cand.isEmpty()) continue
                val p = cand.random(); taken[p.a] = true; add.add(p.a); picks.add(linkedMapOf("u" to u, "a" to p.a, "t" to now(), "auto" to true))
            }
            jobs.add(AdmJob(u) { x -> for (a in add) if (!has(x, a)) dAddD(x, a); x["dr"] = false })
        }
        val dref = Cloud.lg(lid).collection("market").document("draft")
        val keep = linkedMapOf<String, Any?>("order" to draftOrder(D), "per" to DTOTAL.toLong(), "startedAt" to (numL(D["startedAt"]) ?: now()))
        admRun(jobs, "Draft completado", listOf(AdmNews(null, "El administrador ha completado el draft al azar. ¡A jugar!"))) { okk ->
            if (!okk) return@admRun
            Cloud.scope.launch {
                try { dref.delete().await(); dref.set(linkedMapOf<String, Any?>("status" to "done", "pick" to picks.size.toLong(), "picks" to picks).apply { putAll(keep) }).await(); render() }
                catch (e: Exception) { toast(fbErr(e)) }
            }
        }
    }
}

// ---------- reiniciar la liga ----------
private fun champPrize(k: String): Double { val c = mapOf0(S.rules[k]); return withCmp(k) { copaPrize(c) } }
private fun admReset() {
    val lid = S.lg.id ?: return; val me = S.user ?: return
    val R = S.rules; val budget = numD(R["budget"])
    val cc = mapOf0(mapOf0(R["copa"])["champ"]); val lc = mapOf0(mapOf0(R["cl"])["champ"])
    val msg = "¿Reiniciar la liga «" + S.lg.name + "»?\nTodos empiezan de cero con plantilla nueva y " + fmt(budget) +
        (if (cc.isNotEmpty() && !truthy(cc["claimed"])) " (el campeón de Copa, " + fmt(budget + champPrize("copa")) + ")" else "") +
        (if (lc.isNotEmpty() && !truthy(lc["claimed"])) " (el campeón de Champions, " + fmt(budget + champPrize("cl")) + " más lo que le toque)" else "") +
        ". Se borran mercado, pujas, ofertas e historial. No se puede deshacer."
    Ui.confirm(msg) {
        val lref = Cloud.lg(lid); val col = lref.collection("members")
        Cloud.mktInit = true
        Cloud.scope.launch {
            val used = ArrayList<Long>()
            try {
                val mem = col.get().await()
                val subs = listOf("deals", "news", "rounds").map { c -> try { lref.collection(c).get().await().documents } catch (e: Exception) { emptyList() } }
                val ops = ArrayList<(WriteBatch) -> Unit>()
                for (m in mem.documents) {
                    val old = m.data ?: emptyMap()
                    Cloud.SEED_EX = used.toList()
                    var pz = if (cc.isNotEmpty() && cc["uid"] == m.id && !truthy(cc["claimed"])) champPrize("copa") else 0.0
                    if (lc.isNotEmpty() && lc["uid"] == m.id && !truthy(lc["claimed"])) pz += champPrize("cl")
                    val np = LinkedHashMap(Cloud.genMember(budget + pz, false))
                    np["uid"] = m.id; np["name"] = (old["name"] as? String)?.ifEmpty { null } ?: "Mánager"; np["ph"] = old["ph"] ?: ""; np["rev"] = (numL(old["rev"]) ?: 0L) + 1
                    // conserva lo personal del mánager (la web copiaba aquí los datos del administrador)
                    np["fav"] = old["fav"] ?: ""; np["pf"] = old["pf"] ?: emptyList<Any>(); np["pfT"] = old["pfT"] ?: 0L
                    listOf0(np["squad"]).forEach { a -> numL(a)?.let { used.add(it) } }
                    ops.add { b -> b.set(col.document(m.id), np) }
                    ops.add { b -> b.delete(lref.collection("bids").document(m.id)) }; ops.add { b -> b.delete(lref.collection("bidpub").document(m.id)) }
                }
                Cloud.SEED_EX = emptyList()
                for (docs in subs) for (d in docs) ops.add { b -> b.delete(d.reference) }
                ops.add { b -> b.delete(lref.collection("market").document("state")) }
                ops.add { b -> b.delete(lref.collection("market").document("draft")) }
                ops.add { b -> b.set(lref.collection("news").document(), linkedMapOf("ts" to now(), "k" to "admin", "to" to null, "by" to me.uid, "a" to null, "x" to "El administrador ha reiniciado la liga: plantillas nuevas y " + fmt(budget) + " para todos.")) }
                for (ch in ops.chunked(400)) { val b = Cloud.db.batch(); ch.forEach { it(b) }; b.commit().await() }
                val ow = HashMap<Long, Boolean>(); used.forEach { ow[it] = true }; Cloud.initMarketState(ow)
                fun claimed(k: String, c: Map<String, Any?>) { S.rules[k] = if (c.isNotEmpty()) linkedMapOf("on" to false, "champ" to linkedMapOf("uid" to c["uid"], "name" to c["name"], "season" to c["season"], "prize" to c["prize"], "claimed" to true)) else null }
                claimed("copa", cc); claimed("cl", lc)
                if (S.rules["start"] == "draft") S.rules["start"] = "random"
                Cloud.rulesChanged()
                S.bids = LinkedHashMap(); S.bidsRaw = null; S.admOpen = false; toast("Liga reiniciada"); render()
            } catch (e: Exception) { Cloud.SEED_EX = emptyList(); Cloud.mktInit = false; toast(fbErr(e)) }
        }
    }
}

// ---------- vista del administrador ----------
@Composable
private fun ViewAdm() { UiState.ver;
    val sel = admSel(); val mg = admMgrs()
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Btn("‹ Ajustes", sm = true) { S.admOpen = false; render() }
        Column(Modifier.weight(1f)) { H2("Administrador", size = 26.sp); Small(S.lg.name + " · los cambios se aplican al instante y avisan a los mánagers.") }
    }
    H3("Deshacer fichajes")
    val trs = S.trs.sortedByDescending { it.ts }.take(15)
    Panel {
        if (trs.isEmpty()) Small("No hay traspasos recientes que se puedan deshacer. Solo aparecen los hechos desde esta actualización.", modifier = Modifier.padding(vertical = 14.dp))
        trs.forEachIndexed { k, t ->
            val i = pidOf(t.a); var nm = if (i != null) P[i].n else "Jugador"
            if (t.tr["k"] == "swap") { val gj = pidOf(t.tr["g"]); nm = "⇄ " + nm + " / " + (if (gj != null) P[gj].n else "jugador") }
            val f = t.tr["f"]?.let { admName(it.toString()) } ?: "Mercado (liga)"; val to = t.tr["t"]?.let { admName(it.toString()) } ?: "la liga"
            SetRow(nm, "$f → $to · " + fmt(numD(t.tr["p"])) + " · " + fmtT(t.ts), last = k == trs.size - 1) { Btn("Deshacer", sm = true) { undoTr(t) } }
        }
    }
    H3("Mánager seleccionado")
    Panel(pad = true) {
        Pick(mg, sel) { S.admMgr = it; render() }
        Small("Las secciones de saldo, plantilla y expulsar usan este mánager.", modifier = Modifier.padding(top = 10.dp))
    }
    H3("Saldo")
    Panel(pad = true) {
        var amt by remember { mutableStateOf("") }
        Small("Escribe un importe en millones. «Fijar» deja ese saldo; «Sumar» lo añade (con signo menos, lo resta).", modifier = Modifier.padding(bottom = 8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { Inp(amt, { amt = it }, Modifier.padding(top = 0.dp), ph = "Ej. 25.000.000 o -3.500.000") }; Text(" €", fontWeight = FontWeight.Bold, color = C.fg) }
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Btn("Fijar saldo", sm = true) { admCash(amt, true) }
            Btn("Sumar", sm = true) { admCash(amt, false) }
        }
    }
    H3("Plantilla de " + admName(sel))
    val ord = listOf("POR", "DEF", "MED", "DEL", "ENT")
    val sq = admSquad(sel).sortedWith(compareBy { a -> pidOf(a)?.let { ord.indexOf(P[it].p) } ?: 0 })
    Panel {
        if (sq.isEmpty()) Small("Sin jugadores.", modifier = Modifier.padding(vertical = 14.dp))
        sq.forEachIndexed { k, a ->
            val i = pidOf(a) ?: return@forEachIndexed
            SetRow(P[i].n, (TEAMN[P[i].t] ?: P[i].t) + " · " + lab(P[i].p), last = k == sq.size - 1) { Btn("Quitar", "danger", sm = true) { admRm(a) } }
        }
    }
    Panel(Modifier.padding(top = 12.dp), pad = true) {
        var q by remember { mutableStateOf(S.admQ) }
        Text("Añadir un jugador libre", fontWeight = FontWeight.Bold, color = C.fg)
        Inp(q, { q = it; S.admQ = it }, Modifier.padding(top = 2.dp), ph = "Buscar jugador o equipo")
        val qq = sn(q.trim())
        if (qq.length < 2) Small("Escribe al menos 2 letras del nombre del jugador o del equipo.", modifier = Modifier.padding(top = 10.dp, start = 2.dp))
        else {
            val own = ownedApi(); val res = P.filter { own[it.a] != true && !it.x && (sn(it.n).contains(qq) || sn(TEAMN[it.t] ?: "").contains(qq)) }.take(12)
            if (res.isEmpty()) Small("No hay jugadores libres con ese nombre.", modifier = Modifier.padding(top = 10.dp, start = 2.dp))
            res.forEachIndexed { k, p -> SetRow(p.n, (TEAMN[p.t] ?: p.t) + " · " + lab(p.p) + " · " + fmt(VAL[p.id]), last = k == res.size - 1) { Btn("Añadir", sm = true) { admAdd(p.a) } } }
        }
    }
    H3("Expulsar a " + admName(sel))
    Panel(pad = true) {
        Small("Sale de la liga y su plantilla queda libre. No se puede deshacer.", modifier = Modifier.padding(bottom = 10.dp))
        Btn("Expulsar de la liga", "danger", sm = true, enabled = sel != S.user?.uid) { admKick() }
    }
    H3("Draft")
    Panel(pad = true) {
        val D = S.draft; val run = D != null && D["status"] == "running"
        Small(if (run) "Draft en curso: pick " + minOf(numI(D!!["pick"]) + 1, draftTotal(D)) + " de " + draftTotal(D) + " · turno de " + admName(draftTurn(D)) + "." else if (D != null) "El draft ha terminado." else "Reparte los jugadores por turnos en vez de al azar.", modifier = Modifier.padding(bottom = 10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            if (run) { Btn("Saltar turno (al azar)", sm = true) { draftSkip() }; Btn("Completar al azar", sm = true) { draftFill() } }
            else Btn(if (D != null) "Nuevo draft" else "Iniciar draft", sm = true) { draftStart() }
        }
    }
    H3("Reiniciar la liga")
    Panel(pad = true) {
        Small("Todos los mánagers vuelven a empezar: plantilla nueva, presupuesto inicial (" + fmt(rn("budget")) + ") y puntos a cero. Se borran el mercado, las pujas, las ofertas y el historial. No se puede deshacer.", modifier = Modifier.padding(bottom = 10.dp))
        Btn("Reiniciar la liga", "danger", sm = true) { admReset() }
    }
}
