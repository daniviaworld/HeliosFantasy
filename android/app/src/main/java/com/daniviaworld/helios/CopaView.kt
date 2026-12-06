package com.daniviaworld.helios

import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.shape.CircleShape

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* Pantallas de Copa y Champions (viewCopa / viewCL) y su configuración en Ajustes (copaAdminHtml). */

private val ClTxt = Color(0xFFEAF1FF); private val ClSub = Color(0xFFA9C4FF); private val ClHd = Color(0xFFCFE0FF)
private val ClPanel = Color(0x8C08145A); private val ClLine = Color(0x4D96B9FF)

private class CopaSkin(val cl: Boolean) {
    val fg get() = if (cl) ClTxt else C.fg
    val muted get() = if (cl) ClSub else C.muted
    val win get() = if (cl) Color(0xFF7FB2FF) else C.accentText
    val line get() = if (cl) ClLine else C.line
}

fun copaOpen(k: String) { S.vm = null; S.tab = k; Ui.close(); clIntroGo(k); render() }

@Composable
fun ViewCopa() {
    UiState.ver
    val cl = CMP == "cl"; val sk = CopaSkin(cl)
    val c = copaCfg(); val br = copaBracket()
    if (cl) {
        Column(Modifier.fillMaxWidth()) {
            ClHero(if (c != null && br != null) S.lg.name + " · " + listOf0(c["uids"]).size + " mánagers" + (if (br.legs == 2) " · ida y vuelta" else "") else S.lg.name)
            CopaBody(c, br, sk)
            Gap(14)
        }
    } else {
        H2("Copa")
        if (c != null && br != null) Small(S.lg.name + " · " + listOf0(c["uids"]).size + " mánagers · " + (if (br.groups != null) "grupos + " else "") + br.rounds.size + (if (br.rounds.size == 1) " ronda" else " rondas") + (if (br.legs == 2) " · ida y vuelta" else ""), modifier = Modifier.padding(top = 2.dp))
        CopaBody(c, br, sk)
    }
}

@Composable
private fun ClHero(sub: String) { UiState.ver;
    Column(Modifier.padding(top = 4.dp).fillMaxWidth().clip(RoundedCornerShape(20.dp))
        .background(Brush.radialGradient(listOf(Color(0xFF2B55D6), Color(0xFF0D2287), Color(0xFF040C40)), radius = 900f))
        .border(1.dp, Color(0x6696B9FF), RoundedCornerShape(20.dp)).padding(start = 14.dp, end = 14.dp, top = 26.dp, bottom = 20.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(92.dp).shadow(18.dp, CircleShape, ambientColor = Color(0xFF82B4FF), spotColor = Color(0xFF82B4FF)).clip(CircleShape)
            .background(Brush.radialGradient(listOf(Color(0x59BED7FF), Color(0x0D78AAFF)))).border(2.dp, Color(0x73BED7FF), CircleShape), contentAlignment = Alignment.Center) {
            Trophy(62, listOf(Color.White, Color(0xFFC7D9FF), Color(0xFF6F8FD8)))
        }
        Text("HELIOS FANTASY DWT", color = Color(0xFFA9C4FF), fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 3.sp, modifier = Modifier.padding(top = 6.dp))
        Text("CHAMPIONS", fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 40.sp, letterSpacing = 6.4.sp, modifier = Modifier.padding(top = 6.dp, bottom = 4.dp),
            style = androidx.compose.ui.text.TextStyle(brush = Brush.verticalGradient(0.2f to Color.White, 1f to Color(0xFF9FBCFF))))
        Text(sub, color = Color(0xFFC9DBFF), fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
    }
}

@Composable
private fun MeBox(sk: CopaSkin, title: String, sub: String = "") { UiState.ver;
    val r = RoundedCornerShape(14.dp)
    Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(r).background(if (sk.cl) Color.White.copy(alpha = 0.07f) else C.surface).border(1.dp, if (sk.cl) Color(0x5996B9FF) else C.line, r).padding(horizontal = 14.dp, vertical = 12.dp)) {
        Text(title, fontWeight = FontWeight.Bold, fontSize = 15.sp, color = sk.fg)
        if (sub.isNotEmpty()) Text(sub, fontSize = 13.sp, color = sk.muted, modifier = Modifier.padding(top = 2.dp))
    }
}

