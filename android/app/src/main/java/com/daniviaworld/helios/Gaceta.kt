package com.daniviaworld.helios

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Picture
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.drawscope.draw
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.Canvas as GCanvas
import androidx.compose.ui.layout.ContentScale
import androidx.compose.foundation.Image
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import kotlinx.coroutines.delay
import java.io.File
import java.io.FileOutputStream
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

/* La Gaceta Helios: portada de cada jornada cerrada (newsHtml / newsOpen / newsShare de la web). */

private val Ink = Color(0xFF0F1E3D)
private val Paper = Color(0xFFE9E7DD)
private val NpRed = Color(0xFFD6283F)
private val NpGold = Color(0xFFC9971C)
private val Ink2 = Color(0xFF35415F)
private val Serif = FontFamily.Serif
private val Playfair = FontFamily(Font(R.font.serif_700, FontWeight.Bold), Font(R.font.serif_900, FontWeight.Black), Font(R.font.serif_700_italic, FontWeight.Bold, FontStyle.Italic))

fun newsPick(a: List<String>, seed: Int): String = a[Math.abs(seed) % a.size]

/** Contenido de la portada ya calculado (equivale al HTML que monta newsHtml). */
private class NpCup(val title: String, val cl: Boolean, val parts: List<Pair<String, List<Tie>>>, val notes: List<String>)
private class NpData(
    val r: Int, val head: String, val deck: String, val w: NP, val story: List<androidx.compose.ui.text.AnnotatedString>,
    val box2: Pair<String, String>?, val boxT: Pair<String, String>?, val box3: Pair<String, String>?,
    val star: Triple<Pl, String, Unit>?, val cups: List<NpCup>,
    val full: List<NP>, val posOf: (NP) -> Int, val gen: List<Triple<String, Int, Boolean>>, val mm: NP?
)

private fun npCup(k: String, r: Int, nm: String): NpCup? = withCmp(k) {
    val cb = copaBracket() ?: return@withCmp null
    val done = roundsDone(); val done0 = { q: Int -> done.contains(q) }
    val cR = cb.rounds.firstOrNull { x -> x.rs.contains(r) && (x.state == "done" || (x.state == "live" && x.rs[0] == r && done0(r))) }
    val parts = ArrayList<Pair<String, List<Tie>>>(); val notes = ArrayList<String>()
    var title = ""
    val gD = ArrayList<Pair<Group, GDay>>()
    cb.groups?.groups?.forEach { g -> g.days.forEach { d -> if (d.r == r && d.ties.isNotEmpty() && done0(r)) gD.add(Pair(g, d)) } }
    if (gD.isNotEmpty()) {
        title = "$nm: fase de grupos"
        for ((g, d) in gD) {
            parts.add(Pair("Grupo " + g.name, d.ties))
            notes.add(g.rows.mapIndexed { i, r2 -> "${i + 1}º " + copaName(r2.u) + " (" + r2.pts + ")" }.joinToString(" · "))
        }
    }
    if (cR != null) {
        val t2 = nm + ": " + cR.stage + (if (cR.rs.size > 1) (if (cR.rs[0] == r) " (ida)" else " (vuelta)") else "")
        if (title.isEmpty()) title = t2 else parts.add(Pair("@" + t2, emptyList()))
        parts.add(Pair("", cR.ties)); notes.add(if (cb.champ != null && cR.n == 2 && cR.state == "done") copaName(cb.champ) + " se proclama campeón de " + (if (k == "cl") "la Champions" else "la Copa") + "." else "")
    }
    if (parts.isEmpty()) null else NpCup(title, k == "cl", parts, notes)
}

