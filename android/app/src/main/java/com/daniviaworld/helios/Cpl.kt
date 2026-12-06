package com.daniviaworld.helios

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.ui.graphics.Color
import androidx.compose.animation.core.*
import androidx.compose.runtime.getValue
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Latido 0→1→0 cada 1,6 s; quieto (1) si las animaciones están apagadas. */
@Composable
private fun cplBeat(): Float {
    if (!Fx.on) return 1f
    val t = rememberInfiniteTransition(label = "cplred")
    val v by t.animateFloat(0f, 1f, infiniteRepeatable(tween(800, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "cplred")
    return v
}

/* Marcador flotante de tu cruce de Copa / Champions en directo (cplUpdate de la web). */

fun cplCount(): Int = try { cplTies().size } catch (e: Exception) { 0 }

@Composable
fun CplFloat(modifier: Modifier) {
    UiState.ver
    if (!(S.authReady && S.user != null && REAL && S.lg.id != null)) return
    val it = remember(UiState.ver) { try { cplTies() } catch (e: Exception) { emptyList() } }
    if (it.isEmpty()) return
    val two = it.size > 1
    Column(modifier.fillMaxWidth().padding(horizontal = 10.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (h in it) {
            val r = RoundedCornerShape(18.dp)
            val cl = h.k == "cl"
            // Champions: borde rojo que late al ritmo del punto «en directo» (cplred de la web, 1,6 s)
            val f = if (cl) cplBeat() else 0f
            val red = Color(0xFFFF3B4E)
            Column(Modifier.widthIn(max = 460.dp).fillMaxWidth()
                .then(if (cl) Modifier.drawBehind {
                    val g = (2f + 6f * f).dp.toPx(); val cr = 18.dp.toPx()
                    drawRoundRect(red.copy(alpha = .10f + .22f * f), topLeft = Offset(-g, -g), size = Size(size.width + 2 * g, size.height + 2 * g), cornerRadius = CornerRadius(cr + g, cr + g))
                } else Modifier)
                .shadow(13.dp, r).clip(r).background(C.glass).border(if (cl) 1.5.dp else 1.dp, if (cl) red.copy(alpha = .5f + .5f * f) else C.glassLine, r)
                .clickable { Ui.duelK = h.k }.padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 7.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(Modifier.width(84.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Box(Modifier.size(8.dp).clip(CircleShape).background(C.hot))
                        Text(h.t, color = C.muted, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    Text("Tú", modifier = Modifier.weight(1f), textAlign = TextAlign.End, maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (h.l >= h.r) C.fg else C.muted)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(h.l.toString(), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, color = C.fg)
                        Text("–", color = C.muted, fontSize = 20.sp, modifier = Modifier.padding(horizontal = 4.dp))
                        Text(h.r.toString(), fontFamily = Display, fontWeight = FontWeight.ExtraBold, fontSize = 24.sp, color = C.fg)
                    }
                    Text(h.n, modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = if (h.r >= h.l) C.fg else C.muted)
                }
                if (!two) Text((if (h.st.isNotEmpty()) "🏟️ " + h.st + " · " else "") + h.x, color = C.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth().padding(top = 3.dp))
            }
        }
    }
}