@Composable
private fun CopaBody(c: Map<String, Any?>?, br: Bracket?, sk: CopaSkin) { UiState.ver;
    val cl = sk.cl; val nm = if (cl) "la Champions" else "la Copa"
    if (c == null) { MeBox(sk, "Esta liga no juega " + nm + ".", if (S.lg.admin) "Puedes activarla en Ajustes de la liga." else "Si quieres jugarla, pídeselo al administrador."); CopaHow(c, sk, br); return }
    if (br == null) { MeBox(sk, (if (cl) "La Champions" else "La Copa") + " está activada, pero aún no se ha sorteado.", if (S.lg.admin) "Elige las jornadas y haz el sorteo en Ajustes de la liga." else "El administrador la sorteará pronto y verás aquí el cuadro."); CopaHow(c, sk, br); return }
    val me = S.user?.uid; val m = copaMine(br)
    if (br.champ != null) {
        if (cl) {
            val r = RoundedCornerShape(18.dp)
            Column(Modifier.padding(top = 12.dp).fillMaxWidth().clip(r).background(Brush.radialGradient(listOf(Color(0xFFFFE27A), Color(0xFFD99A0B), Color(0xFF8A5A00)), radius = 900f)).padding(18.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Trophy(60, listOf(Color.White, Color(0xFFC7D9FF), Color(0xFF6F8FD8)))
                Text("CAMPEÓN DE CHAMPIONS", color = Color(0xFF2A1A00), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.9.sp, modifier = Modifier.padding(top = 4.dp))
                Text(copaName(br.champ) + (if (br.champ == me) " (tú)" else ""), color = Color(0xFF2A1A00), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 26.sp, modifier = Modifier.padding(vertical = 4.dp))
                Text("Premio: +" + fmt(copaPrize(c)) + " para empezar la próxima temporada y el distintivo ⭐ Campeón de Champions", color = Color(0xFF2A1A00), fontSize = 12.5.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            }
        } else {
            val r = RoundedCornerShape(16.dp)
            Row(Modifier.padding(top = 12.dp).fillMaxWidth().clip(r).background(C.surface).border(1.dp, C.line, r).padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("🏆", fontSize = 34.sp)
                Column(Modifier.weight(1f)) {
                    Small("Campeón de la Copa")
                    Text(copaName(br.champ) + (if (br.champ == me) " (tú)" else ""), color = C.fg, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Small("Premio: +" + fmt(copaPrize(c)) + " para empezar la próxima temporada y distintivo de campeón")
                }
            }
        }
    } else if (m != null) when (m.st) {
        "grp" -> MeBox(sk, "Fase de grupos: vas " + m.pos + "º en el grupo " + m.g!!.name + ".", "Pasan los dos primeros.")
        "outg" -> MeBox(sk, "Has caído en la fase de grupos.", "Gracias por jugar; sigue el cuadro.")
        "out" -> MeBox(sk, "Has caído en " + m.R!!.stage.lowercase() + ".", "Gracias por jugar; sigue el cuadro.")
        "champ" -> MeBox(sk, "¡Eres el campeón!")
        else -> {
            val op = m.t?.let { if (it.a == me) it.b else it.a }
            val on = if (op == TBD) "un rival por decidir" else if (op == null) "nadie (pasas directo)" else copaName(op)
            MeBox(sk, "Tu próximo cruce: " + m.R!!.stage.lowercase() + ", " + copaJ(m.R), "Rival: $on.")
        }
    }
    AnnBar(CMP)
    if (br.groups != null) {
        PhTitle(sk, (if (cl) "Fase de grupos" else "Fase de grupos · " + br.groups.rs.joinToString(", ") { "J$it" }), if (cl) br.groups.rs.joinToString(" · ") { "J$it" } else "")
        CopaGroups(br, sk)
        if (!cl) PhTitle(sk, "Eliminatoria")
    }
    if (cl) { PhTitle(sk, "Cuadro final"); ClBracket(br); PhTitle(sk, "Partidos") }
    for (R in br.rounds) {
        Row(Modifier.padding(top = 16.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(4.dp, 17.dp).clip(RoundedCornerShape(2.dp)).background(if (cl) Brush.verticalGradient(listOf(Color(0xFF8FD8FF), Color(0xFF2A52D0))) else SunBrush)); Spacer(Modifier.width(9.dp))
            Text(R.stage + " · " + copaJ(R), fontWeight = FontWeight.Bold, fontSize = 15.sp, color = if (cl) ClHd else C.fg)
            val (bg, fg) = when (R.state) { "live" -> Pair(C.hot, C.hotInk); "done" -> Pair(C.surface2, C.fg); else -> Pair(C.surface2, C.muted) }
            Text(if (R.state == "done") "Terminada" else if (R.state == "live") "En juego" else "Pendiente", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = fg, modifier = Modifier.padding(start = 6.dp).clip(RoundedCornerShape(99.dp)).background(bg).padding(horizontal = 8.dp, vertical = 2.dp))
        }
        CPanel(sk) { R.ties.forEachIndexed { i, t -> TieRow(t, sk, i == 0) } }
    }
    CopaHow(c, sk, br)
}

@Composable
private fun PhTitle(sk: CopaSkin, t: String, small: String = "") { UiState.ver;
    if (sk.cl) Row(Modifier.padding(start = 4.dp, end = 4.dp, top = 22.dp, bottom = 8.dp), verticalAlignment = Alignment.Bottom) {
        Text(t.uppercase(), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, letterSpacing = 2.8.sp, color = ClHd)
        if (small.isNotEmpty()) Text("  $small", fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF8FB0F5))
    } else H3(t, 18)
}
@Composable
private fun CPanel(sk: CopaSkin, content: @Composable ColumnScope.() -> Unit) { UiState.ver;
    if (!sk.cl) { Panel(content = content); return }
    val r = RoundedCornerShape(20.dp)
    Column(Modifier.fillMaxWidth().clip(r).background(ClPanel).border(1.dp, ClLine, r).padding(horizontal = 4.dp, vertical = 2.dp), content = content)
}

@Composable
private fun TieRow(t: Tie, sk: CopaSkin, first: Boolean) { UiState.ver;
    val me = S.user?.uid
    @Composable
    fun Nm(u: String?, win: Boolean, end: Boolean, modifier: Modifier) { UiState.ver;
        val txt = if (u == TBD) "Por decidir" else if (u == null) "Pasa directo" else copaName(u)
        val dim = u == TBD || u == null
        Text(txt, modifier = modifier, textAlign = if (end) TextAlign.End else TextAlign.Start, maxLines = 1, overflow = TextOverflow.Ellipsis,
            fontWeight = if (dim) FontWeight.Normal else if (win) FontWeight.ExtraBold else FontWeight.SemiBold, fontStyle = if (dim) FontStyle.Italic else FontStyle.Normal,
            color = if (dim) sk.muted else if (win) sk.win else sk.fg.copy(alpha = 0.85f), textDecoration = if (u == me && !dim) TextDecoration.Underline else null, fontSize = 15.sp)
    }
    if (!first) Box(Modifier.fillMaxWidth().height(1.dp).background(sk.line))
    Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
        if (t.bye) {
            Row(verticalAlignment = Alignment.CenterVertically) { Nm(if (t.a == null) t.b else t.a, true, false, Modifier.weight(1f)); Text("Pasa de ronda sin jugar", color = sk.muted, fontSize = 14.sp) }
            return@Column
        }
        val decided = t.w != TBD
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Nm(t.a, decided && t.w == t.a, false, Modifier.weight(1f))
            if (t.pa != null) Row { Text(t.pa.toString(), fontWeight = FontWeight.Bold, color = sk.fg, fontSize = 16.sp); Text(" – ", color = sk.muted); Text(t.pb.toString(), fontWeight = FontWeight.Bold, color = sk.fg, fontSize = 16.sp) }
            else Text("vs", color = sk.muted, fontSize = 14.sp)
            Nm(t.b, decided && t.w == t.b, true, Modifier.weight(1f))
        }
        if (t.legs.size > 1 && t.legs.any { it.pa != null })
            Text(t.legs.mapIndexed { i, g -> (if (i > 0) "Vuelta" else "Ida") + " " + (if (g.pa != null) g.pa.toString() + "–" + g.pb else "pendiente") }.joinToString(" · ") + (if (decided) " · global" else ""), color = sk.muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
        // estadio (como copaTieHtml de la web): partido único y grupos en casa del primero; ida y vuelta, ida en casa del primero y vuelta en la del segundo
        if (REAL && t.a != null && t.a != TBD && t.b != null && t.b != TBD)
            Text("🏟️ " + (if (t.legs.size > 1) "Ida en " + Stad.name(t.a) + " · vuelta en " + Stad.name(t.b) else Stad.name(t.h ?: t.a)), color = sk.muted.copy(alpha = .85f), fontSize = 12.sp,
                textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth().padding(top = 3.dp))
        if (t.tb) Text("Empate global: pasa quien va mejor en la clasificación general", color = sk.muted, fontSize = 12.sp, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 4.dp))
    }
}

