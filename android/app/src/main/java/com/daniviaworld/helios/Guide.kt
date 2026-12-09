package com.daniviaworld.helios

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** «Cómo se juega» (guideHtml de la web): ocho capítulos plegables con el mismo texto que la web. */
sealed class GB
class GP(val t: String) : GB()
class GT(val rows: List<Pair<String, String>>) : GB()
class GuideCh(val e: String, val t: String, val s: String, val b: List<GB>)

val GUIDE = listOf(
    GuideCh("⚽", "Tu equipo", "Plantilla, alineación y capitán", listOf(
        GP("Tienes una plantilla de jugadores reales de LaLiga: de 11 a 26 jugadores entre porteros, defensas, centrocampistas y delanteros, más un entrenador."),
        GP("En Equipo eliges la formación y tu once. Ordena el banquillo: si un titular no juega, entra el primer suplente de su posición."),
        GP("Cada jugador juega solo en su posición. El entrenador suma por el resultado de su equipo: 5 puntos si gana, 2 si empata y 0 si pierde."),
        GP("Si tu liga tiene capitán, el jugador que elijas suma el doble."))),
    GuideCh("🔒", "La jornada", "Cuándo se congela tu once", listOf(
        GP("Cuando empieza el primer partido de la jornada, tu once se congela: es el que puntúa. Lo que cambies después vale para la jornada siguiente."),
        GP("Si un equipo adelanta su partido, el once se congela antes de ese primer partido adelantado y esos puntos cuentan en su jornada oficial."),
        GP("Ojo: si al empezar la jornada tienes saldo negativo o menos de 11 jugadores alineados, no puntúas."))),
    GuideCh("📊", "Puntos", "Qué suma y qué resta cada jugador", listOf(
        GP("Los puntos se ven en directo mientras se juega y son definitivos al acabar cada partido."),
        GT(listOf("Minutos jugados: menos de 60 / 60 o más" to "+1 / +2", "Gol de portero o defensa" to "+6", "Gol de centrocampista" to "+5", "Gol de delantero" to "+4", "Asistencia de gol / sin gol" to "+3 / +1", "Portería a cero: POR / DEF / MED / DEL" to "+4 / +3 / +2 / +1", "Penalti parado / provocado" to "+5 / +2", "Penalti fallado / cometido" to "−2 / −2", "Goles en contra, cada 2 (POR y DEF / MED y DEL)" to "−2 / −1", "Amarilla / segunda amarilla / roja" to "−1 / −1 / −3", "Paradas, tiros a puerta, regates y balones al área" to "+1 cada 2", "Balones recuperados / despejes" to "+1 cada 5 / cada 3", "Posesiones perdidas" to "−1 cada 8, 10 o 12", "Nota del partido" to "0 a 4")),
        GP("Desde la jornada 16 se puntúa con las reglas de LaLiga Fantasy. La nota del partido (0 a 4) sale de las estadísticas avanzadas: duelos, pases, ocasiones, paradas, faltas y errores. Pulsa una jornada en la ficha de un jugador para ver su desglose."))),
    GuideCh("🛒", "Mercado", "Pujas, ventas y ofertas", listOf(
        GP("Cada día hay un mercado de 24 horas con jugadores libres y los que otros mánagers ponen a la venta. Pujas en secreto: al cierre gana la puja más alta que se pueda pagar."),
        GP("Si pujas por un jugador de otro mánager, no lo fichas directamente: le llega una oferta y él decide si la acepta."),
        GP("Si pones un jugador a la venta, la liga te hace ofertas al cerrar el mercado y tú eliges si aceptas. Si lo vendes a la liga al momento, solo te paga la mitad de su valor. No puedes pedir más del 125 % de su valor ni quedarte con menos de 11 jugadores."),
        GP("Puedes gastar algo más de tu saldo (endeudarte) hasta el límite que fije el administrador, pero recuerda: con saldo negativo no puntúas."))),
    GuideCh("💰", "Dinero y valor", "Primas y cómo cambian los precios", listOf(
        GP("Cada jornada cobras una prima por tus puntos y otra por cada jugador tuyo que entre en el 11 ideal. Las cantidades las fija el administrador."),
        GP("Después de cada jornada, el valor de los jugadores que han jugado cambia según sus puntos:"),
        GT(listOf("19 puntos o más" to "+10 %", "De 12 a 18" to "+6 %", "De 8 a 11" to "+3 %", "De 3 a 7" to "igual", "De −2 a 2" to "−3 %", "−3 o menos" to "−6 %")))),
    GuideCh("🔐", "Cláusulas", "Clausulazos, blindaje y protección", listOf(
        GP("Cada jugador tiene una cláusula. Si alguien la paga, se lo lleva sin preguntarte: es un clausulazo. Al fichar a un jugador, su cláusula queda en lo que pagaste; si su valor de mercado la supera, sube sola. Los que aún no ha fichado nadie empiezan con su valor por el multiplicador de la liga. Puedes subirla pagando la diferencia."),
        GP("Puedes hacer 2 blindajes por semana (de lunes a domingo) en cada liga: cada uno protege a un jugador durante 48 horas."),
        GP("Todo jugador recién fichado queda protegido 14 días, y también el equipo que te entregan al entrar en una liga. Tampoco se pueden hacer clausulazos desde 24 horas antes del primer partido de la jornada hasta que empieza."),
        GP("Tu liga puede desactivar los clausulazos o limitar cuántos se hacen por semana: míralo en Ajustes de la liga."))),
    GuideCh("🏆", "Copa, Champions y Liga de ligas", "Competiciones entre mánagers", listOf(
        GP("La Copa y la Champions se juegan entre los mánagers de tu liga: cada cruce lo gana quien hace más puntos en esa jornada. El administrador decide el formato y las jornadas."),
        GP("El campeón empieza la temporada siguiente con dinero extra y un distintivo."),
        GP("En la Liga de ligas, tu liga compite contra otras ligas: cuenta la media de puntos por mánager de cada jornada, así que da igual cuántos mánagers tenga cada una."))),
    GuideCh("🆔", "Carnet y trofeos", "Tu carrera como mánager", listOf(
        GP("En tu carnet de mánager subes de categoría (de Debutante a Leyenda) con jornadas jugadas, victorias, logros y títulos en todas tus ligas y temporadas."),
        GP("En la sala de trofeos ves los logros que has conseguido y lo que te falta para los siguientes. Puedes compartir tu carnet y tus trofeos como imagen.")))
)
const val GUIDE_NOTE = "Algunas cifras pueden cambiar en tu liga: el administrador las ajusta en Ajustes de la liga."

