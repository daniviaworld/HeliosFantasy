package com.daniviaworld.helios

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.max

/* Duelo en directo: al tocar el marcador flotante se abre tu cruce de Copa / Champions jugador a jugador
   (duelOpen / duelHtml de la web; mismos datos y mismo orden). */

class DuSt(val s: String, val d: Long? = null)
class DuRow(val id: Int, val a: Long, val pt: Int, val cap: Boolean, val st: DuSt, val sub: Int?, val adv: Boolean, val pos: String)
class DuLine(val pos: String, val rows: List<DuRow>, val t: Int)
class DuSide(val lines: List<DuLine>, val sum: Int, val pre: Int, val live: Int, val post: Int, val all: List<DuRow>, val adj: Int, val hasAdv: Boolean)

fun duelStat(t: String, r: Int): DuSt {
    val ms = coreFx().filter { it.r == r && (it.h == t || it.a == t) }
    if (ms.isEmpty() || ms.all { it.st == "ppd" }) return DuSt("none")
    if (ms.any { it.st == "in" }) return DuSt("in")
    if (ms.all { it.st == "post" || it.st == "ppd" }) return DuSt("post")
    val nx = ms.filter { it.st != "post" && it.st != "ppd" }.minByOrNull { it.t }
    return DuSt("pre", nx?.t)
}

/** El once de un lado del duelo con los puntos de cada jugador en la jornada en directo. */
fun duelSide(uid: String, official: Int?): DuSide {
    val r = CUR; val me = S.user?.uid == uid
    val L = if (me) ptsLineup(r, uid, myCur()) else { val m = S.rv.firstOrNull { it.uid == uid }; ptsLineup(r, uid, LU(m?.lu ?: emptyMap(), m?.co, m?.cp)) }
    val capOn = rb("cap"); val E = advTeams(r) ?: emptySet()
    val sb = subsOf(advRest(L, r), r).associateBy { it.out }
    var sum = 0; var pre = 0; var live = 0; var post = 0; val all = ArrayList<DuRow>()
    fun row(a: Long, pos: String, cap0: Boolean): DuRow? {
        val s = sb[a]; val aa = s?.inn ?: a; val id = fromA(aa) ?: return null; if (id >= P.size) return null
        val cap = cap0 && s == null; val adv = E.contains(P[id].t); val pt = roundPts(id, r) * (if (cap) 2 else 1); val st = duelStat(P[id].t, r)
        if (!adv) { sum += pt; when (st.s) { "pre" -> pre++; "in" -> live++; else -> post++ } }
        val o = DuRow(id, aa, pt, cap, st, s?.let { fromA(a) }, adv, pos); all.add(o); return o
    }
    val lines = ArrayList<DuLine>()
    for (pos in POS) {
        val rows = (L.lu[pos] ?: emptyList()).mapNotNull { a -> if (a == null) null else row(a, pos, capOn && L.cp != null && a == L.cp) }
        lines.add(DuLine(pos, rows, rows.sumOf { if (it.adv) 0 else it.pt }))
    }
    val co = L.co?.let { row(it, "ENT", false) }
    lines.add(DuLine("ENT", listOfNotNull(co), if (co != null && !co.adv) co.pt else 0))
    return DuSide(lines, sum, pre, live, post, all, if (official == null) 0 else official - sum, advTeams(r) != null)
}

private class DuPal(val d1: Color, val d2: Color, val da: Color, val db: Color)
private val PalCl = DuPal(Color(0xFF0A1A5C), Color(0xFF050B2A), Color(0xFF5EB4FF), Color(0xFFBFE0FF))
private val PalCopa = DuPal(Color(0xFF4A0F1C), Color(0xFF16040A), Color(0xFFFFB531), Color(0xFFFFE2A0))
private val Soft = Color(0xFFE6ECFF)
private fun pr(t: Long, start: Int, dur: Int) = ((t - start).toFloat() / dur).coerceIn(0f, 1f)

