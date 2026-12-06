package com.daniviaworld.helios

/* Estadios: cada mánager pone nombre a su estadio (stadiums/{uid}, aparte de members), igual que ST/stName de la web.
   En ida y vuelta, la ida en casa del primero del cruce y la vuelta en casa del segundo; partido único y grupos, en casa del primero. */
object Stad {
    val names = HashMap<String, String>()
    private val at = HashMap<String, Long>()
    fun clean(v: String?): String = (v ?: "").replace(Regex("[\\u0000-\\u001f\\u007f<>]"), "").replace(Regex("\\s+"), " ").trim().take(30)
    fun load(u: String?) {
        if (u.isNullOrEmpty() || !REAL || S.user == null) return
        val t = at[u]; if (t != null && now() - t < 10 * 60000L) return
        at[u] = now()
        try {
            Cloud.db.collection("stadiums").document(u).get().addOnSuccessListener { d ->
                val n = if (d.exists()) clean(d.getString("n")) else ""
                val ch = (names[u] ?: "") != n; names[u] = n; if (ch) softRender()
            }
        } catch (e: Exception) {}
    }
    fun name(u: String?): String { load(u); val n = names[u ?: ""]; return if (!n.isNullOrEmpty()) n else "Estadio de " + copaName(u) }
    fun put(n: String, msg: String, done: () -> Unit = {}) {
        val u = S.user?.uid ?: return
        Cloud.db.collection("stadiums").document(u).set(mapOf("n" to n, "at" to now()))
            .addOnSuccessListener { names[u] = n; at[u] = now(); done(); render(); toast(msg) }
            .addOnFailureListener { toast("No se pudo guardar el estadio: " + fbErr(it)) }
    }
}
