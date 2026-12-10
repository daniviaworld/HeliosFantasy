package com.daniviaworld.helios

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MiFichajeTest {
    private fun n(ts: Long, a: Long?, x: String, to: String? = null, tr: Map<String, Any?>? = null, undone: Boolean = false): Map<String, Any?> =
        linkedMapOf("ts" to ts, "a" to a, "x" to x, "to" to to, "tr" to tr, "undone" to undone)

    @Test fun precios() {
        assertEquals(13.0, mfPrice("Fichas a X por 13,00 M.")!!, 1e-9)
        assertEquals(73.9, mfPrice("Fichas a A. Tchouaméni por 73.900.000 €.")!!, 1e-9)
        assertEquals(22.5, mfPrice("Fichas a T. Courtois de Ojazos por 22.500.000 €. Protegido 14 días.")!!, 1e-9)
        assertNull(mfPrice("Sin precio"))
    }
    @Test fun clausulazoConNoticiaPrivada() {
        val l = listOf(n(1000, 730, "Dani paga la cláusula", tr = mapOf("f" to "oj", "t" to "me", "p" to 22.5, "k" to "clausula")),
            n(1001, 730, "Fichas a T. Courtois de Ojazos por 22.500.000 €.", to = "me"))
        val s = mfCalc(730, "me", l)!!
        assertEquals("clausula", s.k); assertEquals(22.5, s.p!!, 1e-9); assertEquals("oj", s.f); assertEquals(1000L, s.ts)
    }
    @Test fun vendidoYRecomprado() {
        val l = listOf(n(10, 5, "compra", tr = mapOf("f" to null, "t" to "me", "p" to 3.0, "k" to "mercado")),
            n(20, 5, "venta", tr = mapOf("f" to "me", "t" to null, "p" to 2.0, "k" to "liga")))
        assertNull(mfCalc(5, "me", l))
        val l2 = l + n(30, 5, "otra", tr = mapOf("f" to "u2", "t" to "me", "p" to 7.0, "k" to "oferta"))
        assertEquals(7.0, mfCalc(5, "me", l2)!!.p!!, 1e-9)
    }
    @Test fun formatoAntiguoEIntercambioYDeshecho() {
        assertEquals(13.0, mfCalc(9, "me", listOf(n(5, 9, "Fichas a X por 13,00 M.", to = "me")))!!.p!!, 1e-9)
        val sw = mfCalc(9, "me", listOf(n(5, 4, "intercambio", tr = mapOf("f" to "me", "t" to "u2", "p" to 0, "k" to "swap", "g" to 9))))!!
        assertEquals("swap", sw.k); assertNull(sw.p); assertEquals("u2", sw.f)
        assertNull(mfCalc(9, "me", listOf(n(5, 9, "c", tr = mapOf("f" to null, "t" to "me", "p" to 3.0, "k" to "mercado"), undone = true))))
    }
}