fun newsReady(r: Int): Boolean = newsData(r) != null
private fun newsData(r: Int): NpData? {
    val L = newsPts(r); if (L.size < 2) return null
    val u = S.user ?: return null
    val seed = r * 7 + hue(S.lg.name.ifEmpty { "liga" })
    fun pt(n: Int) = n.toString() + if (n == 1) " punto" else " puntos"
    fun P2(a: List<String>, k: Int) = newsPick(a, seed + k)
    val w = L[0]; val ties = L.filter { it.pts == w.pts }; val sec = L.getOrNull(ties.size)
    val margin = if (sec != null) w.pts - sec.pts else 0
    val inL = L.map { it.uid }.toSet()
    val allM = listOf(Pair(u.uid, u.name.ifEmpty { "Tú" })) + S.rv.map { Pair(it.uid, it.n) }
    val zero = allM.filter { !inL.contains(it.first) }.map { m -> val rv = S.rv.firstOrNull { it.uid == m.first }; NP(m.first, m.second, if (m.first == u.uid) S.ph else rv?.ph ?: "", m.first == u.uid, 0, emptyList()) }
    val full = L + zero
    val minP = full.minOf { it.pts }; val worst = full.filter { it.pts == minP }
    val gen = ranking(true).sortedByDescending { it.tot }.map { Triple(if (it.me) u.name.ifEmpty { "Tú" } else it.n, it.tot, it.me) }
    val lead = gen[0]; val tail = gen[gen.size - 1]
    val head: String; val deck: String
    if (ties.size > 1) {
        val tn = if (ties.size == 2) ties[0].n + " y " + ties[1].n else ties[0].n + ", " + ties[1].n + " y " + (ties.size - 2) + " más"
        head = P2(listOf("Empate en lo más alto de la jornada $r: $tn firman " + pt(w.pts), "Jornada $r sin rey: $tn se reparten el trono con " + pt(w.pts), "Doble corona en la jornada $r: $tn empatan a " + w.pts), 0)
        deck = if (sec != null) P2(listOf("Nadie pudo con nadie. " + sec.n + " queda a " + pt(w.pts - sec.pts) + " de los líderes.", "Máxima igualdad arriba y " + sec.n + " al acecho, a " + pt(w.pts - sec.pts) + ".", "Tablas en la cima. Detrás, " + sec.n + " (" + sec.pts + " pts) lo intentó."), 1) else "La liga entera, a la par."
    } else {
        val s = sec!!
        var h = P2(listOf(w.n + " manda en la jornada " + r, "Jornada $r: " + w.n + " se corona con " + pt(w.pts), w.n + " arrasa en la jornada " + r, w.n + " se lleva la jornada " + r + " con " + w.pts + " puntos", "La jornada $r tiene dueño: " + w.n, "Golpe sobre la mesa de " + w.n + " en la jornada " + r, w.n + " lo clava en la jornada " + r + " y se lleva el titular"), 0)
        if (margin <= 2) h = P2(listOf("Final de foto en la jornada $r: " + w.n + " gana por " + pt(margin), "Por un suspiro: " + w.n + " se impone por " + pt(margin) + " en la jornada " + r, "Jornada $r al límite: " + w.n + " gana por " + pt(margin)), 0)
        head = h
        deck = if (margin >= 15) P2(listOf("Una jornada de superioridad: " + pt(margin) + " de ventaja sobre " + s.n + ".", "Paliza: " + s.n + " queda a " + pt(margin) + " del líder de la jornada.", "Dominio total, con " + pt(margin) + " sobre " + s.n + "."), 1)
        else if (margin <= 2) P2(listOf("Se decidió por los detalles. " + s.n + " se quedó a " + pt(margin) + " de la gloria.", s.n + " lo rozó: " + pt(margin) + " de diferencia.", "Todo se resolvió en los pequeños detalles; " + s.n + " vio el título muy cerca."), 1)
        else P2(listOf("Gran trabajo de este mánager, que deja a " + s.n + " a " + pt(margin) + ".", "Una jornada redonda que deja a " + s.n + " a " + pt(margin) + ".", "Planteamiento acertado y " + pt(margin) + " de renta sobre " + s.n + ".", "Sólido de principio a fin: " + pt(margin) + " por delante de " + s.n + "."), 1)
    }
    val star = newsStar(r); val owners = ArrayList<String>()
    if (star != null) { val sa = P[star.first].a; L.forEach { x -> if (x.sq.any { it == sa }) owners.add(x.n) } }
    val story = ArrayList<androidx.compose.ui.text.AnnotatedString>()
    story.add(buildAnnotatedString {
        append(w.n + P2(listOf(if (ties.size > 1) " y compañía firmaron " else " firmó ", if (ties.size > 1) " y compañía sumaron " else " sumó "), 2))
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(pt(w.pts)) }
        append(" en la jornada $r y " + (if (ties.size > 1) "comparten" else "encabeza") + " el reparto de la liga")
        if (worst.isNotEmpty() && minP < w.pts) append(", mientras " + (if (worst.size > 2) worst[0].n + " y " + (worst.size - 1) + " más" else worst.joinToString(" y ") { it.n }) + " " + (if (worst.size > 1) "cierran" else "cierra") + " la jornada con " + minP + ".")
        else append(".")
    })
    if (star != null && owners.contains(w.n)) story.add(buildAnnotatedString { append(P2(listOf("En su once estuvo ", "Entre sus aciertos, ", "Su plantilla contó con "), 3) + P[star.first].n + ", el mejor jugador de la jornada (" + star.second + " puntos).") })
    if (ties.size == 1) { val wm = medOf(w.uid); if (wm.g > 1) story.add(buildAnnotatedString { append(w.n + " suma ya "); withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("${wm.g} medallas de oro") }; append(" de jornada.") }) }
    if (w.me) story.add(buildAnnotatedString { withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("Ese mánager eres tú.") }; append(" " + P2(listOf("Enhorabuena.", "Disfruta del titular.", "Hoy la portada es tuya."), 4)) })
    val zeroNames = full.filter { it.pts == 0 }.map { it.n }
    if (zeroNames.isNotEmpty()) story.add(buildAnnotatedString { append("Sin puntos esta jornada: " + zeroNames.joinToString(", ") + ". " + P2(listOf("Les toca remontar.", "Hay margen para mejorar.", "Cuentan con el banquillo para la próxima.", "La próxima será la buena.", "Toca revisar el once con calma."), 5)) })
    val box2 = sec?.let { s -> Pair("Segundo: " + s.n, P2(listOf(
        "La táctica de " + s.n + " fue acertada, pero sus " + pt(s.pts) + " no bastaron para alzarse con la victoria.",
        s.n + " rozó la corona con " + pt(s.pts) + ". Para la próxima, más suerte.",
        "Buen planteamiento de " + s.n + " (" + s.pts + " pts), final sin premio.",
        s.n + " hizo los deberes (" + s.pts + " pts) pero se quedó a las puertas.",
        "Plata para " + s.n + ": " + pt(s.pts) + " y la sensación de que pudo ser más.",
        "Jornada sólida de " + s.n + " con " + pt(s.pts) + ". La victoria se le escapó."), 6)) }
    val thr = if (sec != null) L.firstOrNull { it.pts < sec.pts } else null
    val boxT = thr?.let { t -> Pair("Tercero: " + t.n, P2(listOf(
        "Bronce para " + t.n + " con " + pt(t.pts) + ". Cierra el podio de la jornada.",
        t.n + " se sube al podio con " + pt(t.pts) + ", a " + pt(w.pts - t.pts) + " del líder.",
        "Medalla de bronce de la jornada para " + t.n + " (" + t.pts + " pts).",
        t.n + " completa el podio con " + pt(t.pts) + ". Un buen paso adelante."), 9)) }
    var box3: Pair<String, String>? = null
    if (gen.size > 2) {
        val tl = gen.filter { it.second == tail.second }; val tn2 = tl.joinToString(", ") { it.first }; val d = lead.second - tail.second
        box3 = Pair("Farolillo rojo: $tn2", if (tl.size > 1) "Cierran la clasificación con " + pt(tail.second) + ", a " + pt(d) + " del líder. Aún hay tiempo de remontar." else P2(listOf(
            tail.first + " cierra la clasificación con " + pt(tail.second) + ", a " + pt(d) + " del líder. Aún hay tiempo de remontar.",
            "El farolillo rojo es para " + tail.first + " (" + tail.second + " pts). Toca revisar el once.",
            tail.first + " ve la liga desde el fondo: " + pt(tail.second) + ". El banquillo pide paso.",
            "Último en la tabla, " + tail.first + " (" + tail.second + " pts) sueña con la remontada.",
            "Cola de la clasificación para " + tail.first + ", a " + pt(d) + " del primero. Queda mucha liga."), 7))
    }
    val starT = star?.let { s -> Triple(P[s.first], P2(listOf("Jugador de la jornada con " + pt(s.second) + ".", "El mejor de LaLiga esta jornada: " + pt(s.second) + ".", "MVP de la jornada, con " + pt(s.second) + "."), 8) + " " + (if (owners.isNotEmpty()) "Lo tiene " + owners.joinToString(" y ") + "." else "Sin dueño en la liga: está libre en el mercado."), Unit) }
    val posOf = { x: NP -> full.count { it.pts > x.pts } + 1 }
    val cups = listOfNotNull(npCup("copa", r, "Copa"), npCup("cl", r, "Champions"))
    return NpData(r, head, deck, w, story, box2, boxT, box3, starT, cups, full, posOf, gen, full.firstOrNull { it.me })
}

