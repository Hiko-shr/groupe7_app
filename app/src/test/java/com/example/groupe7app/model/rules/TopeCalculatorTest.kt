package com.example.groupe7app.model.rules

import com.example.groupe7app.Datos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TopeCalculatorTest {

    @Test
    fun categoriaSinTope_devuelveNull() {
        val sinTope = Datos.categoria(porGasto = null, diario = null)
        assertNull(TopeCalculator.calcular(sinTope, 50_000, 0))
    }

    @Test
    fun topePorGasto_dentroDelTope() {
        val r = TopeCalculator.calcular(Datos.categoria(porGasto = 80_000), 50_000, 0)!!
        assertEquals(50_000, r.admitido)
        assertEquals(0, r.exceso)
        assertFalse(r.superaTope)
        assertFalse(r.requiereJustificacion)
        assertFalse(r.esDiario)
    }

    @Test
    fun topePorGasto_superado_conExcesoPermitido_pideJustificacion() {
        val r = TopeCalculator.calcular(Datos.categoria(porGasto = 80_000, exceso = true), 92_000, 0)!!
        assertEquals(12_000, r.exceso)
        assertEquals(92_000, r.admitido)            // se admite todo, pero con justificación
        assertTrue(r.superaTope)
        assertTrue(r.requiereJustificacion)
    }

    @Test
    fun topeDiario_superado_sinExceso_admiteSoloHastaElTope() {
        val alimentacion = Datos.categoria(nombre = "Alimentación", porGasto = null, diario = 15_000, exceso = false)
        val r = TopeCalculator.calcular(alimentacion, 17_800, 0)!!
        assertTrue(r.esDiario)
        assertEquals(15_000, r.admitido)
        assertEquals(2_800, r.exceso)
        assertFalse(r.requiereJustificacion)        // no se justifica: el exceso no se paga
    }

    @Test
    fun topeDiario_restaLoYaGastadoEseDia() {
        val alimentacion = Datos.categoria(porGasto = null, diario = 15_000, exceso = false)
        val r = TopeCalculator.calcular(alimentacion, 10_000, 8_000)!!
        assertEquals(7_000, r.disponible)
        assertEquals(7_000, r.admitido)
        assertEquals(3_000, r.exceso)
    }

    @Test
    fun topeDiario_agotado_disponibleNoBajaDeCero() {
        val alimentacion = Datos.categoria(porGasto = null, diario = 15_000, exceso = false)
        val r = TopeCalculator.calcular(alimentacion, 5_000, 20_000)!!
        assertEquals(0, r.disponible)
        assertEquals(0, r.admitido)
    }
}
