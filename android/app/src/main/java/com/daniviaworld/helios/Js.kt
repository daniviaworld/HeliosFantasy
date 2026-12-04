package com.daniviaworld.helios

import java.text.Normalizer
import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.TextStyle
import java.util.Locale
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToLong

/*
 * Utilidades que reproducen el comportamiento de JavaScript de index.html
 * (números, importes, fechas en hora de Madrid, textos), para que la app
 * Android calcule, muestre y guarde exactamente lo mismo que la web.
 */

val ES: Locale = Locale("es", "ES")
val MADRID: ZoneId = ZoneId.of("Europe/Madrid")
fun now(): Long = System.currentTimeMillis()

// ---------- números ----------
fun numD(x: Any?): Double = when (x) {
    is Number -> x.toDouble()
    is String -> x.toDoubleOrNull() ?: 0.0
    is Boolean -> if (x) 1.0 else 0.0
    else -> 0.0
}
fun numDn(x: Any?): Double? = when (x) {
    is Number -> x.toDouble()
    is String -> x.toDoubleOrNull()
    else -> null
}
fun numL(x: Any?): Long? = when (x) {
    is Number -> x.toLong()
    is String -> x.toDoubleOrNull()?.toLong()
    else -> null
}
fun numI(x: Any?): Int = numL(x)?.toInt() ?: 0
fun truthy(x: Any?): Boolean = when (x) {
    null -> false
    is Boolean -> x
    is Number -> x.toDouble() != 0.0 && !x.toDouble().isNaN()
    is String -> x.isNotEmpty()
    else -> true
}

/** Como el SDK web: los números enteros se guardan como enteros y el resto como decimales. */
fun jsNum(d: Double): Any = if (!d.isNaN() && !d.isInfinite() && d == floor(d) && abs(d) < 9.0E15) d.toLong() else d

/** Normaliza valores leídos de Firestore para poder volver a escribirlos igual que la web. */
fun norm(x: Any?): Any? = when (x) {
    null -> null
    is Double -> jsNum(x)
    is Float -> jsNum(x.toDouble())
    is Int -> x.toLong()
    is Long -> x
    is Number -> jsNum(x.toDouble())
    is Map<*, *> -> {
        val o = LinkedHashMap<String, Any?>()
        for ((k, v) in x) o[k.toString()] = norm(v)
        o
    }
    is List<*> -> x.map { norm(it) }
    else -> x
}

@Suppress("UNCHECKED_CAST")
fun mapOf0(x: Any?): Map<String, Any?> = (x as? Map<String, Any?>) ?: emptyMap()
fun listOf0(x: Any?): List<Any?> = (x as? List<Any?>) ?: emptyList()

/** Math.round(x*100)/100 de JavaScript. */
fun r2(x: Double): Double = jsRound(x * 100) / 100.0
/** Math.round de JavaScript (redondea .5 hacia arriba). */
fun jsRound(x: Double): Double = floor(x + 0.5)
/** +x.toFixed(2) de JavaScript. */
fun fix2(x: Double): Double = java.math.BigDecimal(x.toString()).setScale(2, java.math.RoundingMode.HALF_UP).toDouble()

// ---------- importes ----------
/** Millones -> "52.000.000" (euros enteros con puntos de millar). */
fun eur(v: Double): String {
    val n = jsRound(v * 1e6).toLong()
    val neg = n < 0
    val s = abs(n).toString().reversed().chunked(3).joinToString(".").reversed()
    return (if (neg) "-" else "") + s
}
fun fmt(v: Double): String = eur(v) + " €"
fun num(v: Double, d: Int = 0): String {
    val nf = java.text.NumberFormat.getNumberInstance(ES)
    nf.minimumFractionDigits = d
    nf.maximumFractionDigits = d
    nf.isGroupingUsed = true
    return nf.format(v)
}
fun num(v: Int): String = num(v.toDouble(), 0)
fun pct(x: Double): String = (if (x >= 0) "+" else "") + String.format(Locale.US, "%.1f", x).replace('.', ',') + " %"

