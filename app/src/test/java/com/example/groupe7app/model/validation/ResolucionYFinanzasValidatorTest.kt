package com.example.groupe7app.model.validation

import com.example.groupe7app.model.enums.MotivoRechazo
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class ResolucionYFinanzasValidatorTest {

    // ---------- Jefatura ----------
    @Test
    fun montoAprobado_entre1YElComprobante() {
        assertNotNull(ResolucionValidator.validarMontoAprobado("", 10_000))
        assertNotNull(ResolucionValidator.validarMontoAprobado("0", 10_000))
        assertNotNull(ResolucionValidator.validarMontoAprobado("10001", 10_000))
        assertNull(ResolucionValidator.validarMontoAprobado("8000", 10_000))
        assertNull(ResolucionValidator.validarMontoAprobado("10000", 10_000))
    }

    @Test
    fun observar_exigeComentario() {
        assertNotNull(ResolucionValidator.validarComentarioObservacion("corto"))
        assertNull(ResolucionValidator.validarComentarioObservacion("La boleta no se lee bien"))
    }

    @Test
    fun rechazar_exigeMotivo_yComentarioSiEsOtro() {
        assertNotNull(ResolucionValidator.validarMotivo(null))
        assertNull(ResolucionValidator.validarMotivo(MotivoRechazo.NO_RELACIONADO))
        assertNull(ResolucionValidator.validarComentarioRechazo(MotivoRechazo.NO_RELACIONADO, ""))
        assertNotNull(ResolucionValidator.validarComentarioRechazo(MotivoRechazo.OTRO, "corto"))
        assertNull(ResolucionValidator.validarComentarioRechazo(MotivoRechazo.OTRO, "Gasto personal del técnico"))
    }

    // ---------- Finanzas ----------
    @Test
    fun rechazoFinanzas_exigeComentario() {
        assertNotNull(FinanzasValidator.validarComentarioRechazo("no"))
        assertNull(FinanzasValidator.validarComentarioRechazo("Fuera de la política de viajes"))
    }

    @Test
    fun seleccion_alMenosUna_yDelMismoTecnico() {
        assertNotNull(FinanzasValidator.validarSeleccion(0, 0))
        assertNotNull(FinanzasValidator.validarSeleccion(2, 2))
        assertNull(FinanzasValidator.validarSeleccion(2, 1))
    }

    @Test
    fun numeroOperacion() {
        assertNotNull(FinanzasValidator.validarNumeroOperacion(""))
        assertNotNull(FinanzasValidator.validarNumeroOperacion("OP1"))
        assertNotNull(FinanzasValidator.validarNumeroOperacion("x".repeat(21)))
        assertNotNull(FinanzasValidator.validarNumeroOperacion("OP 123"))
        assertNull(FinanzasValidator.validarNumeroOperacion("OP-123456"))
    }

    @Test
    fun observacionPago_maximo200() {
        assertNull(FinanzasValidator.validarObservacion(""))
        assertNotNull(FinanzasValidator.validarObservacion("x".repeat(201)))
    }
}
