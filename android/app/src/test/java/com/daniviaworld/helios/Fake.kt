package com.daniviaworld.helios

import java.time.Instant

/** Liga sintética con equipos reales de LaLiga para probar la app y compararla con la web. */
object Fake {
    val teams = listOf(
        Triple("BAR", "Barcelona", 529L), Triple("RMA", "Real Madrid", 541L), Triple("ATM", "Atlético de Madrid", 530L), Triple("VIL", "Villarreal", 533L),
        Triple("BET", "Real Betis", 543L), Triple("ATH", "Athletic Club", 531L), Triple("RSO", "Real Sociedad", 548L), Triple("SEV", "Sevilla", 536L),
        Triple("VAL", "Valencia", 532L), Triple("CEL", "Celta de Vigo", 538L), Triple("OSA", "Osasuna", 727L), Triple("GET", "Getafe", 546L),
        Triple("MLL", "Mallorca", 798L), Triple("RAY", "Rayo Vallecano", 728L), Triple("GIR", "Girona", 547L), Triple("ALA", "Alavés", 542L),
        Triple("ESP", "Espanyol", 540L), Triple("LEV", "Levante", 539L), Triple("ELC", "Elche", 797L), Triple("OVI", "Real Oviedo", 718L))
    const val DONE = 14
    private val nombres = listOf("Pedri", "Lamine", "Vinícius", "Mbappé", "Griezmann", "Oblak", "Isco", "Nico", "Oyarzabal", "Kubo", "Budimir", "Mayoral", "Muriqi", "Isi", "Tsygankov", "Guridi", "Puado", "Brugué", "Fidel", "Cazorla",
        "Ter Stegen", "Courtois", "Araujo", "Rüdiger", "Koke", "Parejo", "Fornals", "Sancet", "Zubimendi", "Navas", "Ruibal", "Gayà", "Aspas", "Moncayola", "Arambarri", "Darder", "Unai López", "Miguel", "Vicente", "Cardona")
    val now: Long = Instant.now().toEpochMilli()

    fun catalog(): Map<String, Any?> {
        val pos = listOf("POR", "POR", "DEF", "DEF", "DEF", "DEF", "DEF", "DEF", "DEF", "MED", "MED", "MED", "MED", "MED", "MED", "MED", "DEL", "DEL", "DEL", "DEL", "DEL", "MED", "DEF", "DEL")
        val players = ArrayList<Map<String, Any?>>(); var a = 1000L; var k = 0
        for ((tc, _, _) in teams) {
            for ((i, p) in pos.withIndex()) { val n = nombres[k++ % nombres.size] + (if (k > nombres.size) " " + (k / nombres.size) else ""); players.add(mapOf("a" to a, "n" to n, "t" to tc, "p" to p, "v" to (0.5 + ((a * 37) % 90) / 3.0), "num" to (i + 1).toLong())); a++ }
            players.add(mapOf("a" to -a, "n" to "Míster " + tc, "t" to tc, "p" to "ENT", "v" to 2.0, "num" to 0L)); a++
        }
        return mapOf("season" to "2026", "teams" to teams.map { (c, n, i) -> mapOf("c" to c, "n" to n, "i" to i) }, "players" to players)
    }
    fun fixtures(): Map<String, Any?> {
        val ms = ArrayList<Map<String, Any?>>(); val base = now - DONE * 7L * 86400000 - 86400000
        val tc = teams.map { it.first }; val tn = teams.associate { it.first to it.second }
        for (r in 1..38) for (k in 0 until 10) {
            val h = tc[(k + r) % 20]; val aw = tc[(19 - k + r) % 20]
            val d = Instant.ofEpochMilli(base + (r - 1) * 7L * 86400000 + k * 3600000L).toString()
            val st = if (r <= DONE) "post" else if (r == DONE + 1 && k < 4) "in" else "pre"
            ms.add(mapOf("id" to "m$r-$k", "h" to h, "a" to aw, "hn" to tn[h], "an" to tn[aw], "d" to d, "st" to st, "hs" to (if (st != "pre") (k % 3).toLong() else null), "as" to (if (st != "pre") (k % 2).toLong() else null), "r" to r.toLong()))
        }
        return mapOf("season" to "2026", "round" to (DONE + 1).toLong(), "matches" to ms)
    }
    fun points(cat: Map<String, Any?>): Map<String, Any?> {
        val pl = LinkedHashMap<String, Any?>(); val coach = LinkedHashMap<String, Any?>()
        for (p0 in listOf0(cat["players"])) { val p = mapOf0(p0); val a = numL(p["a"])!!; val j = (1..DONE).associate { it.toString() to (((a * 7 + it * 13) % 15) - 2) }
            if (p["p"] == "ENT") coach[p["t"] as String] = mapOf("j" to j, "t" to j.values.sum()) else pl[a.toString()] = mapOf("j" to j, "t" to j.values.sum()) }
        return mapOf("pl" to pl, "coach" to coach, "done" to emptyMap<String, Any?>())
    }
    fun live(): Map<String, Any?> = mapOf("m" to (0 until 4).associate { "m${DONE + 1}-$it" to mapOf("r" to (DONE + 1).toLong(), "hs" to (it % 3).toLong(), "as" to (it % 2).toLong(), "pl" to mapOf("1005" to 6L, "1030" to 3L), "coach" to emptyMap<String, Any?>()) })
    fun rules(): MutableMap<String, Any?> = mergeRules(mapOf("budget" to 100L, "clause" to true,
        "copa" to mapOf("on" to true, "uids" to (listOf("me") + (1..7).map { "u$it" }), "rounds" to listOf(10L, 12L, 14L, 16L), "seed" to 12345L, "prize" to 20L),
        "cl" to mapOf("on" to true, "fmt" to "groups", "uids" to (listOf("me") + (1..7).map { "u$it" }), "rounds" to listOf(9L, 11L, 13L, 15L, 17L, 19L, 21L), "seed" to 999L, "prize" to 30L)))
}
