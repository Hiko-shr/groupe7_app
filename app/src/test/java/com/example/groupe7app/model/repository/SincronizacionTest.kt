package com.example.groupe7app.model.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class SincronizacionTest {

    @Test
    fun refrescandoCon_entregaLoLocal_yTambienSincroniza() = runTest {
        var sincronizo = false
        val resultado = flowOf("local").refrescandoCon { sincronizo = true }.toList()
        assertEquals(listOf("local"), resultado)
        assertTrue(sincronizo)
    }

    @Test
    fun refrescandoCon_siElServidorFalla_igualEntregaLoLocal() = runTest {
        val resultado = flowOf(1, 2).refrescandoCon { throw IOException("sin red") }.toList()
        assertEquals(listOf(1, 2), resultado)
    }

    @Test
    fun intentar_seTragaLosErroresDeRed() = runTest {
        intentar { throw IOException("sin red") }       // no debe botar la prueba
    }

    @Test
    fun intentar_noSeTragaUnaCancelacion() = runTest {
        val error = runCatching { intentar { throw CancellationException("cancelado") } }.exceptionOrNull()
        assertTrue(error is CancellationException)
    }
}
