package com.daniviaworld.helios

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/* Piezas de jugador compartidas: cromo del campo, tarjeta de plantilla, forma, bajas. */

val FcG = Color(0xFF1FAA59); val FcY = Color(0xFFE0B400); val FcR = Color(0xFFD6453D)

@Composable
fun FormChips(id: Int) { UiState.ver;
    val last = roundsDone().takeLast(5); val j = P[id].jp
    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        for (r in last) {
            val v = j[r]
            val (bg, fg) = when { v == null -> Pair(C.surface2, C.muted); v > 0 -> Pair(FcG, Color.White); v < 0 -> Pair(FcR, Color.White); else -> Pair(FcY, Color(0xFF1B1B1B)) }
            Text(v?.toString() ?: "–", color = fg, fontSize = 12.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(min = 26.dp).height(22.dp).clip(RoundedCornerShape(4.dp)).background(bg).padding(horizontal = 3.dp, vertical = 3.dp))
        }
    }
}

/** Marca de baja: cruz roja (lesión) y tarjeta roja (sanción). */
@Composable
fun AvailBadge(id: Int) { UiState.ver;
    val v = availOf(id) ?: return
    Row(Modifier.padding(start = 6.dp), horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.CenterVertically) {
        if (v.inj != null) Box(Modifier.size(16.dp).clip(CircleShape).background(Color(0xFFE5484D)), contentAlignment = Alignment.Center) { Text("+", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, lineHeight = 13.sp) }
        if (v.sus != null) Box(Modifier.size(11.dp, 15.dp).clip(RoundedCornerShape(2.dp)).background(Color(0xFFE5484D)))
    }
}

@Composable
fun Coin(v: Double) { UiState.ver;
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.size(20.dp).clip(CircleShape).background(C.gold), contentAlignment = Alignment.Center) { Text("€", color = Color(0xFF1B1400), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold) }
        Text(eur(v), color = C.accentText, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}
@Composable
fun LockRow(t: String, locked: Boolean) { UiState.ver;
    val col = if (locked) C.hot else C.good
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(7.dp)) {
        Box(Modifier.size(20.dp).clip(CircleShape).background(col), contentAlignment = Alignment.Center) {
            Canvas(Modifier.size(13.dp)) {
                val s = size.width / 24f; val st = Stroke(2.4f * s, cap = StrokeCap.Round)
                drawRoundRect(Color.White, topLeft = Offset(5 * s, 11 * s), size = androidx.compose.ui.geometry.Size(14 * s, 9 * s), cornerRadius = androidx.compose.ui.geometry.CornerRadius(2 * s), style = st)
                val p = Path().apply { moveTo(8 * s, 11 * s); lineTo(8 * s, 8 * s); cubicTo(8 * s, 3 * s, 15 * s, 3 * s, if (locked) 16 * s else 15.5f * s, if (locked) 8 * s else 6 * s); if (locked) lineTo(16 * s, 11 * s) }
                drawPath(p, Color.White, style = st)
            }
        }
        Text(t, color = col, fontWeight = FontWeight.Bold, fontSize = 16.sp)
    }
}

private val TriShape = GenericShape { s, _ -> moveTo(0f, 0f); lineTo(s.width, 0f); lineTo(0f, s.height); close() }