/** newsOpen: abre la portada de la jornada r (o la última). */
fun newsOpen(auto: Boolean, r0: Int? = null) {
    val r = r0 ?: LAST; if (r == 0 || S.user == null || S.lg.id == null) return
    if (auto && (newsSeen() >= r || Ui.newsR != null || Ui.sheet != null)) return
    val ok = newsData(r) != null
    if (!ok) { if (!auto) toast("Todavía no hay datos suficientes para la portada."); return }
    if (auto) newsMark(r)
    Ui.newsR = r
}

@Composable
fun NewsHost() {
    val r = Ui.newsR ?: return
    UiState.ver
    val d = remember(r, UiState.ver) { try { newsData(r) } catch (e: Exception) { null } }
    if (d == null) { LaunchedEffect(r) { Ui.newsR = null }; return }
    var shot by remember(r) { mutableStateOf(false) }
    val picture = remember(r) { Picture() }
    var pw by remember { mutableStateOf(0) }; var ph by remember { mutableStateOf(0) }
    LaunchedEffect(shot) {
        if (!shot) return@LaunchedEffect
        delay(350)
        try { sharePic(picture, pw, ph, "gaceta-helios-J$r.png", "Compartir portada") } catch (e: Exception) { toast("No se pudo crear la imagen") }
        shot = false
    }
    Box(Modifier.fillMaxSize().background(Color(0xD6050914)).clickable(remember { MutableInteractionSource() }, null) {}
        .verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(start = 12.dp, end = 12.dp, top = 14.dp, bottom = 28.dp), contentAlignment = Alignment.TopCenter) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth().shadow(22.dp, RoundedCornerShape(3.dp)).clip(RoundedCornerShape(3.dp))
            .shot(shot, picture) { a, b -> pw = a; ph = b }
            .background(Paper).padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 18.dp)) {
            NpBody(d, shot) { shot = true }
        }
    }
}