@Composable
private fun CopaGroups(br: Bracket, sk: CopaSkin) { UiState.ver;
    val G = br.groups ?: return; val me = S.user?.uid
    val n = G.groups.sumOf { it.uids.size }
    for (g in G.groups) {
        H3("Grupo " + g.name, 14, sk.cl, if (sk.cl) ClHd else C.fg)
        CPanel(sk) {
            Column(Modifier.padding(horizontal = 2.dp, vertical = 4.dp)) {
                @Composable
                fun R(a: String, b: String, c: String, d: String, e: String, hd: Boolean, mine: Boolean = false, q: Boolean = false) { UiState.ver;
                    val col = if (hd) sk.muted else sk.fg
                    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).let { if (q) it.background(Brush.horizontalGradient(listOf(Color(0x2919E38A), Color.Transparent))) else it }.padding(horizontal = 8.dp, vertical = 9.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(a, color = col, fontSize = if (hd) 12.sp else 14.sp, fontWeight = if (hd) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.width(22.dp))
                        Text(b, color = if (mine) C.accent else col, fontSize = if (hd) 12.sp else 14.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                        Text(c, color = col, fontSize = if (hd) 12.sp else 14.sp, fontWeight = if (hd) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.width(30.dp))
                        Text(d, color = col, fontSize = if (hd) 12.sp else 14.sp, fontWeight = if (hd) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.width(62.dp))
                        Text(e, color = col, fontSize = if (hd) 12.sp else 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.End, modifier = Modifier.width(34.dp))
                    }
                }
                R("#", "Mánager", "PJ", "G-E-P", "Pts", true)
                g.rows.forEachIndexed { i, r ->
                    Box(Modifier.fillMaxWidth().height(1.dp).background(sk.line))
                    val q = G.done && i < (if (copaGN(n) == 1) copaQ(n) else 2)
                    R((i + 1).toString(), copaName(r.u), r.pj.toString(), "${r.g}-${r.e}-${r.p}", r.pts.toString(), false, r.u == me, q)
                }
            }
        }
        val dl = g.days.filter { it.ties.isNotEmpty() }
        var lastP = -1; dl.forEachIndexed { i, d -> if (d.ties.any { it.pa != null }) lastP = i }
        Gap(8)
        CPanel(sk) {
            dl.forEachIndexed { i, d ->
                var open by remember(d.r) { mutableStateOf(i == lastP) }
                if (i > 0) Box(Modifier.fillMaxWidth().height(1.dp).background(sk.line))
                Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 14.dp, vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Jornada " + (if (d.r > 0) d.r.toString() else "–"), fontWeight = FontWeight.Bold, color = if (sk.cl) ClHd else C.fg)
                    Text(" (partido " + (i + 1) + " de grupo)", fontSize = 12.sp, color = sk.muted, modifier = Modifier.weight(1f))
                    Text(if (open) "▴" else "▾", color = sk.muted)
                }
                if (open) d.ties.forEachIndexed { k, t -> TieRow(t, sk, false) }
            }
        }
    }
}