/** parseE de la web: acepta "1.250.000", "1,5 M", "25" (millones si <1000). Devuelve millones o NaN. */
fun parseE(t0: String): Double {
    var t = t0.replace(Regex("[\\s€]"), "")
    val m = Regex("M$", RegexOption.IGNORE_CASE).containsMatchIn(t)
    t = t.replace(Regex("M$", RegexOption.IGNORE_CASE), "")
    if (t.contains(",")) t = t.replace(".", "").replace(",", ".")
    else if (Regex("^\\d{1,3}(\\.\\d{3})+$").matches(t)) t = t.replace(".", "")
    val v = jsParseFloat(t)
    if (v.isNaN() || v.isInfinite()) return Double.NaN
    return if (m || v < 1000) v else v / 1e6
}
fun parseM(t0: String): Double {
    var t = t0.replace(Regex("\\s|M$", RegexOption.IGNORE_CASE), "")
    if (t.contains(",")) t = t.replace(".", "").replace(",", ".")
    else if (Regex("^\\d{1,3}(\\.\\d{3})+$").matches(t)) t = t.replace(".", "")
    val v = jsParseFloat(t)
    return if (v.isNaN() || v.isInfinite()) Double.NaN else v
}
/** parseFloat de JavaScript: lee el número del principio del texto. */
fun jsParseFloat(s: String): Double {
    val m = Regex("^[+-]?(\\d+\\.?\\d*|\\.\\d+)([eE][+-]?\\d+)?").find(s.trim()) ?: return Double.NaN
    return m.value.toDoubleOrNull() ?: Double.NaN
}

// ---------- textos ----------
fun sn(t: String?): String = Normalizer.normalize((t ?: "").lowercase(), Normalizer.Form.NFD).replace(Regex("[\\u0300-\\u036f]"), "")
fun hue(t: String): Int { var h = 0; for (c in t) h = (h * 31 + c.code) % 360; return h }
fun shortN(n: String): String {
    val w = n.split(" ")
    return if (w.size > 2 && listOf("Le", "De", "Van").contains(w[w.size - 2])) w.takeLast(2).joinToString(" ") else w.last()
}
fun lab(p: String): String = when (p) { "MED" -> "CEN"; "ENT" -> "DT"; else -> p }
val POSN = mapOf("POR" to "Portero", "DEF" to "Defensa", "MED" to "Centrocampista", "DEL" to "Delantero", "ENT" to "Entrenador")
val POS = listOf("POR", "DEF", "MED", "DEL")
val FORM: LinkedHashMap<String, IntArray> = linkedMapOf(
    "4-4-2" to intArrayOf(4, 4, 2), "4-3-3" to intArrayOf(4, 3, 3), "3-5-2" to intArrayOf(3, 5, 2),
    "3-4-3" to intArrayOf(3, 4, 3), "4-5-1" to intArrayOf(4, 5, 1), "5-3-2" to intArrayOf(5, 3, 2), "5-4-1" to intArrayOf(5, 4, 1)
)
val MINL = mapOf("DEF" to 3, "MED" to 2, "DEL" to 1)
val MAXL = mapOf("DEF" to 5, "MED" to 5, "DEL" to 3)
val PLUR = mapOf("DEF" to "defensas", "MED" to "centrocampistas", "DEL" to "delanteros")

// ---------- fechas ----------
/** new Date(iso).getTime() */
fun isoMs(d: String?): Long {
    if (d.isNullOrEmpty()) return 0L
    return try { Instant.parse(d).toEpochMilli() } catch (e: Exception) {
        try { ZonedDateTime.parse(d).toInstant().toEpochMilli() } catch (e2: Exception) {
            try { java.time.OffsetDateTime.parse(d).toInstant().toEpochMilli() } catch (e3: Exception) {
                try { java.time.LocalDateTime.parse(d).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli() } catch (e4: Exception) { 0L }
            }
        }
    }
}
private fun p2(n: Int) = n.toString().padStart(2, '0')
private fun local(ts: Long): ZonedDateTime = Instant.ofEpochMilli(ts).atZone(ZoneId.systemDefault())
private fun mad(ts: Long): ZonedDateTime = Instant.ofEpochMilli(ts).atZone(MADRID)