@Composable
private fun NpText(t: String, size: Int = 14, w: FontWeight = FontWeight.Normal, col: Color = Ink, italic: Boolean = false, serif: Boolean = true, lh: Float = 1.45f, modifier: Modifier = Modifier, align: TextAlign? = null) =
    Text(t, color = col, fontSize = size.sp, lineHeight = (size * lh).sp, fontWeight = w, fontStyle = if (italic) FontStyle.Italic else FontStyle.Normal, fontFamily = if (!serif) Body else if (w == FontWeight.Black || (w == FontWeight.Bold && size >= 15)) Playfair else Serif, modifier = modifier, textAlign = align)

@Composable
private fun Rule(top: Int = 12, thick: Int = 1) { UiState.ver; Box(Modifier.padding(top = top.dp).fillMaxWidth().height(thick.dp).background(Ink)) }

@Composable
private fun ColumnScope.NpBody(d: NpData, shot: Boolean, onShare: () -> Unit) { UiState.ver;
    val r = d.r
    if (!shot) Box(Modifier.fillMaxWidth()) {
        Text("×", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.TopEnd).offset(x = 8.dp, y = (-8).dp).size(34.dp).clickable { Ui.newsR = null }.wrapContentSize())
    }
    NpText("La Gaceta Helios", 36, FontWeight.Black, lh = 1f, align = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 8.dp))
    Rule(0, 1); Box(Modifier.padding(top = 2.dp).fillMaxWidth().height(1.dp).background(Ink))
    Row(Modifier.fillMaxWidth().padding(vertical = 5.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        val d0 = ZonedDateTime.now(ZoneId.of("Europe/Madrid")).format(DateTimeFormatter.ofPattern("d 'de' MMMM 'de' yyyy", Locale("es", "ES")))
        for ((i, t) in listOf(S.lg.name.ifEmpty { "Liga" }, "Edición especial · Jornada $r", d0).withIndex())
            NpText(t, 11, FontWeight.SemiBold, serif = false, lh = 1.25f, modifier = Modifier.weight(1f + t.length / 10f), align = when (i) { 0 -> TextAlign.Start; 1 -> TextAlign.Center; else -> TextAlign.End })
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Ink))
    NpText(d.head, 31, FontWeight.Black, lh = 1.04f, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
    NpText(d.deck, 16, FontWeight.Bold, Ink2, italic = true, lh = 1.3f)
    Rule(14)
    Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.width(104.dp)) {
            val bmp = remember(d.w.ph) { dataUrlBitmap(d.w.ph) }
            val gray = ColorFilter.colorMatrix(ColorMatrix().apply { setToSaturation(0f) })
            Box(Modifier.size(104.dp, 124.dp).border(1.dp, Ink).background(hslColor(hue(d.w.n).toFloat(), 0f, 0.36f)), contentAlignment = Alignment.Center) {
                if (bmp != null) Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, colorFilter = gray)
                else Text((d.w.n.firstOrNull() ?: '?').toString(), color = Color.White, fontFamily = Display, fontWeight = FontWeight.Bold, fontSize = 46.sp)
            }
            NpText(d.w.n + ", protagonista de la jornada", 11, italic = true, col = Ink2, lh = 1.25f, modifier = Modifier.padding(top = 4.dp))
        }
        Column(Modifier.weight(1f)) {
            for (p in d.story) Text(p, color = Ink, fontSize = 13.5.sp, lineHeight = 19.5.sp, fontFamily = Serif, modifier = Modifier.padding(bottom = 8.dp))
        }
    }
    if (d.box2 != null || d.boxT != null) {
        Rule(14)
        Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            for (b in listOf(d.box2, d.boxT)) Column(Modifier.weight(1f)) {
                if (b != null) { NpText(b.first, 15, FontWeight.ExtraBold, lh = 1.1f, modifier = Modifier.padding(bottom = 5.dp)); NpText(b.second, 13, lh = 1.4f) }
            }
        }
    }
    d.box3?.let { b -> Rule(); NpText(b.first, 15, FontWeight.ExtraBold, lh = 1.1f, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)); NpText(b.second) }
    d.star?.let { (p, txt) ->
        Rule()
        Row(Modifier.height(IntrinsicSize.Min)) {
            Box(Modifier.width(4.dp).fillMaxHeight().background(NpGold))
            Row(Modifier.padding(start = 10.dp, top = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Crest(p.t, 34.dp)
                Column { NpText(p.n, 17, FontWeight.ExtraBold, lh = 1.1f); NpText(txt, 13, lh = 1.4f, modifier = Modifier.padding(top = 2.dp)) }
            }
        }
    }
    for (c in d.cups) {
        Rule()
        Row(Modifier.padding(top = 10.dp).height(IntrinsicSize.Min)) {
            if (c.cl) Box(Modifier.width(4.dp).fillMaxHeight().background(Color(0xFF2A52D0)))
            Column(Modifier.padding(start = if (c.cl) 8.dp else 0.dp)) {
                NpText(c.title, 15, FontWeight.ExtraBold, if (c.cl) Color(0xFF16358F) else Ink, lh = 1.1f, modifier = Modifier.padding(bottom = 6.dp))
                c.parts.forEachIndexed { i, (lab, ties) ->
                    if (lab.startsWith("@")) { NpText(lab.drop(1), 15, FontWeight.ExtraBold, if (c.cl) Color(0xFF16358F) else Ink, lh = 1.1f, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp)); return@forEachIndexed }
                    if (lab.isNotEmpty()) NpText(lab, 12, FontWeight.SemiBold, Ink2, serif = false)
                    ties.forEachIndexed { j, t -> NpTie(t, j == 0) }
                    val note = c.notes.getOrNull(c.parts.take(i + 1).count { !it.first.startsWith("@") } - 1) ?: ""
                    if (note.isNotEmpty()) NpText(note, 13, if (lab.isEmpty()) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.padding(top = 4.dp))
                }
            }
        }
    }
    Rule()
    NpText("La jornada, uno a uno", 15, FontWeight.ExtraBold, lh = 1.1f, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
    for (x in d.full) NpLi((d.posOf(x)).toString() + ". " + x.n + (if (x.me) " (tú)" else ""), x.pts.toString() + " pts")
    Rule()
    NpText("Clasificación general", 15, FontWeight.ExtraBold, lh = 1.1f, modifier = Modifier.padding(top = 10.dp, bottom = 6.dp))
    d.gen.forEachIndexed { i, m -> NpLi((i + 1).toString() + ". " + m.first, num(m.second) + " pts") }
    d.mm?.let { mm ->
        Row(Modifier.padding(top = 14.dp).fillMaxWidth().background(Ink).padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            NpText("Tu jornada $r: puesto " + d.posOf(mm) + " de " + d.full.size, 14, FontWeight.SemiBold, Paper, serif = false, lh = 1.25f, modifier = Modifier.weight(1f))
            NpText(mm.pts.toString() + " pts", 24, FontWeight.Black, Color(0xFFFFD23F), lh = 1f)
        }
    }
    if (shot) NpText("Helios Fantasy DWT", 11, FontWeight.Bold, Ink2, serif = false, align = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 12.dp))
    else {
        Column(Modifier.padding(top = 14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            NpBtn("Compartir portada", NpRed, Color.White, NpRed, Modifier.fillMaxWidth()) { toast("Preparando la imagen…"); onShare() }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NpBtn("Ver clasificación", Color.Transparent, Ink, Ink, Modifier.weight(1f)) { Ui.newsR = null; S.vm = null; S.tab = "liga"; render() }
                NpBtn("Cerrar", Ink, Paper, Ink, Modifier.weight(1f)) { Ui.newsR = null }
            }
        }
    }
}