fun sheetGuide() { Ui.open { GuideView() } }

@Composable
private fun GuideView() { UiState.ver
    var open by remember { mutableIntStateOf(-1) }
    SheetTitle("Cómo se juega")
    Small("Todo lo que necesitas saber, en ocho capítulos. Toca uno para abrirlo.", modifier = Modifier.padding(top = 2.dp, bottom = 14.dp))
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        GUIDE.forEachIndexed { i, g ->
            val on = open == i; val r = RoundedCornerShape(16.dp)
            Column(Modifier.fillMaxWidth().clip(r).background(C.surface).border(1.dp, if (on) C.hot else C.line, r)) {
                Row(Modifier.fillMaxWidth().clickable { open = if (on) -1 else i }.padding(horizontal = 14.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Box(Modifier.size(38.dp).clip(CircleShape).background(C.surface2).border(1.dp, C.line, CircleShape), contentAlignment = Alignment.Center) { Text(g.e, fontSize = 19.sp) }
                    Column(Modifier.weight(1f)) {
                        Text(g.t, color = C.fg, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                        Small(g.s, size = 12.sp, modifier = Modifier.padding(top = 2.dp))
                    }
                    Text("›", color = if (on) C.hot else C.muted, fontSize = 20.sp, modifier = Modifier.rotate(if (on) 90f else 0f))
                }
                if (on) Column(Modifier.padding(start = 64.dp, end = 14.dp, bottom = 12.dp)) {
                    for (b in g.b) when (b) {
                        is GP -> Text(b.t, color = C.fg, fontSize = 13.5.sp, lineHeight = 20.sp, modifier = Modifier.padding(bottom = 9.dp))
                        is GT -> Column(Modifier.padding(bottom = 10.dp)) {
                            b.rows.forEachIndexed { k, (a, v) ->
                                Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Text(a, color = C.fg, fontSize = 13.sp, modifier = Modifier.weight(1f)); Text(v, color = C.hot, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(start = 12.dp))
                                }
                                if (k < b.rows.size - 1) Box(Modifier.fillMaxWidth().height(1.dp).background(C.line))
                            }
                        }
                    }
                }
            }
        }
    }
    Small(GUIDE_NOTE, modifier = Modifier.padding(top = 14.dp, start = 2.dp, end = 2.dp))
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally)) {
        if (S.lg.id != null) Btn("Ajustes de la liga", "ghost", sm = true) { S.vm = null; S.tab = "set"; Ui.close(); render() }
        Btn("¿Dudas? Escríbenos", "ghost", sm = true) { sheetSupport() }
    }
}