@Composable
private fun ClBracket(br: Bracket) { UiState.ver;
    val R = br.rounds; val k = R.size; if (k == 0) return
    val me = S.user?.uid
    fun short(x: CRound) = x.stage.replace(" de final", "").replace("Ronda de ", "R")
    @Composable
    fun Tile(t: Tie) { UiState.ver;
        @Composable
        fun Rw(u: String?, sc: Int?, win: Boolean) { UiState.ver;
            val txt = if (u == TBD) "Por decidir" else if (u == null) "—" else copaName(u)
            Row(Modifier.fillMaxWidth().let { if (win) it.background(Brush.horizontalGradient(listOf(Color(0xFF2A52D0), Color(0xFF4A78F0)))) else it }.padding(horizontal = 7.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(txt, color = if (win) Color.White else Color(0xFFC9DBFF), fontSize = 11.5.sp, fontWeight = if (win) FontWeight.ExtraBold else FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textDecoration = if (u == me) TextDecoration.Underline else null, fontStyle = if (u == TBD || u == null) FontStyle.Italic else FontStyle.Normal, modifier = Modifier.weight(1f))
                if (sc != null) Text(sc.toString(), color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        val r = RoundedCornerShape(8.dp)
        Column(Modifier.fillMaxWidth().clip(r).background(Color(0xFF0D1F7A)).border(1.dp, Color(0x7396B9FF), r)) {
            if (t.bye) { val w = if (t.a == null) t.b else t.a; Rw(w, null, true) }
            else { Rw(t.a, t.pa, t.w != TBD && t.w == t.a); Rw(t.b, t.pb, t.w != TBD && t.w == t.b) }
        }
    }
    @Composable
    fun Col(i: Int, left: Boolean) { UiState.ver;
        val T = R[i].ties; val h = (T.size + 1) / 2; val L = if (left) T.take(h) else T.drop(h)
        Column(Modifier.width(100.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(short(R[i]).uppercase(), color = Color(0xFF8FB0F5), fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp, modifier = Modifier.padding(bottom = 8.dp))
            Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.SpaceAround) { for (t in L) Tile(t) }
        }
    }
    val sc = rememberScrollState()
    LaunchedEffect(sc.maxValue) { if (sc.maxValue > 0 && sc.value == 0) sc.scrollTo(sc.maxValue / 2) }
    Row(Modifier.fillMaxWidth().horizontalScroll(sc).height(IntrinsicSize.Min).padding(vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        for (i in 0 until k - 1) Col(i, true)
        val F = R[k - 1]; val ft = F.ties.firstOrNull()
        Column(Modifier.width(116.dp).fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(F.stage.uppercase(), color = Color(0xFF8FB0F5), fontSize = 10.5.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 1.4.sp, modifier = Modifier.padding(bottom = 8.dp))
            Column(Modifier.fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
                Text("⭐", fontSize = 40.sp)
                if (ft != null) Tile(ft)
                if (br.champ != null) Text(copaName(br.champ), color = Color(0xFFFFE27A), fontWeight = FontWeight.ExtraBold, fontSize = 13.sp, textAlign = TextAlign.Center)
                else Text("Final · " + copaJ(F), color = ClSub, fontSize = 11.sp, textAlign = TextAlign.Center)
            }
        }
        for (i in k - 2 downTo 0) Col(i, false)
    }
}

@Composable
private fun CopaHow(c: Map<String, Any?>?, sk: CopaSkin, br: Bracket?) { UiState.ver;
    val cl = sk.cl
    var open by remember { mutableStateOf(!cl && (c == null || !copaDrawn(c) || br == null || br.rounds.none { it.state == "done" })) }
    val items = if (cl) listOfNotNull(
        "Es la competición más grande de la liga, aparte de la clasificación y de la Copa. No cambia tus puntos.",
        if (copaFmt(c) == "groups") "Fase de grupos: todos contra todos en grupos. Ganas 3 puntos, empatas 1 y pierdes 0, según los puntos de la jornada. Pasan los dos primeros de cada grupo." else "Eliminatoria directa: pierdes y estás fuera.",
        if (copaLegs(c) == 2) "Ida y vuelta: cada cruce se juega en dos jornadas y se suman los puntos." else "Cada cruce se juega en una sola jornada.",
        "Gana quien más puntos sume con su alineación (el capitán cuenta doble). Deja tu alineación guardada antes de cada jornada.",
        "Si empatáis, pasa quien vaya mejor en la clasificación general.",
        "Premio: el campeón empieza la próxima temporada con +" + (if (c != null) fmt(copaPrize(c)) else "") + " extra y lleva el distintivo ⭐ Campeón de Champions toda la temporada siguiente en cualquier liga."
    ) else listOfNotNull(
        "Es una competición entre los mánagers de la liga, como la Copa del Rey. Va aparte de la clasificación: no cambia tus puntos.",
        if (copaFmt(c) == "groups") "Fase de grupos: los mánagers se reparten en grupos al azar y todos juegan contra todos, una vez. Cada partido se decide por los puntos de la jornada: ganas 3, empatas 1 y pierdes 0. Pasan los dos primeros de cada grupo (si es un solo grupo grande, los cuatro primeros). Si hay empate en la tabla, decide la diferencia de puntos y luego los puntos a favor." else null,
        if (copaFmt(c) == "groups") "Después: eliminatoria directa entre los clasificados hasta la final." else null,
        "Cada ronda se juega en jornadas de LaLiga que ha elegido el administrador. Gana quien más puntos sume con su alineación (el capitán cuenta doble).",
        if (copaLegs(c) == 2) "Ida y vuelta: cada cruce se juega en dos jornadas y se suman los puntos de las dos. Pasa quien tenga más puntos en total." else "Cada cruce se juega en una sola jornada.",
        "Para jugar solo tienes que dejar tu alineación guardada antes de que empiece cada jornada. Sin alineación, sumas 0.",
        "Si empatáis, pasa quien vaya mejor en la clasificación general.",
        if (copaFmt(c) == "groups") null else "Si no salen cruces exactos, algunos mánagers pasan de ronda sin jugar en la primera.",
        "Quien gane la final es el campeón: se lleva la medalla 🏆 y sale en la portada de La Gaceta Helios.",
        "Premio: el campeón empieza la próxima temporada con +" + fmt(copaPrize(c)) + " extra de presupuesto (lo fija el administrador) y lleva el distintivo 🏆 Campeón de Copa durante toda la temporada siguiente, en cualquier liga en la que juegue.",
        "Entran los mánagers que estén en la liga cuando se hace el sorteo."
    )
    Gap(14)
    CPanel(sk) {
        Row(Modifier.fillMaxWidth().clickable { open = !open }.padding(horizontal = 14.dp, vertical = 14.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(if (cl) "Cómo funciona la Champions" else "Cómo funciona la Copa", fontWeight = FontWeight.Bold, color = if (cl) ClHd else C.fg, modifier = Modifier.weight(1f))
            Text(if (open) "▴" else "▾", color = sk.muted)
        }
        if (open) Column(Modifier.padding(start = 14.dp, end = 14.dp, bottom = 14.dp)) {
            items.forEachIndexed { i, t -> Row(Modifier.padding(top = 6.dp)) { Text("${i + 1}. ", color = sk.muted, fontSize = 14.sp); Text(t, color = sk.fg, fontSize = 14.sp, lineHeight = 20.sp) } }
        }
    }
}

// ---------- administración en Ajustes ----------
@Composable
fun CopaAdmin() { UiState.ver;
    if (!S.lg.admin || !REAL) return
    withCmp("copa") { CopaAdminOne("copa") }
    withCmp("cl") { CopaAdminOne("cl") }
}
@Suppress("UNCHECKED_CAST")
private fun cfgMut(k: String): MutableMap<String, Any?>? { val c = S.rules[k] as? Map<String, Any?> ?: return null; val m = LinkedHashMap(c); S.rules[k] = m; return m }

@Composable
private fun CopaAdminOne(k: String) { UiState.ver;
    val cl = k == "cl"; val Cn = if (cl) "Champions" else "Copa"; val la = if (cl) "la Champions" else "la Copa"
    val c = S.rules[k] as? Map<String, Any?>; val on = c != null && truthy(c["on"]); val n = S.rv.size + 1
    val legs = copaLegs(c); val need = withCmp(k) { copaTotal(n, c) }; val drawn = copaDrawn(c)
    H3(if (cl) "Champions entre mánagers" else "Copa entre mánagers")
    Panel {
        SetRow("Jugar $la", if (cl) "La competición por excelencia: grupos y eliminatorias, con pantalla y cuadro propios. Gana quien más puntos haga en las jornadas de LaLiga que elijas. Es independiente de la clasificación." else "Eliminatorias entre los mánagers, como la Copa del Rey. Gana quien más puntos haga en las jornadas de LaLiga que elijas. Es independiente de la clasificación.", last = !on) {
            Sw(on) {
                val keep = c?.get("champ")
                if (on) {
                    val off = { S.rules[k] = if (keep != null) linkedMapOf("on" to false, "champ" to keep) else null; Cloud.rulesChanged(); render() }
                    if (drawn) Ui.confirm((if (cl) "La Champions" else "La Copa") + " ya está sorteada. Si la apagas se borra el cuadro. ¿Seguro?") { off() } else off()
                } else {
                    S.rules[k] = linkedMapOf("on" to true, "fmt" to "groups", "legs" to 2L, "rounds" to emptyList<Long>(), "uids" to null, "seed" to 0L, "prize" to (if (cl) 30L else 20L), "champ" to keep)
                    Cloud.rulesChanged(); render()
                }
            }
        }
        if (on && !drawn) {
            val sel = listOf0(c!!["rounds"]).map { numD(it).toInt() }
            Column(Modifier.padding(vertical = 12.dp)) {
                Text("Tipo de $Cn", fontWeight = FontWeight.Bold, color = C.fg)
                Small((if (copaFmt(c) == "groups") (if (n >= 12) "Con $n mánagers: 4 grupos y los dos primeros pasan a cuartos." else if (n >= 6) "Con $n mánagers: 2 grupos (todos contra todos) y los dos primeros de cada uno pasan a semifinales." else "Con $n mánagers: un solo grupo y pasan a la fase final " + copaQ(n) + ".") else "Eliminatoria directa: pierdes y estás fuera.") + " Los grupos dan muchos más partidos a todos.", modifier = Modifier.padding(top = 3.dp, bottom = 6.dp))
                Seg(listOf("groups" to "Grupos + eliminatoria", "ko" to "Eliminatoria directa"), copaFmt(c), fit = "fit") { f ->
                    val m = cfgMut(k) ?: return@Seg; m["fmt"] = f; m["rounds"] = listOf0(m["rounds"]).take(withCmp(k) { copaTotal(n, m) }); Cloud.rulesChanged(); render()
                }
            }
            Hr()
            Column(Modifier.padding(vertical = 12.dp)) {
                Text("Formato de las eliminatorias", fontWeight = FontWeight.Bold, color = C.fg)
                Small("Con ida y vuelta hay el doble de partidos: cada cruce se juega en dos jornadas y se suman los puntos.", modifier = Modifier.padding(top = 3.dp, bottom = 6.dp))
                Seg(listOf("1" to "Un partido", "2" to "Ida y vuelta"), legs.toString(), fit = "fit") { v ->
                    val m = cfgMut(k) ?: return@Seg; m["legs"] = if (v == "2") 2L else 1L; m["rounds"] = listOf0(m["rounds"]).take(withCmp(k) { copaTotal(n, m) }); Cloud.rulesChanged(); render()
                }
            }
            Hr()
            Column(Modifier.padding(vertical = 12.dp)) {
                Text("Jornadas de $la", fontWeight = FontWeight.Bold, color = C.fg)
                val kor = withCmp(k) { copaKOr(n, c) }
                Small("Con $n mánagers hacen falta $need jornada" + (if (need > 1) "s" else "") + " (" + (if (copaFmt(c) == "groups") copaGM(n).toString() + " de grupos + " else "") + kor + (if (kor > 1) " rondas" else " ronda") + " de eliminatoria" + (if (legs == 2) ", ida y vuelta" else "") + "). Elige cada una de LaLiga, en orden: las primeras son de grupos. Llevas " + sel.size + " de " + need + "." + (if (legs == 2) " Cada dos seguidas de las que elijas forman una ronda." else ""), modifier = Modifier.padding(top = 3.dp, bottom = 6.dp))
                JBar(((CUR + 1)..38).map { Triple(it, if (sel.contains(it)) "✓" else "", true) }, -1, live = { false }) { r ->
                    val m = cfgMut(k) ?: return@JBar; val a = listOf0(m["rounds"]).map { numD(it).toInt() }.toMutableList()
                    if (a.contains(r)) a.remove(r) else { if (a.size >= need) { toast("Ya has elegido las $need jornadas necesarias"); return@JBar }; a.add(r) }
                    m["rounds"] = a.sorted().map { it.toLong() }; Cloud.rulesChanged(); render()
                }
            }
            Hr()
            Column(Modifier.padding(vertical = 12.dp)) {
                Btn("Sortear $la", "primary", full = true, enabled = n >= 2 && sel.size == need, modifier = Modifier.padding(top = 0.dp)) {
                    val m = cfgMut(k) ?: return@Btn
                    if (n < 2 || listOf0(m["rounds"]).size != need) return@Btn
                    m["uids"] = listOf(S.user!!.uid) + S.rv.map { it.uid }; m["seed"] = (Math.floor(Math.random() * 2147483646) + 1).toLong()
                    Cloud.rulesChanged(); toast(if (cl) "Champions sorteada" else "Copa sorteada"); copaOpen(k)
                }
                Small(if (n < 2) "Hace falta al menos un amigo en la liga." else "Al sortear entran los $n mánagers actuales y los cruces se reparten al azar. Ya no se podrán cambiar las jornadas.", modifier = Modifier.padding(top = 8.dp))
            }
        } else if (on && drawn) {
            Column(Modifier.padding(vertical = 12.dp)) {
                Text("$Cn sorteada" + (if (legs == 2) " · ida y vuelta" else ""), fontWeight = FontWeight.Bold, color = C.fg)
                Small("Jornadas: " + listOf0(c!!["rounds"]).map { numD(it).toInt() }.sorted().joinToString(", ") { "J$it" } + ". Los cruces se calculan solos con los puntos de cada jornada. Para cancelarla, apaga el interruptor.", modifier = Modifier.padding(top = 3.dp, bottom = 8.dp))
                Btn("Ver cuadro", sm = true) { copaOpen(k) }
            }
        }
        if (on) {
            Hr()
            Column(Modifier.padding(vertical = 12.dp)) {
                val pz = withCmp(k) { copaPrize(c) }
                Text("Premio del campeón", fontWeight = FontWeight.Bold, color = C.fg)
                Small("Dinero extra que tendrá el campeón al empezar la próxima temporada (cuando reinicies la liga). Además lleva el distintivo " + (if (cl) "⭐" else "🏆") + " durante toda la temporada siguiente en cualquier liga.", modifier = Modifier.padding(top = 3.dp, bottom = 8.dp))
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Btn("−5 M", sm = true) { val m = cfgMut(k) ?: return@Btn; m["prize"] = jsNum(maxOf(0.0, minOf(500.0, pz - 5))); Cloud.rulesChanged(); render() }
                    Text("+" + fmt(pz), fontWeight = FontWeight.Bold, color = C.fg)
                    Btn("+5 M", sm = true) { val m = cfgMut(k) ?: return@Btn; m["prize"] = jsNum(maxOf(0.0, minOf(500.0, pz + 5))); Cloud.rulesChanged(); render() }
                }
            }
        }
    }
}
