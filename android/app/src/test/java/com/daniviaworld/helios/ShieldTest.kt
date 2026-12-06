package com.daniviaworld.helios

import org.junit.Assert.assertEquals
import org.junit.Test

/** Blindajes: 2 por semana (lunes a domingo) y por liga, igual que shUsed() de la web. */
class ShieldTest {
    @Test fun dosPorSemana() {
        val bakPm = S.pm; val bakSh = S.shAt; val bakR = S.rules
        try {
            S.pm = LinkedHashMap(); S.shAt = 0
            assertEquals(0, shUsed())
            val t = now()
            S.pm["10"] = linkedMapOf<String, Any?>("s" to t + SHIELD_MS); S.shAt = t
            assertEquals(1, shUsed())
            S.pm["11"] = linkedMapOf<String, Any?>("c" to 5.0, "s" to t + 10000 + SHIELD_MS); S.shAt = t + 10000
            assertEquals(2, shUsed())
            assertEquals("Ya has usado tus 2 blindajes de esta semana. Se renuevan el lunes.", shTxt())
            // si el jugador blindado se vendió, shAt sigue contando el último
            S.pm.remove("11"); assertEquals(2, shUsed())
            // blindajes de la semana pasada no cuentan
            S.pm = LinkedHashMap(); S.shAt = t - 8 * 86400000L
            assertEquals(0, shUsed())
            // días de protección del equipo inicial: los de la liga, 14 por defecto
            S.rules = LinkedHashMap(); assertEquals(14 * 86400000L, lockMsR())
            S.rules = linkedMapOf<String, Any?>("lockDays" to 7L); assertEquals(7 * 86400000L, lockMsR())
        } finally { S.pm = bakPm; S.shAt = bakSh; S.rules = bakR }
    }
}
