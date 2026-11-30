package com.example.groupe7app.viewmodel

import com.example.groupe7app.Datos
import com.example.groupe7app.MainDispatcherRule
import com.example.groupe7app.capturarAvisos
import com.example.groupe7app.errorHttp
import com.example.groupe7app.model.entity.Gasto
import com.example.groupe7app.model.entity.Rendicion
import com.example.groupe7app.model.enums.EstadoGasto
import com.example.groupe7app.model.enums.EstadoRendicion
import com.example.groupe7app.model.repository.CatalogoRepository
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
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class RevisionRendicionViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val rendicionRepo = mockk<RendicionRepository>()
    private val gastoRepo = mockk<GastoRepository>()
    private val catalogoRepo = mockk<CatalogoRepository>()
    private val usuarioRepo = mockk<UsuarioRepository>()

    private fun crear(vararg estados: EstadoGasto, rendicion: Rendicion? = Datos.rendicion(id = 1, estado = EstadoRendicion.ENVIADA)): RevisionRendicionViewModel {
        val gastos: List<Gasto> = estados.mapIndexed { i, e -> Datos.gasto(id = i + 1L, monto = 10_000, estado = e) }
        every { rendicionRepo.obtener(1) } returns flowOf(rendicion)
        every { gastoRepo.deRendicion(1) } returns flowOf(gastos)
        every { catalogoRepo.categorias } returns flowOf(listOf(Datos.categoria()))
        every { usuarioRepo.obtener(1) } returns flowOf(Datos.usuario())
        return RevisionRendicionViewModel(sesion(5), rendicionRepo, gastoRepo, catalogoRepo, usuarioRepo)
            .also { it.cargar(1) }
    }

    @Test
    fun conGastosSinRevisar_noSePuedeFinalizar() = runTest {
        val vm = crear(EstadoGasto.APROBADO, EstadoGasto.ENVIADO)
        observar(vm.estado)

        assertEquals("Matías Soto", vm.estado.value.tecnico)
        assertEquals(20_000, vm.estado.value.total)
        assertEquals(1, vm.estado.value.resueltos)
        assertFalse(vm.estado.value.puedeFinalizar)
        vm.onFinalizarClick()
        assertFalse(vm.estado.value.mostrarConfirmacion)
    }

    @Test
    fun resultado_segunLasDecisiones() = runTest {
        val aprobada = crear(EstadoGasto.APROBADO, EstadoGasto.RECHAZADO)
        observar(aprobada.estado)
        assertEquals(EstadoRendicion.APROBADA_JEFATURA, aprobada.estado.value.resultado)

        val observada = crear(EstadoGasto.APROBADO, EstadoGasto.OBSERVADO)
        observar(observada.estado)
        assertEquals(EstadoRendicion.OBSERVADA, observada.estado.value.resultado)

        val rechazada = crear(EstadoGasto.RECHAZADO, EstadoGasto.RECHAZADO)
        observar(rechazada.estado)
        assertEquals(EstadoRendicion.RECHAZADA, rechazada.estado.value.resultado)
    }

    @Test
    fun finalizar_abreYCierraLaConfirmacion() = runTest {
        val vm = crear(EstadoGasto.APROBADO)
        observar(vm.estado)

        assertTrue(vm.estado.value.puedeFinalizar)
        vm.onFinalizarClick()
        assertTrue(vm.estado.value.mostrarConfirmacion)
        vm.onCancelar()
        assertFalse(vm.estado.value.mostrarConfirmacion)
    }

    @Test
    fun confirmar_aprobada() = runTest {
        coEvery { rendicionRepo.cambiarEstado(any(), any(), any(), any()) } just Runs
        val vm = crear(EstadoGasto.APROBADO)
        observar(vm.estado)

        vm.onFinalizarClick()
        vm.onConfirmar()

        assertTrue(vm.estado.value.finalizada)
        coVerify { rendicionRepo.cambiarEstado(any(), EstadoRendicion.APROBADA_JEFATURA, 5, "Aprobada por jefatura") }
    }

    @Test
    fun confirmar_observadaYRechazada_llevanSuComentario() = runTest {
        coEvery { rendicionRepo.cambiarEstado(any(), any(), any(), any()) } just Runs

        val observada = crear(EstadoGasto.OBSERVADO)
        observar(observada.estado)
        observada.onConfirmar()
        coVerify { rendicionRepo.cambiarEstado(any(), EstadoRendicion.OBSERVADA, 5, "Devuelta al técnico con observaciones") }

        val rechazada = crear(EstadoGasto.RECHAZADO)
        observar(rechazada.estado)
        rechazada.onConfirmar()
        coVerify { rendicionRepo.cambiarEstado(any(), EstadoRendicion.RECHAZADA, 5, "Rechazada por jefatura") }
    }

    @Test
    fun confirmar_conError_muestraAviso() = runTest {
        val avisos = capturarAvisos()
        coEvery { rendicionRepo.cambiarEstado(any(), any(), any(), any()) } throws errorHttp(409, "Quedan gastos sin revisar")
        val vm = crear(EstadoGasto.APROBADO)
        observar(vm.estado)

        vm.onFinalizarClick()
        vm.onConfirmar()

        assertFalse(vm.estado.value.finalizada)
        assertFalse(vm.estado.value.mostrarConfirmacion)
        assertEquals(listOf("Quedan gastos sin revisar"), avisos)
    }

    @Test
    fun rendicionInexistente_noHaceNada() = runTest {
        val vm = crear(rendicion = null)
        observar(vm.estado)

        assertEquals("", vm.estado.value.tecnico)
        vm.onConfirmar()
        coVerify(exactly = 0) { rendicionRepo.cambiarEstado(any(), any(), any(), any()) }
    }
}