@Composable
private fun duClock(key: Any): State<Long> {
    val t = remember(key) { mutableLongStateOf(if (Fx.on) 0L else 99_999L) }
    if (Fx.on) LaunchedEffect(key) {
        val s = withFrameMillis { it }
        while (t.longValue < 2200) withFrameMillis { t.longValue = it - s }
    }
    return t
}

@Composable
fun DuelHost() {
    val k = Ui.duelK ?: return
    UiState.ver
    val h = remember(UiState.ver, k) { try { cplTies().firstOrNull { it.k == k } } catch (e: Exception) { null } }
    if (h == null) { SideEffect { Ui.duelK = null }; return }
    BackHandler { Ui.duelK = null }
    val pal = if (k == "cl") PalCl else PalCopa
    val clock = duClock(k)
    val t = clock.value
    val pulse = loopMs(1600)
    Box(Modifier.fillMaxSize().clickable(remember { MutableInteractionSource() }, null) {}.drawBehind {
        drawRect(Brush.verticalGradient(listOf(pal.d1, pal.d2)))
        drawRect(Brush.radialGradient(listOf(pal.da.copy(alpha = .30f), Color.Transparent), center = Offset(size.width / 2, -size.height * .08f), radius = max(size.width * 1.2f, size.height * .6f)))
    }) {
        // contenido: entra subiendo cuando termina la intro
        val up = cubicB(pr(t, 1550, 500), .2f, .8f, .2f, 1f)
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).statusBarsPadding().navigationBarsPadding().padding(start = 14.dp, end = 14.dp, top = 14.dp, bottom = 28.dp)
            .graphicsLayer { alpha = up; translationY = 18.dp.toPx() * (1 - up) }, horizontalAlignment = Alignment.CenterHorizontally) {
            Column(Modifier.widthIn(max = 520.dp).fillMaxWidth()) { DuelBody(h, pal, pulse) }
        }
        if (t < 1900) DuelIntro(h, pal, t)
    }
}

@Composable
private fun LiveDot(c: Color, pulse: State<Long>, size: Dp = 7.dp) {
    Canvas(Modifier.size(size)) {
        val f = (pulse.value % 1600) / 1600f; val a = if (Fx.on) .55f + .45f * kotlin.math.abs(1 - 2 * f) else 1f
        for (i in 1..3) drawCircle(c.copy(alpha = .12f * a), radius = this.size.minDimension / 2 + i * 1.5f)
        drawCircle(c.copy(alpha = a))
    }
}

