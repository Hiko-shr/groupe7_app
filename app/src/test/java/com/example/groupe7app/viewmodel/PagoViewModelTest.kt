package com.example.groupe7app.viewmodel

import com.example.groupe7app.Datos
import com.example.groupe7app.MainDispatcherRule
import com.example.groupe7app.capturarAvisos
import com.example.groupe7app.errorHttp
import com.example.groupe7app.model.entity.Pago
import com.example.groupe7app.model.entity.Rendicion
import com.example.groupe7app.model.enums.EstadoGasto
import com.example.groupe7app.model.enums.EstadoRendicion
import com.example.groupe7app.model.enums.MedioPago
import com.example.groupe7app.model.repository.GastoRepository
import com.example.groupe7app.model.repository.RendicionRepository
import com.example.groupe7app.model.repository.UsuarioRepository
import com.example.groupe7app.observar
import com.example.groupe7app.sesion
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test

class PagoViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val rendicionRepo = mockk<RendicionRepository>()
    private val gastoRepo = mockk<GastoRepository>()
    private val usuarioRepo = mockk<UsuarioRepository>()

    // Rendiciones 1 y 2 son de Matías (id 1); la 3 es de Ana (id 2). Cada una reembolsa 10.000.
    @Before
    fun preparar() {
        every { rendicionRepo.porEstado(EstadoRendicion.APROBADA_FINANZAS) } returns flowOf(listOf(
            Datos.rendicion(id = 1, estado = EstadoRendicion.APROBADA_FINANZAS, usuarioId = 1),
            Datos.rendicion(id = 2, estado = EstadoRendicion.APROBADA_FINANZAS, usuarioId = 1),
            Datos.rendicion(id = 3, estado = EstadoRendicion.APROBADA_FINANZAS, usuarioId = 2)
        ))
        every { gastoRepo.deRendicionesEnEstado(EstadoRendicion.APROBADA_FINANZAS) } returns flowOf(listOf(
            Datos.gasto(id = 1, rendicionId = 1, monto = 10_000, estado = EstadoGasto.APROBADO_FINAL),
            Datos.gasto(id = 2, rendicionId = 1, monto = 5_000, estado = EstadoGasto.APROBADO_FINAL, medio = MedioPago.TARJETA_CORPORATIVA),
            Datos.gasto(id = 3, rendicionId = 2, monto = 10_000, estado = EstadoGasto.APROBADO_FINAL),
            Datos.gasto(id = 4, rendicionId = 3, monto = 10_000, estado = EstadoGasto.APROBADO_FINAL)
        ))
        every { usuarioRepo.todos() } returns flowOf(listOf(Datos.usuario(id = 1), Datos.usuario(id = 2, nombre = "Ana Rojas")))
    }

    private fun crear() = PagoViewModel(sesion(9), rendicionRepo, gastoRepo, usuarioRepo)

    @Test
    fun seleccionar_sumaElReembolso_yDesmarcar_loResta() = runTest {
        val vm = crear()
        observar(vm.estado)
        assertFalse(vm.estado.value.cargando)
        assertEquals(3, vm.estado.value.pendientes.size)

        vm.onSeleccionar(1)
        vm.onSeleccionar(2)
        assertEquals(20_000, vm.estado.value.total)           // la tarjeta no se reembolsa

        vm.onSeleccionar(1)
        assertEquals(setOf(2L), vm.estado.value.seleccionadas)
        assertEquals(10_000, vm.estado.value.total)
    }

    @Test
    fun numeroOperacion_enMayusculasYMaximo20() = runTest {
        val vm = crear()
        observar(vm.estado)
        vm.onNumeroOperacionChange("op-1234567890123456789999")
        assertEquals("OP-12345678901234567", vm.estado.value.numeroOperacion)
    }

    @Test
    fun sinSeleccionNiNumero_daErrores() = runTest {
        val vm = crear()
        observar(vm.estado)

        vm.onRegistrar()

        assertNotNull(vm.estado.value.errores.seleccion)
        assertNotNull(vm.estado.value.errores.numeroOperacion)
        coVerify(exactly = 0) { rendicionRepo.registrarPago(any(), any()) }
    }

    @Test
    fun rendicionesDeDistintosTecnicos_noSePaganJuntas() = runTest {
        val vm = crear()
        observar(vm.estado)
        vm.onSeleccionar(1)
        vm.onSeleccionar(3)
        vm.onNumeroOperacionChange("OP-123456")

        vm.onRegistrar()

        assertEquals("Solo puedes pagar juntas rendiciones del mismo técnico", vm.estado.value.errores.seleccion)
    }

    @Test
    fun despuesDeIntentar_seRevalidaAlEscribir() = runTest {
        val vm = crear()
        observar(vm.estado)
        vm.onRegistrar()
        vm.onNumeroOperacionChange("OP-123456")
        assertNull(vm.estado.value.errores.numeroOperacion)
        vm.onObservacionChange("x".repeat(201))
        assertNotNull(vm.estado.value.errores.observacion)
    }

    @Test
    fun registrar_correcto_mandaElPagoYLimpiaElFormulario() = runTest {
        val pago = slot<Pago>()
        val rendiciones = slot<List<Rendicion>>()
        coEvery { rendicionRepo.registrarPago(capture(pago), capture(rendiciones)) } just Runs
        val vm = crear()
        observar(vm.estado)
        vm.onSeleccionar(1)
        vm.onSeleccionar(2)
        vm.onNumeroOperacionChange("OP-123456")

        vm.onRegistrar()

        assertEquals(20_000, pago.captured.monto)
        assertEquals("OP-123456", pago.captured.numeroOperacion)
        assertEquals(9L, pago.captured.usuarioFinanzasId)
        assertNull(pago.captured.observacion)
        assertEquals(listOf(1L, 2L), rendiciones.captured.map { it.id })
        assertEquals("Pago OP-123456 registrado: 2 rendición(es) quedaron pagadas", vm.estado.value.mensaje)
        assertTrue(vm.estado.value.seleccionadas.isEmpty())
        assertEquals("", vm.estado.value.numeroOperacion)
    }

    @Test
    fun errorDelServidor_muestraAviso_yConservaElFormulario() = runTest {
        val avisos = capturarAvisos()
        coEvery { rendicionRepo.registrarPago(any(), any()) } throws errorHttp(409, "Solo se pagan rendiciones aprobadas por Finanzas")
        val vm = crear()
        observar(vm.estado)
        vm.onSeleccionar(1)
        vm.onNumeroOperacionChange("OP-123456")

        vm.onRegistrar()

        assertFalse(vm.estado.value.guardando)
        assertEquals(setOf(1L), vm.estado.value.seleccionadas)
        assertEquals(listOf("Solo se pagan rendiciones aprobadas por Finanzas"), avisos)
    }
}
