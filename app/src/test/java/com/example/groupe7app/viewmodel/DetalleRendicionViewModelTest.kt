package com.example.groupe7app.viewmodel

import com.example.groupe7app.Datos
import com.example.groupe7app.MainDispatcherRule
import com.example.groupe7app.errorHttp
import com.example.groupe7app.model.entity.Gasto
import com.example.groupe7app.model.entity.Rendicion
import com.example.groupe7app.model.enums.EstadoGasto
import com.example.groupe7app.model.enums.EstadoRendicion
import com.example.groupe7app.model.enums.MedioPago
import com.example.groupe7app.model.repository.CatalogoRepository
import com.example.groupe7app.model.repository.GastoRepository
import com.example.groupe7app.model.repository.RendicionRepository
import com.example.groupe7app.observar
import com.example.groupe7app.sesion
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
import io.mockk.Runs
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class DetalleRendicionViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val rendicionRepo = mockk<RendicionRepository>()
    private val gastoRepo = mockk<GastoRepository>()
    private val catalogoRepo = mockk<CatalogoRepository>()

    // Combustible: 92.000 con tope 80.000 (exceso 12.000), pagado con dinero propio.
    // Peaje: 10.000 con tarjeta, de una categoría que ya no existe.
    private val gastosNormales = listOf(
        Datos.gasto(id = 1, categoriaId = 1, monto = 92_000, admitido = 80_000, medio = MedioPago.DINERO_PROPIO),
        Datos.gasto(id = 2, categoriaId = 99, monto = 10_000, medio = MedioPago.TARJETA_CORPORATIVA)
    )

    private fun crear(
        rendicion: Rendicion = Datos.rendicion(id = 1),
        gastos: List<Gasto> = gastosNormales
    ): DetalleRendicionViewModel {
        every { rendicionRepo.obtener(1) } returns flowOf(rendicion)
        every { rendicionRepo.historial(1) } returns flowOf(emptyList())
        every { gastoRepo.deRendicion(1) } returns flowOf(gastos)
        every { catalogoRepo.categorias } returns flowOf(listOf(Datos.categoria(id = 1, nombre = "Combustible")))
        return DetalleRendicionViewModel(sesion(1), rendicionRepo, gastoRepo, catalogoRepo)
    }

    @Test
    fun antesDeCargar_noMuestraNada() = runTest {
        val vm = crear()
        observar(vm.estado)
        assertNull(vm.estado.value.rendicion)
    }

    @Test
    fun calculaTotalesExcesoYReembolso() = runTest {
        val vm = crear()
        observar(vm.estado)
        vm.cargar(1)
        val e = vm.estado.value

        assertEquals(102_000, e.total)
        assertEquals(12_000, e.exceso)
        assertEquals(80_000, e.reembolsoEstimado)            // solo dinero propio y hasta el tope
        assertEquals(92_000, e.totalesPorMedio[MedioPago.DINERO_PROPIO])
        assertEquals(10_000, e.totalesPorMedio[MedioPago.TARJETA_CORPORATIVA])
        assertEquals(listOf("Combustible", "Sin categoría"), e.gastos.map { it.categoria })
        assertTrue(e.editable)
    }

    @Test
    fun enviada_noEsEditable() = runTest {
        val vm = crear(rendicion = Datos.rendicion(id = 1, estado = EstadoRendicion.ENVIADA))
        observar(vm.estado)
        vm.cargar(1)
        assertFalse(vm.estado.value.editable)
    }

    @Test
    fun enviar_sinGastos_muestraError() = runTest {
        val vm = crear(gastos = emptyList())
        observar(vm.estado)
        vm.cargar(1)

        vm.onEnviarClick()

        assertEquals("Agrega al menos un gasto antes de enviar", vm.estado.value.errorEnvio)
        assertFalse(vm.estado.value.mostrarConfirmacion)
    }

    @Test
    fun enviar_conObservacionSinResponder_muestraError() = runTest {
        val vm = crear(gastos = listOf(Datos.gasto(estado = EstadoGasto.OBSERVADO, respuesta = null)))
        observar(vm.estado)
        vm.cargar(1)

        vm.onEnviarClick()

        assertEquals("Responde las observaciones de la jefatura antes de reenviar", vm.estado.value.errorEnvio)
    }

    @Test
    fun enviar_abreYCierraLaConfirmacion() = runTest {
        val vm = crear()
        observar(vm.estado)
        vm.cargar(1)

        vm.onEnviarClick()
        assertTrue(vm.estado.value.mostrarConfirmacion)
        vm.onCancelarEnvio()
        assertFalse(vm.estado.value.mostrarConfirmacion)
    }

    @Test
    fun confirmarEnvio_llamaAlServidor() = runTest {
        coEvery { rendicionRepo.enviar(any(), any(), any()) } just Runs
        val vm = crear()
        observar(vm.estado)
        vm.cargar(1)

        vm.onEnviarClick()
        vm.onConfirmarEnvio()

        assertTrue(vm.estado.value.enviada)
        assertFalse(vm.estado.value.mostrarConfirmacion)
        coVerify { rendicionRepo.enviar(match { it.id == 1L }, 1, null) }
    }

    @Test
    fun confirmarEnvio_conError_muestraElMensajeDelServidor() = runTest {
        coEvery { rendicionRepo.enviar(any(), any(), any()) } throws errorHttp(409, "La rendición ya no se puede modificar")
        val vm = crear()
        observar(vm.estado)
        vm.cargar(1)

        vm.onConfirmarEnvio()

        assertEquals("La rendición ya no se puede modificar", vm.estado.value.errorEnvio)
        assertFalse(vm.estado.value.enviada)
    }
}