@Composable
private fun DuelIntro(h: Cpl, pal: DuPal, t: Long) {
    val out = 1f - pr(t, 1450, 450)
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = out }.drawBehind {
        drawRect(Brush.verticalGradient(listOf(pal.d1, pal.d2)))
        drawRect(Brush.radialGradient(listOf(pal.da.copy(alpha = .26f), Color.Transparent), center = center, radius = size.width * .8f))
        // destello del choque
        val fl = pr(t, 620, 550); if (fl > 0f && fl < 1f) {
            val a = .9f * (1 - fl)
            drawRect(Brush.radialGradient(0f to Color.White.copy(alpha = a), .3f to pal.da.copy(alpha = .6f * a), .62f to Color.Transparent, center = Offset(size.width / 2, size.height * .46f), radius = max(size.width, size.height) * .6f))
        }
    }, contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text((if (h.k == "cl") "★ " else "🏆 ") + h.t.uppercase(), color = pal.db, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 3.9.sp,
                modifier = Modifier.graphicsLayer { alpha = pr(t, 50, 400) })
            Box(Modifier.padding(top = 26.dp).widthIn(max = 300.dp).fillMaxWidth().height(120.dp)) {
                val e = cubicB(pr(t, 150, 550), .2f, .9f, .3f, 1.2f)
                val ph = S.rv.firstOrNull { it.uid == h.u }?.ph ?: ""
                for ((left, nm, pic) in listOf(Triple(true, "Tú", S.ph), Triple(false, h.n, ph))) {
                    Column(Modifier.align(if (left) Alignment.CenterStart else Alignment.CenterEnd).width(110.dp).graphicsLayer {
                        val dx = (if (left) -1 else 1) * Ui.ctx.resources.displayMetrics.widthPixels * .6f
                        translationX = dx * (1 - e); rotationZ = (if (left) -8f else 8f) * (1 - e); alpha = pr(t, 150, 550)
                    }, horizontalAlignment = Alignment.CenterHorizontally) {
                        Box(Modifier.border(3.dp, Color.White, CircleShape)) { Mav(if (left) (S.user?.name ?: "Tú") else nm, pic, 76.dp) }
                        Text(nm, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 8.dp))
                    }
                }
                val v = pr(t, 620, 500); val vs = cubicB(v, .2f, .9f, .3f, 1.4f)
                Text("VS", color = Color.White, fontFamily = Display, fontStyle = FontStyle.Italic, fontWeight = FontWeight.Black, fontSize = 46.sp, lineHeight = 46.sp,
                    style = androidx.compose.ui.text.TextStyle(shadow = androidx.compose.ui.graphics.Shadow(pal.da, Offset(0f, 0f), 24f)),
                    modifier = Modifier.align(Alignment.TopCenter).padding(top = 22.dp).graphicsLayer { alpha = v; val s = 3f - 2f * vs; scaleX = s; scaleY = s })
            }
            if (h.st.isNotEmpty()) Text("🏟️ " + h.st, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 18.dp).widthIn(max = 320.dp).graphicsLayer { alpha = pr(t, 850, 350) }.clip(RoundedCornerShape(999.dp)).background(Color.White.copy(alpha = .1f))
                    .border(1.dp, Color.White.copy(alpha = .22f), RoundedCornerShape(999.dp)).padding(horizontal = 16.dp, vertical = 7.dp))
            Box(Modifier.padding(top = if (h.st.isNotEmpty()) 22.dp else 30.dp).width(200.dp).height(5.dp).clip(RoundedCornerShape(9.dp)).background(Color.White.copy(alpha = .15f))) {
                Box(Modifier.fillMaxHeight().fillMaxWidth(easeInOutF(pr(t, 100, 1250))).background(Brush.horizontalGradient(listOf(pal.da, pal.db))))
            }
            Text("Cargando el duelo…", color = Soft.copy(alpha = .7f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 10.dp).graphicsLayer { alpha = pr(t, 300, 300) })
        }
    }
}

private fun ptBg(cl: String): Brush = when (cl) {
    "pg" -> Brush.linearGradient(listOf(Color(0xFF19C77A), Color(0xFF0E9C5C)))
    "pr" -> Brush.linearGradient(listOf(Color(0xFFFF5470), Color(0xFFD62848)))
    "py" -> Brush.linearGradient(listOf(Color(0xFFFFD84A), Color(0xFFF5B41A)))
    else -> Brush.linearGradient(listOf(Color.White.copy(alpha = .12f), Color.White.copy(alpha = .12f)))
}