/** dd/mm hh:mm (hora local del móvil, como la web). */
fun fmtT(ts: Long): String { val d = local(ts); return p2(d.dayOfMonth) + "/" + p2(d.monthValue) + " " + p2(d.hour) + ":" + p2(d.minute) }
fun fmtDm(ts: Long): String { val d = local(ts); return p2(d.dayOfMonth) + "/" + p2(d.monthValue) }
fun hhmm(ts: Long): String { val d = local(ts); return p2(d.hour) + ":" + p2(d.minute) }
fun dayLbl(ts: Long): String {
    val d = local(ts).toLocalDate(); val n = local(now()).toLocalDate()
    return when (d) { n -> "Hoy"; n.minusDays(1) -> "Ayer"; else -> p2(d.dayOfMonth) + "/" + p2(d.monthValue) + "/" + d.year }
}
fun cd(ms0: Long): String {
    val ms = if (ms0 < 0) 0 else ms0
    val s = ms / 1000; val d = s / 86400; val h = (s % 86400) / 3600; val m = (s % 3600) / 60; val x = s % 60
    return (if (d > 0) "${d}d " else "") + p2(h.toInt()) + ":" + p2(m.toInt()) + ":" + p2(x.toInt())
}
private fun weekdayLong(d: ZonedDateTime) = d.dayOfWeek.getDisplayName(TextStyle.FULL, ES)
fun madWdHM(ts: Long): String { val d = mad(ts); return weekdayShort(d) + " " + p2(d.hour) + ":" + p2(d.minute) }
private fun weekdayShort(d: ZonedDateTime) = d.dayOfWeek.getDisplayName(TextStyle.SHORT, ES).replace(".", "")
private fun monthLong(d: ZonedDateTime) = d.month.getDisplayName(TextStyle.FULL, ES)
private fun monthShort(d: ZonedDateTime) = d.month.getDisplayName(TextStyle.SHORT, ES).replace(".", "")
/** "sábado, 6 de diciembre a las 16:15" (hora de Madrid) */
fun madLong(ts: Long): String { val d = mad(ts); return weekdayLong(d) + ", " + d.dayOfMonth + " de " + monthLong(d) + " a las " + p2(d.hour) + ":" + p2(d.minute) }
/** "sáb, 6 dic · 16:15" (hora de Madrid) */
fun madShort(ts: Long): String { val d = mad(ts); return weekdayShort(d) + ", " + d.dayOfMonth + " " + monthShort(d) + " · " + p2(d.hour) + ":" + p2(d.minute) }
/** "sábado, 16:15" (hora local) */
fun clauseWhen(ts: Long): String { val d = local(ts); return weekdayLong(d) + ", " + p2(d.hour) + ":" + p2(d.minute) }
fun wdHm(ts: Long): String { val d = local(ts); return weekdayShort(d) + ", " + p2(d.hour) + ":" + p2(d.minute) }
fun dayMonShort(ts: Long): String { val d = local(ts); return d.dayOfMonth.toString() + " " + monthShort(d) }
fun todayLong(): String { val d = mad(now()); return d.dayOfMonth.toString() + " de " + monthLong(d) + " de " + d.year }
fun sameLocalDay(a: Long, b: Long): Boolean = local(a).toLocalDate() == local(b).toLocalDate()

/** Lunes (AAAA-MM-DD) de la semana de ts, en hora de Madrid. Igual que weekKeyC de la web. */
fun weekKeyC(ts: Long): String {
    val d = mad(ts).toLocalDate()
    val mon = d.minusDays((d.dayOfWeek.value - DayOfWeek.MONDAY.value).toLong())
    return mon.toString()
}
private val MESES = listOf("enero", "febrero", "marzo", "abril", "mayo", "junio", "julio", "agosto", "septiembre", "octubre", "noviembre", "diciembre")
fun weekLbl(wk: String): String {
    val a = LocalDate.parse(wk); val b = a.plusDays(6)
    return if (a.monthValue == b.monthValue) "del " + a.dayOfMonth + " al " + b.dayOfMonth + " de " + MESES[b.monthValue - 1]
    else "del " + a.dayOfMonth + " de " + MESES[a.monthValue - 1].take(3) + " al " + b.dayOfMonth + " de " + MESES[b.monthValue - 1].take(3)
}
fun leftTxt(t: Long): String {
    val ms = t - now(); if (ms <= 0) return ""
    val h = Math.ceil(ms / 3600000.0).toLong()
    return if (h >= 48) Math.ceil(h / 24.0).toLong().toString() + " días" else "$h h"
}
fun dateShortLong(ts: Long): String { val d = local(ts); return d.dayOfMonth.toString() + " " + monthShort(d) }

fun jsShuffle(a: List<Long>, rnd: java.util.Random = java.util.Random()): List<Long> {
    val o = a.toMutableList()
    for (i in o.size - 1 downTo 1) { val j = rnd.nextInt(i + 1); val t = o[i]; o[i] = o[j]; o[j] = t }
    return o
}
fun <T> shuffleAny(a: List<T>): MutableList<T> {
    val o = a.toMutableList(); val r = java.util.Random()
    for (i in o.size - 1 downTo 1) { val j = r.nextInt(i + 1); val t = o[i]; o[i] = o[j]; o[j] = t }
    return o
}
fun roundL(x: Double): Long = x.roundToLong()
fun fmtD(ts: Long): String = fmtDm(ts)