/** Cromo del campo (slot de la web). pt != null: muestra puntos (vista de jornada). */
@Composable
fun Slot(pos: String, id: Int?, pt: Int? = null, capX: Boolean? = null, dim: Boolean = false, hl: Boolean = false, showRival: Boolean = true, onClick: (() -> Unit)? = null) { UiState.ver;
    val show = pt != null
    val w = 68.dp
    Column(Modifier.width(w).let { if (onClick != null) it.clickable { onClick() } else it }, horizontalAlignment = Alignment.CenterHorizontally) {
        if (id == null) {
            val sh = RoundedCornerShape(topStart = 15.dp, topEnd = 15.dp)
            Box(Modifier.size(68.dp, 80.dp).clip(sh).background(Color.White.copy(alpha = 0.1f)).border(2.dp, Color.White.copy(alpha = 0.6f), sh), contentAlignment = Alignment.Center) {
                if (!show) Text("+", color = Color.White, fontSize = 28.sp)
            }
        } else {
            val p = P[id]
            Box(Modifier.size(68.dp, 80.dp).let { if (hl) it.border(2.5.dp, Color(0xFFFFD23F), RoundedCornerShape(17.dp)) else it }) {
                Ph(id, "lg", Modifier.let { if (dim) it.background(Color.Transparent) else it })
                Box(Modifier.align(Alignment.TopEnd).padding(3.dp)) { Crest(p.t, 18.dp) }
                if (show) {
                    val bg = if (pt!! > 0) FcG else if (pt < 0) FcR else FcY
                    Box(Modifier.size(46.dp).clip(TriShape).background(bg)) { Text(pt.toString(), color = if (pt == 0) Color(0xFF1B1B1B) else Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, modifier = Modifier.padding(start = 6.dp, top = 4.dp)) }
                }
                if (pos != p.p) Text((if (POS.indexOf(pos) > POS.indexOf(p.p)) "↑ " else "↓ ") + lab(pos), color = C.hotInk, fontSize = 9.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.align(Alignment.BottomStart).padding(3.dp).clip(RoundedCornerShape(4.dp)).background(C.hot).padding(horizontal = 4.dp, vertical = 2.dp))
                Box(Modifier.align(if (show) Alignment.BottomEnd else Alignment.TopStart).padding(3.dp)) {
                    Text(lab(p.p), color = if (p.p == "POR") Color(0xFF2A1B00) else Color.White, fontSize = 9.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.clip(RoundedCornerShape(6.dp)).background(posColor(p.p)).padding(horizontal = 4.dp, vertical = 2.dp))
                }
                if (capX ?: isCap(id)) Box(Modifier.align(Alignment.TopEnd).padding(top = 26.dp, end = 4.dp).size(19.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(Color(0xFFFF3D57)), contentAlignment = Alignment.Center) { Text("C", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold) }
                if (!show) Box(Modifier.align(Alignment.TopStart).padding(top = 20.dp, start = 1.dp)) { AvailBadge(id) }
                if (!show && showRival) { val r = rivalOf(p.t); if (r.isNotEmpty()) Text(r, color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, maxLines = 1, modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Color(0xE0070E2C))) }
            }
        }
        val sh = RoundedCornerShape(bottomStart = 15.dp, bottomEnd = 15.dp)
        Column(Modifier.width(w).clip(sh).background(Brush.verticalGradient(listOf(Color(0xFF18236A), Color(0xFF090E34))))) {
            Box(Modifier.fillMaxWidth().height(2.dp).background(Color(0xFFFFD23F)))
            Text(if (id == null) lab(pos) else shortN(P[id].n), color = Color.White, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(start = 3.dp, end = 3.dp, top = 3.dp, bottom = 6.dp))
        }
    }
}

/** Campo verde con franjas. */
@Composable
fun Pitch(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) { UiState.ver;
    val r = RoundedCornerShape(16.dp)
    Box(modifier.fillMaxWidth().clip(r)) {
        Canvas(Modifier.matchParentSize()) {
            val band = 56.dp.toPx(); var y = 0f; var i = 0
            while (y < size.height) { drawRect(if (i % 2 == 0) PitchA else PitchB, topLeft = Offset(0f, y), size = androidx.compose.ui.geometry.Size(size.width, band)); y += band; i++ }
            val m = 8.dp.toPx()
            drawRoundRect(Color.White.copy(alpha = 0.46f), topLeft = Offset(m, m), size = androidx.compose.ui.geometry.Size(size.width - 2 * m, size.height - 2 * m), cornerRadius = androidx.compose.ui.geometry.CornerRadius(16.dp.toPx()), style = Stroke(1.5.dp.toPx()))
            drawLine(Color.White.copy(alpha = 0.2f), Offset(m, size.height / 2), Offset(size.width - m, size.height / 2), 1.5.dp.toPx())
        }
        Column(Modifier.fillMaxWidth().padding(start = 6.dp, end = 6.dp, top = 18.dp, bottom = 14.dp), verticalArrangement = Arrangement.spacedBy(18.dp), content = content)
    }
}
@Composable
fun PitchRow(content: @Composable RowScope.() -> Unit) = Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceAround, content = content)