@Composable
private fun NpLi(a: String, b: String) { UiState.ver;
    Row(Modifier.fillMaxWidth().padding(vertical = 3.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        NpText(a, 14, FontWeight.SemiBold, serif = false, lh = 1.4f, modifier = Modifier.weight(1f)); NpText(b, 14, FontWeight.SemiBold, serif = false, lh = 1.4f)
    }
    Box(Modifier.fillMaxWidth().height(1.dp).background(Ink.copy(alpha = 0.25f)))
}

@Composable
private fun NpBtn(t: String, bg: Color, fg: Color, bd: Color, modifier: Modifier, on: () -> Unit) { UiState.ver;
    Box(modifier.clip(RoundedCornerShape(2.dp)).background(bg).border(2.dp, bd, RoundedCornerShape(2.dp)).clickable { on() }.padding(horizontal = 8.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
        Text(t, color = fg, fontWeight = FontWeight.Bold, fontSize = 14.sp, fontFamily = Body)
    }
}

/** Eliminatoria en papel (.np-cup .ctie). */
@Composable
private fun NpTie(t: Tie, first: Boolean) { UiState.ver;
    val win = Color(0xFFA8231F); val fg = Color(0xFF1A2238); val line = Color(0xFFC9C2AD)
    if (!first) Box(Modifier.fillMaxWidth().height(1.dp).background(line))
    @Composable
    fun Nm(u: String?, w: Boolean, end: Boolean, m: Modifier) { UiState.ver;
        val txt = if (u == TBD) "Por decidir" else if (u == null) "Pasa directo" else copaName(u)
        Text(txt, modifier = m, textAlign = if (end) TextAlign.End else TextAlign.Start, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, fontFamily = Body,
            fontWeight = if (w) FontWeight.ExtraBold else FontWeight.SemiBold, color = if (w) win else fg)
    }
    Row(Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (t.bye) { Nm(t.a ?: t.b, true, false, Modifier.weight(1f)); Text("Pasa de ronda sin jugar", color = Ink2, fontSize = 13.sp); return@Row }
        val dec = t.w != TBD
        Nm(t.a, dec && t.w == t.a, false, Modifier.weight(1f))
        Text(if (t.pa != null) t.pa.toString() + " – " + t.pb else "vs", fontWeight = FontWeight.Bold, color = fg, fontSize = 15.sp)
        Nm(t.b, dec && t.w == t.b, true, Modifier.weight(1f))
    }
}

/** Captura lo que dibuja este elemento (aunque no quepa en pantalla) en un Picture, como html2canvas. */
fun Modifier.shot(on: Boolean, pic: Picture, onSize: (Int, Int) -> Unit): Modifier = this.drawWithCache {
    val wI = size.width.toInt(); val hI = size.height.toInt()
    onDrawWithContent {
        if (on) {
            val pc = GCanvas(pic.beginRecording(wI, hI))
            draw(this, layoutDirection, pc, size) { this@onDrawWithContent.drawContent() }
            pic.endRecording(); onSize(wI, hI)
            drawIntoCanvas { it.nativeCanvas.drawPicture(pic) }
        } else drawContent()
    }
}

/** newsShare / annShare: guarda la captura como PNG y abre el menú de compartir de Android. */
fun sharePic(pic: Picture, w: Int, h: Int, name: String, title: String) {
    if (w <= 0 || h <= 0) { toast("No se pudo crear la imagen"); return }
    val bmp = if (Build.VERSION.SDK_INT >= 28) Bitmap.createBitmap(pic).copy(Bitmap.Config.ARGB_8888, false)
    else Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).also { android.graphics.Canvas(it).drawPicture(pic) }
    val dir = File(Ui.ctx.cacheDir, "shared").apply { mkdirs() }
    val f = File(dir, name)
    FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
    val uri = FileProvider.getUriForFile(Ui.ctx, Ui.ctx.packageName + ".fileprovider", f)
    val send = Intent(Intent.ACTION_SEND).apply { type = "image/png"; putExtra(Intent.EXTRA_STREAM, uri); addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION) }
    Ui.ctx.startActivity(Intent.createChooser(send, title).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}
