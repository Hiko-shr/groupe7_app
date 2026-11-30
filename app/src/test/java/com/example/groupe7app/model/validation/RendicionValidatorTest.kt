package com.example.groupe7app.model.validation

import com.example.groupe7app.model.enums.TipoRendicion
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class RendicionValidatorTest {

    private val hoy = LocalDate.of(2026, 11, 20)

    @Test
    fun titulo_vacioCortoOLargo_daError() {
        assertNotNull(RendicionValidator.validarTitulo(""))
        assertNotNull(RendicionValidator.validarTitulo("Abc"))
        assertNotNull(RendicionValidator.validarTitulo("x".repeat(81)))
    }

    @Test
    fun titulo_valido() {
        assertNull(RendicionValidator.validarTitulo("Visita Los Ángeles"))
    }

    @Test
    fun destino_soloObligatorioEnComision() {
        assertNull(RendicionValidator.validarDestino(TipoRendicion.GASTOS_GENERALES, ""))
        assertNotNull(RendicionValidator.validarDestino(TipoRendicion.COMISION_SERVICIO, ""))
        assertNull(RendicionValidator.validarDestino(TipoRendicion.COMISION_SERVICIO, "Los Ángeles"))
    }

    @Test
    fun periodo_sinFechas_daError() {
        assertNotNull(RendicionValidator.validarPeriodo(null, hoy))
        assertNotNull(RendicionValidator.validarPeriodo(hoy, null))
    }

    @Test
    fun periodo_hastaAntesDeDesde_daError() {
        assertNotNull(RendicionValidator.validarPeriodo(hoy, hoy.minusDays(1)))
    }

    @Test
    fun periodo_masDe31Dias_daError() {
        assertNotNull(RendicionValidator.validarPeriodo(hoy, hoy.plusDays(32)))
    }

    @Test
    fun periodo_valido() {
        assertNull(RendicionValidator.validarPeriodo(hoy, hoy))
        assertNull(RendicionValidator.validarPeriodo(hoy, hoy.plusDays(31)))
    }

    @Test
    fun centroCosto_obligatorio() {
        assertNotNull(RendicionValidator.validarCentroCosto(null))
        assertNotNull(RendicionValidator.validarCentroCosto(" "))
        assertNull(RendicionValidator.validarCentroCosto("CC-SERV-SUR"))
    }

    @Test
    fun observacion_maximo200() {
        assertNull(RendicionValidator.validarObservacion("x".repeat(200)))
        assertNotNull(RendicionValidator.validarObservacion("x".repeat(201)))
    }
}