/** Burbujas de jornada (.jbar/.jb). */
@Composable
fun JBar(items: List<Triple<Int, String, Boolean>>, sel: Int, live: (Int) -> Boolean = { false }, modifier: Modifier = Modifier, onSel: (Int) -> Unit) { UiState.ver;
    Row(modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(start = 2.dp, end = 2.dp, top = 4.dp, bottom = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        for ((r, v, on) in items) {
            val isSel = r == sel
            Column(Modifier.size(60.dp).clip(CircleShape).background(if (isSel) Brush.linearGradient(listOf(Color(0xFF19E38A), Color(0xFF0CA865))) else Brush.linearGradient(listOf(C.surface2, C.surface2)))
                .border(1.dp, if (isSel) Color.Transparent else C.line, CircleShape).clickable { onSel(r) }.let { if (!on) it.background(Color.Transparent) else it },
                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                val fg = if (isSel) Color(0xFF04281B) else C.fg.copy(alpha = if (on) 1f else 0.55f)
                Text("J$r" + (if (live(r)) " ●" else ""), fontSize = 12.sp, fontWeight = FontWeight.Bold, color = if (live(r) && !isSel) Color(0xFFE5484D) else fg)
                Text(v, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, color = fg)
            }
        }
    }
}

/** Fila de jugador (prow de la web). */
@Composable
fun PlayerRow(id: Int, right: @Composable () -> Unit, extra: (@Composable () -> Unit)? = null, last: Boolean = false, onClick: () -> Unit = { sheetPlayer(id) }) { UiState.ver;
    val p = P[id]
    Prow(onClick, { Ph(id) }, { Row(verticalAlignment = Alignment.CenterVertically) { PName(p.n, Modifier); AvailBadge(id) } },
        { Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) { Crest(p.t, 14.dp); Small(p.t, size = 12.5.sp); PosChip(p.p); extra?.invoke() } }, right, last)
}
@Composable fun PName(t: String, m: Modifier) = Text(t, fontWeight = FontWeight.SemiBold, color = C.fg, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 15.sp, modifier = m.widthIn(max = 200.dp))
@Composable
fun ValRight(id: Int) { UiState.ver;
    val c = dayChg(id)
    Text(fmt(VAL[id]), fontWeight = FontWeight.SemiBold, color = C.fg, fontSize = 15.sp)
    Text(pct(c), fontSize = 12.sp, color = if (c >= 0) C.good else C.bad, fontWeight = FontWeight.SemiBold)
}

/** Tarjeta de plantilla (squadCard). rvm != null: jugador de un rival (con botones de oferta). */
@Composable
fun SquadCard(id: Int, listed: Boolean, rvm: Rv?) { UiState.ver;
    val p = P[id]; val j = p.jp; val n = j.size; val avg = if (n > 0) p.pts.toDouble() / n else 0.0
    val pm = rvm?.pm ?: S.pm; val pu = protIn(pm, id); val locked = pu > now(); val clOn = rb("clause")
    val r = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp)
    Column(Modifier.padding(top = 10.dp)) {
        Row(Modifier.fillMaxWidth().clip(r).background(C.surface).border(1.dp, C.line, r).clickable { sheetPlayer(id) }.padding(10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Ph(id, "xl")
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) { Text(p.n, fontWeight = FontWeight.Bold, fontSize = 16.sp, color = C.fg, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, false)); AvailBadge(id) }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Crest(p.t, 16.dp); PosChip(p.p)
                    if (rvm == null && S.role[id] != null && S.role[id] != p.p) Tag("Juega de " + lab(S.role[id]!!), "warn")
                    if (rvm == null) loanIn(id)?.let { Tag("Cedido · vuelve " + fmtD(numL(it["u"]) ?: 0L), "warn") }
                    if (listed) Tag("En venta", "warn")
                    if (rvm == null && isCap(id)) Tag("Capitán", "ok")
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Coin(VAL[id])
                    if (clOn) {
                        if (locked) { LockRow(leftTxt(pu), true); if (rvm == null) LockRow(eur(clauseIn(pm, id)), false) }
                        else LockRow(eur(clauseIn(pm, id)), false)
                    }
                }
                FormChips(id)
            }
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Small("PUNTOS", size = 10.sp, weight = FontWeight.Bold); Big(p.pts.toString(), 22.sp)
                Small("MEDIA", size = 10.sp, weight = FontWeight.Bold); Text(if (n > 0) num(avg, 2) else "–", color = C.fg, fontSize = 14.sp)
            }
        }
        val rb = RoundedCornerShape(bottomStart = 14.dp, bottomEnd = 14.dp)
        Row(Modifier.fillMaxWidth().clip(rb).background(C.surface).border(1.dp, C.line, rb).padding(horizontal = 10.dp, vertical = 8.dp).horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End), verticalAlignment = Alignment.CenterVertically) {
            if (rvm != null) {
                Btn("Hacer oferta", sm = true) { sheetOffer(id) }
                Btn("Intercambio", sm = true) { sheetSwap(id) }
                Btn("Cesión", sm = true) { sheetLoan(id) }
                if (clOn) Btn(if (locked) "Protegido · " + leftTxt(pu) else "Pagar cláusula", "primary", sm = true, enabled = !locked) { sheetClause(id) }
            } else {
                val li = loanIn(id)
                if (li != null) Small("Cedido por " + admName(li["f"]?.toString()) + " hasta el " + fmtD(numL(li["u"]) ?: 0L), modifier = Modifier.padding(vertical = 6.dp, horizontal = 2.dp))
                else Btn("Acciones", sm = true) { sheetOwnAct(id) }
            }
        }
    }
}
fun admName(uid: String?): String = if (uid == S.user?.uid) (S.user?.name ?: "Tú") else S.rv.firstOrNull { it.uid == uid }?.n ?: "Mánager"
