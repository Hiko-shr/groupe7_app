package com.example.groupe7app.model.validation

import com.example.groupe7app.model.enums.MedioPago
import com.example.groupe7app.model.enums.TipoDocumento
import com.example.groupe7app.model.rules.ResultadoTope
import com.example.groupe7app.Datos
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class GastoValidatorTest {

    private val hoy = LocalDate.of(2026, 11, 20)

    // ---------- RUT (módulo 11) ----------
    @Test
    fun rut_conDigitoCorrecto_esValido() {
        assertTrue(GastoValidator.esRutValido("12345678-5"))
        assertTrue(GastoValidator.esRutValido("12.345.678-5"))      // con puntos
        assertTrue(GastoValidator.esRutValido("56677878-5"))
        assertTrue(GastoValidator.esRutValido("77261280-K"))        // DV = 10 → K
        assertTrue(GastoValidator.esRutValido("77261280-k"))        // k minúscula
        assertTrue(GastoValidator.esRutValido("10203040-0"))        // DV = 11 → 0
        assertTrue(GastoValidator.esRutValido("9876543-3"))         // 7 dígitos
    }

    @Test
    fun rut_conDigitoIncorrecto_esInvalido() {
        assertFalse(GastoValidator.esRutValido("12345678-4"))
        assertFalse(GastoValidator.esRutValido("77261280-5"))
    }

    @Test
    fun rut_conFormatoMalo_esInvalido() {
        assertFalse(GastoValidator.esRutValido("123456-7"))         // muy corto
        assertFalse(GastoValidator.esRutValido("1234567890-1"))     // muy largo
        assertFalse(GastoValidator.esRutValido("12A45678-5"))       // letra en el cuerpo
    }

    @Test
    fun normalizarRut_quitaPuntosYPoneGuion() {
        assertEquals("76543210-3", GastoValidator.normalizarRut("76.543.210-3"))
        assertEquals("77261280-K", GastoValidator.normalizarRut("77261280k"))
    }

    @Test
    fun validarRut_soloSiNoEsTicket() {
        assertNull(GastoValidator.validarRut(TipoDocumento.TICKET, ""))
        assertNotNull(GastoValidator.validarRut(TipoDocumento.BOLETA, ""))
        assertNotNull(GastoValidator.validarRut(TipoDocumento.FACTURA, "12345678-4"))
        assertNull(GastoValidator.validarRut(TipoDocumento.BOLETA, "12345678-5"))
    }

    @Test
    fun validarFolio() {
        assertNull(GastoValidator.validarFolio(TipoDocumento.TICKET, ""))
        assertNotNull(GastoValidator.validarFolio(TipoDocumento.BOLETA, ""))
        assertNotNull(GastoValidator.validarFolio(TipoDocumento.BOLETA, "12A"))
        assertNotNull(GastoValidator.validarFolio(TipoDocumento.BOLETA, "12345678901"))
        assertNull(GastoValidator.validarFolio(TipoDocumento.BOLETA, "184001"))
    }

    // ---------- Otros campos ----------
    @Test
    fun categoriaYFoto_obligatorias() {
        assertNotNull(GastoValidator.validarCategoria(null))
        assertNull(GastoValidator.validarCategoria(Datos.categoria()))
        assertNotNull(GastoValidator.validarFoto(null))
        assertNotNull(GastoValidator.validarFoto(" "))
        assertNull(GastoValidator.validarFoto("/fotos/1.jpg"))
    }

    @Test
    fun fecha_noFuturaYMaximo30Dias() {
        assertNotNull(GastoValidator.validarFecha(hoy.plusDays(1), hoy))
        assertNotNull(GastoValidator.validarFecha(hoy.minusDays(31), hoy))
        assertNull(GastoValidator.validarFecha(hoy.minusDays(30), hoy))
        assertNull(GastoValidator.validarFecha(hoy, hoy))
    }

    @Test
    fun proveedor() {
        assertNotNull(GastoValidator.validarProveedor("A"))
        assertNull(GastoValidator.validarProveedor("Copec"))
    }

    @Test
    fun monto() {
        assertNotNull(GastoValidator.validarMonto(""))
        assertNotNull(GastoValidator.validarMonto("0"))
        assertNotNull(GastoValidator.validarMonto("abc"))
        assertNotNull(GastoValidator.validarMonto("5000001"))
        assertNull(GastoValidator.validarMonto("17800"))
    }

    @Test
    fun medioPago_tarjetaSoloSiLaTiene() {
        assertNotNull(GastoValidator.validarMedioPago(null, false))
        assertNotNull(GastoValidator.validarMedioPago(MedioPago.TARJETA_CORPORATIVA, false))
        assertNull(GastoValidator.validarMedioPago(MedioPago.TARJETA_CORPORATIVA, true))
        assertNull(GastoValidator.validarMedioPago(MedioPago.DINERO_PROPIO, false))
    }

    @Test
    fun centroCostoYDescripcion() {
        assertNotNull(GastoValidator.validarCentroCosto(null))
        assertNull(GastoValidator.validarCentroCosto("CC-SERV-SUR"))
        assertNotNull(GastoValidator.validarDescripcion("abc"))
        assertNotNull(GastoValidator.validarDescripcion("x".repeat(201)))
        assertNull(GastoValidator.validarDescripcion("Almuerzo en terreno"))
    }

    @Test
    fun justificacion_soloSiSuperaYPermiteExceso() {
        val conExceso = ResultadoTope(tope = 80_000, esDiario = false, disponible = 80_000,
            admitido = 92_000, exceso = 12_000, permiteExceso = true)
        val sinExceso = conExceso.copy(admitido = 50_000, exceso = 0)
        assertNull(GastoValidator.validarJustificacion(null, ""))
        assertNull(GastoValidator.validarJustificacion(sinExceso, ""))
        assertNotNull(GastoValidator.validarJustificacion(conExceso, "corta"))
        assertNull(GastoValidator.validarJustificacion(conExceso, "Viaje largo con equipos"))
    }

    @Test
    fun respuesta_soloSiEstaObservado() {
        assertNull(GastoValidator.validarRespuesta(false, ""))
        assertNotNull(GastoValidator.validarRespuesta(true, "ok"))
        assertNull(GastoValidator.validarRespuesta(true, "Adjunté otra foto"))
    }

    @Test
    fun requiereRut() {
        assertTrue(GastoValidator.requiereRut(TipoDocumento.BOLETA))
        assertFalse(GastoValidator.requiereRut(TipoDocumento.TICKET))
    }
}
