package com.daniviaworld.helios

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
            Column(Modifier.widthIn(max = 460.dp).fillMaxWidth().shadow(13.dp, r).clip(r).background(C.glass).border(1.dp, C.glassLine, r)
                .clickable { copaOpen(if (h.t == "Champions") "cl" else "copa") }.padding(start = 14.dp, end = 14.dp, top = 8.dp, bottom = 7.dp)) {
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
                if (!two) Text(h.x, color = C.muted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center, modifier = Modifier.fillMaxWidth().padding(top = 3.dp))
            }
        }
    }
}