@Composable
private fun DuRowV(o: DuRow, pulse: State<Long>) {
    val p = P[o.id]; val st = o.st.s
    var cl = if (o.pt > 0) "pg" else if (o.pt < 0) "pr" else "py"
    if (st == "pre" && !o.adv && o.pt == 0) cl = "pp"
    val tx = when { o.sub != null -> "entra por " + P[o.sub].n; o.adv -> "adelantado"; st == "in" -> "en juego"; st == "post" -> "terminado"; st == "none" -> "sin partido"; else -> o.st.d?.let { madWdHM(it) } ?: "por jugar" }
    val green = st == "in" && !o.adv
    Row(Modifier.fillMaxWidth().graphicsLayer { alpha = if (o.adv) .6f else 1f }.padding(horizontal = 8.dp, vertical = 5.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Ph(o.id, "du")
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(p.n + (if (o.sub != null) " ⇄" else ""), color = Color.White, fontSize = 12.5.sp, lineHeight = 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false))
                if (o.cap) Box(Modifier.padding(start = 4.dp).size(15.dp).clip(CircleShape).background(Color.White).padding(1.dp).clip(CircleShape)
                    .background(Brush.radialGradient(0f to Color(0xFFFFEC93), .58f to Color(0xFFF2AA1A), 1f to Color(0xFFB87608))), contentAlignment = Alignment.Center) {
                    Text("C", color = Color(0xFF3A2400), fontSize = 8.sp, lineHeight = 8.sp, fontWeight = FontWeight.Black)
                }
            }
            Row(Modifier.padding(top = 2.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                if (green) LiveDot(Color(0xFF2BE38A), pulse, 6.dp)
                Crest(p.t, 12.dp)
                Text(tx, color = if (green) Color(0xFF6BFFB0) else Soft.copy(alpha = .62f), fontSize = 10.5.sp, lineHeight = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
        Box(Modifier.widthIn(min = 30.dp).clip(RoundedCornerShape(9.dp)).background(ptBg(cl)).padding(horizontal = 6.dp, vertical = 4.dp), contentAlignment = Alignment.Center) {
            Text(if (cl == "pp") "–" else o.pt.toString(), color = if (cl == "py") Color(0xFF1B1B1B) else if (cl == "pp") Color.White.copy(alpha = .7f) else Color.White,
                fontFamily = Display, fontStyle = FontStyle.Italic, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, lineHeight = 16.sp)
        }
    }
}

@Composable
private fun DuH3(s: String, pal: DuPal) {
    Text(s, color = pal.db, fontFamily = Display, fontStyle = FontStyle.Italic, fontWeight = FontWeight.ExtraBold, fontSize = 19.sp, lineHeight = 19.sp, modifier = Modifier.padding(top = 22.dp, bottom = 8.dp))
}

private val Glass = Color.White.copy(alpha = .06f)
private val GlassLine = Color.White.copy(alpha = .12f)

@Composable
private fun DuelBody(h: Cpl, pal: DuPal, pulse: State<Long>) {
    val me = S.user ?: return
    val A = remember(UiState.ver, h.l) { duelSide(me.uid, h.l) }; val B = remember(UiState.ver, h.r, h.u) { duelSide(h.u, h.r) }
    val rph = S.rv.firstOrNull { it.uid == h.u }?.ph ?: ""
    val d = h.l - h.r
    val tot = max(0, h.l) + max(0, h.r); val pc = if (tot > 0) max(0, h.l).toFloat() / tot else .5f
    val msg = if (d > 0) "Vas ganando por $d" else if (d < 0) "Vas perdiendo por ${-d}" else if (h.l != 0) "Empate" else "Empate a cero, todo por decidir"
    // cabecera
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Text((if (h.k == "cl") "★ " else "🏆 ") + h.t.uppercase(), color = pal.db, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.6.sp)
        Row(Modifier.clip(RoundedCornerShape(99.dp)).background(Color(0x38FF4060)).border(1.dp, Color(0x8CFF5A78), RoundedCornerShape(99.dp)).padding(horizontal = 9.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            LiveDot(Color(0xFFFF4060), pulse)
            Text("EN DIRECTO", color = Color.White, fontSize = 11.sp, lineHeight = 11.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = .9.sp)
        }
        Spacer(Modifier.weight(1f))
        Box(Modifier.size(38.dp).clip(CircleShape).background(Color.White.copy(alpha = .08f)).border(1.dp, Color.White.copy(alpha = .25f), CircleShape).clickable { Ui.duelK = null }, contentAlignment = Alignment.Center) {
            Text("✕", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        }
    }
    Text(h.x, color = Soft.copy(alpha = .72f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 8.dp))
    if (h.st.isNotEmpty()) Text(androidx.compose.ui.text.buildAnnotatedString {
        append("🏟️ "); pushStyle(androidx.compose.ui.text.SpanStyle(color = Color.White, fontWeight = FontWeight.ExtraBold)); append(h.st); pop()
        append(if (h.home) " · juegas en casa" else " · juegas fuera")
    }, color = Soft.copy(alpha = .72f), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(top = 4.dp))
    // marcador
    val br = RoundedCornerShape(22.dp)
    Row(Modifier.padding(top = 14.dp).fillMaxWidth().clip(br).background(Brush.verticalGradient(listOf(Color.White.copy(alpha = .1f), Color.White.copy(alpha = .03f)))).border(1.dp, Color.White.copy(alpha = .16f), br)
        .padding(horizontal = 12.dp, vertical = 16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for (left in listOf(true, false)) {
            if (!left) Row(verticalAlignment = Alignment.CenterVertically) {
                Text(h.l.toString(), color = if (d > 0) pal.db else Color.White, fontFamily = Display, fontStyle = FontStyle.Italic, fontWeight = FontWeight.ExtraBold, fontSize = 50.sp, lineHeight = 50.sp)
                Text("–", color = Color.White.copy(alpha = .45f), fontSize = 30.sp, modifier = Modifier.padding(horizontal = 8.dp))
                Text(h.r.toString(), color = if (d < 0) pal.db else Color.White, fontFamily = Display, fontStyle = FontStyle.Italic, fontWeight = FontWeight.ExtraBold, fontSize = 50.sp, lineHeight = 50.sp)
            }
            val w = if (left) d > 0 else d < 0
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(7.dp)) {
                Box(Modifier.let { m -> if (w) m.drawBehind { for (i in 1..5) drawCircle(pal.da.copy(alpha = .1f), radius = size.minDimension / 2 + i * 2.dp.toPx()) } else m }
                    .border(2.dp, if (w) pal.da else Color.White.copy(alpha = .85f), CircleShape)) { Mav(if (left) (me.name.ifEmpty { "Tú" }) else h.n, if (left) S.ph else rph, 58.dp) }
                Text(if (left) "Tú" else h.n, color = Color.White, fontSize = 15.sp, lineHeight = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
        }
    }
    Box(Modifier.padding(start = 4.dp, end = 4.dp, top = 14.dp).fillMaxWidth().height(8.dp).clip(RoundedCornerShape(9.dp)).background(Color.White.copy(alpha = .14f))) {
        Box(Modifier.fillMaxHeight().fillMaxWidth(pc).clip(RoundedCornerShape(9.dp)).background(Brush.horizontalGradient(listOf(pal.da, pal.db))))
    }
    Text(msg, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
    // por jugar / jugando / ya jugaron
    Row(Modifier.padding(top = 14.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((v, l) in listOf("${A.pre} · ${B.pre}" to "Por jugar", "${A.live} · ${B.live}" to "Jugando ahora", "${A.post} · ${B.post}" to "Ya jugaron")) {
            val r = RoundedCornerShape(14.dp)
            Column(Modifier.weight(1f).clip(r).background(Color.White.copy(alpha = .07f)).border(1.dp, GlassLine, r).padding(horizontal = 8.dp, vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(v, color = Color.White, fontFamily = Display, fontStyle = FontStyle.Italic, fontWeight = FontWeight.ExtraBold, fontSize = 21.sp, lineHeight = 21.sp)
                Text(l, color = Soft.copy(alpha = .7f), fontSize = 11.sp, lineHeight = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 5.dp))
            }
        }
    }
    // destacados
    DuH3("Los más destacados", pal)
    fun best(s: DuSide): DuRow? { var b: DuRow? = null; for (o in s.all) if (!o.adv && (b == null || o.pt > b.pt)) b = o; return b }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        for ((lab, o) in listOf("TU MEJOR" to best(A), ("EL MEJOR DE " + h.n).uppercase() to best(B))) {
            val r = RoundedCornerShape(16.dp)
            Column(Modifier.weight(1f).clip(r).background(Brush.linearGradient(listOf(pal.da.copy(alpha = .22f), Color.White.copy(alpha = .04f)))).border(1.dp, pal.da.copy(alpha = .4f), r).padding(12.dp)) {
                Text(lab, color = Soft.copy(alpha = .7f), fontSize = 11.sp, lineHeight = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = .66.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(if (o != null) P[o.id].n else "—", color = Color.White, fontSize = 15.sp, lineHeight = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 6.dp))
                Text(if (o != null) "${o.pt} pts" else "", color = pal.db, fontFamily = Display, fontStyle = FontStyle.Italic, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp, lineHeight = 22.sp, modifier = Modifier.padding(top = 3.dp))
            }
        }
    }
    val inB = B.all.map { it.a }.toSet(); val com = A.all.filter { inB.contains(it.a) }.map { P[it.id].n }
    if (com.isNotEmpty()) Text(androidx.compose.ui.text.buildAnnotatedString {
        append("En común: "); pushStyle(androidx.compose.ui.text.SpanStyle(fontWeight = FontWeight.Bold)); append(com.joinToString(", ")); pop(); append(". Sus puntos se anulan entre sí.")
    }, color = Soft.copy(alpha = .8f), fontSize = 12.5.sp, lineHeight = 17.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 8.dp).fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Glass).padding(horizontal = 12.dp, vertical = 10.dp))
    // línea a línea
    DuH3("Línea a línea", pal)
    val NM = mapOf("POR" to "PORTEROS", "DEF" to "DEFENSAS", "MED" to "CENTROCAMPISTAS", "DEL" to "DELANTEROS", "ENT" to "ENTRENADOR")
    for (i in A.lines.indices) {
        val la = A.lines[i]; val lb = B.lines[i]; if (la.rows.isEmpty() && lb.rows.isEmpty()) continue
        val r = RoundedCornerShape(16.dp)
        Column(Modifier.padding(bottom = 10.dp).fillMaxWidth().clip(r).background(Glass).border(1.dp, GlassLine, r)) {
            Row(Modifier.fillMaxWidth().background(Glass).padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(NM[la.pos] ?: la.pos, color = Soft.copy(alpha = .8f), fontSize = 12.sp, lineHeight = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = .72.sp, modifier = Modifier.weight(1f))
                Text(androidx.compose.ui.text.buildAnnotatedString {
                    pushStyle(androidx.compose.ui.text.SpanStyle(color = if (la.t > lb.t) pal.db else Color.White)); append(la.t.toString()); pop()
                    append(" · ")
                    pushStyle(androidx.compose.ui.text.SpanStyle(color = if (lb.t > la.t) pal.db else Color.White)); append(lb.t.toString()); pop()
                }, color = Color.White, fontFamily = Display, fontStyle = FontStyle.Italic, fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, lineHeight = 18.sp)
            }
            Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
                for ((j, l) in listOf(la, lb).withIndex()) {
                    if (j == 1) Box(Modifier.fillMaxHeight().width(1.dp).background(Color.White.copy(alpha = .1f)))
                    Column(Modifier.weight(1f).padding(vertical = 4.dp)) {
                        if (l.rows.isEmpty()) Text("Sin jugadores", color = Soft.copy(alpha = .5f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp))
                        for (o in l.rows) DuRowV(o, pulse)
                    }
                }
            }
        }
    }
    if (A.adj != 0 || B.adj != 0) {
        val r = RoundedCornerShape(16.dp)
        Row(Modifier.padding(bottom = 10.dp).fillMaxWidth().clip(r).background(Glass).border(1.dp, GlassLine, r).padding(horizontal = 12.dp, vertical = 8.dp)) {
            val st = Modifier
            Text(A.adj.toString(), color = Soft.copy(alpha = .7f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = st)
            Text(if (A.hasAdv) "Partidos adelantados" else "Otros puntos", color = Soft.copy(alpha = .7f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.weight(1f))
            Text(B.adj.toString(), color = Soft.copy(alpha = .7f), fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = st)
        }
    }
    Box(Modifier.padding(top = 18.dp).fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Brush.horizontalGradient(listOf(pal.da, pal.db))).clickable { val kk = h.k; Ui.duelK = null; copaOpen(kk) }.padding(14.dp), contentAlignment = Alignment.Center) {
        Text("Ver el cuadro de la " + h.t, color = Color(0xFF0A0F2A), fontSize = 15.sp, fontWeight = FontWeight.ExtraBold)
    }
    Text("Resultado provisional: se actualiza solo mientras se juegan los partidos.", color = Soft.copy(alpha = .55f), fontSize = 11.5.sp, lineHeight = 15.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 10.dp))
}
