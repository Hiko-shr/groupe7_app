package com.example.groupe7app.viewmodel

import com.example.groupe7app.Datos
import com.example.groupe7app.MainDispatcherRule
import com.example.groupe7app.capturarAvisos
import com.example.groupe7app.errorHttp
import com.example.groupe7app.model.enums.EstadoGasto
import com.example.groupe7app.model.enums.EstadoRendicion
import com.example.groupe7app.model.enums.MedioPago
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

// Bandeja de Finanzas, sus funciones de cálculo y la revisión final
class FinanzasViewModelsTest {

    @get:Rule val main = MainDispatcherRule()

    private val rendicionRepo = mockk<RendicionRepository>()
    private val gastoRepo = mockk<GastoRepository>()
    private val catalogoRepo = mockk<CatalogoRepository>()
    private val usuarioRepo = mockk<UsuarioRepository>()

    // Rendición 1: aprobado 70.000 (dinero propio) + 30.000 (tarjeta) + uno rechazado
    private val gastos = listOf(
        Datos.gasto(id = 1, rendicionId = 1, monto = 80_000, estado = EstadoGasto.APROBADO, montoAprobado = 70_000),
        Datos.gasto(id = 2, rendicionId = 1, monto = 30_000, estado = EstadoGasto.APROBADO, medio = MedioPago.TARJETA_CORPORATIVA),
        Datos.gasto(id = 3, rendicionId = 1, monto = 15_000, estado = EstadoGasto.RECHAZADO)
    )

    // ---------- Funciones de cálculo ----------
    @Test
    fun montoAprobado_usaLoQueFijoLaJefatura_oLoAdmitido_yRechazadoEsCero() {
        assertEquals(70_000, montoAprobado(gastos[0]))
        assertEquals(30_000, montoAprobado(gastos[1]))
        assertEquals(0, montoAprobado(gastos[2]))
        assertEquals(9_000, montoAprobado(Datos.gasto(monto = 10_000, admitido = 9_000, estado = EstadoGasto.APROBADO_FINAL)))
    }

    @Test
    fun montoReembolso_soloDineroPropio() {
        assertEquals(70_000, montoReembolso(gastos))
    }

    // ---------- Bandeja ----------
    @Test
    fun bandeja_juntaRendicionGastosYTecnico() = runTest {
        every { rendicionRepo.porEstado(EstadoRendicion.APROBADA_JEFATURA) } returns
            flowOf(listOf(Datos.rendicion(id = 1, estado = EstadoRendicion.APROBADA_JEFATURA)))
        every { gastoRepo.deRendicionesEnEstado(EstadoRendicion.APROBADA_JEFATURA) } returns flowOf(gastos)
        every { usuarioRepo.todos() } returns flowOf(listOf(Datos.usuario()))

        val vm = BandejaFinanzasViewModel(rendicionRepo, gastoRepo, usuarioRepo)
        observar(vm.estado)
        val r = vm.estado.value.rendiciones.single()

        assertFalse(vm.estado.value.cargando)
        assertEquals("Matías Soto", r.tecnico)
        assertEquals(3, r.cantidadGastos)
        assertEquals(100_000, r.aprobado)
        assertEquals(70_000, r.reembolso)
    }

    // ---------- Revisión final ----------
    private fun revision(estado: EstadoRendicion = EstadoRendicion.APROBADA_JEFATURA): RevisionFinanzasViewModel {
        every { rendicionRepo.obtener(1) } returns flowOf(Datos.rendicion(id = 1, estado = estado))
        every { gastoRepo.deRendicion(1) } returns flowOf(gastos)
        every { catalogoRepo.categorias } returns flowOf(listOf(Datos.categoria()))
        every { usuarioRepo.obtener(1) } returns flowOf(Datos.usuario())
        return RevisionFinanzasViewModel(sesion(9), rendicionRepo, gastoRepo, catalogoRepo, usuarioRepo)
            .also { it.cargar(1) }
    }

    @Test
    fun revision_muestraTotales() = runTest {
        val vm = revision()
        observar(vm.estado)
        assertEquals(100_000, vm.estado.value.aprobado)
        assertEquals(70_000, vm.estado.value.reembolso)
        assertEquals("Matías Soto", vm.estado.value.tecnico)
        assertTrue(vm.estado.value.editable)
    }

    @Test
    fun revision_yaAprobada_noEsEditable() = runTest {
        val vm = revision(EstadoRendicion.APROBADA_FINANZAS)
        observar(vm.estado)
        assertFalse(vm.estado.value.editable)
    }

    @Test
    fun aprobar() = runTest {
        coEvery { rendicionRepo.aprobarFinanzas(any(), any()) } just Runs
        val vm = revision()
        observar(vm.estado)

        vm.onAbrirDialogo(DialogoFinanzas.APROBAR)
        assertEquals(DialogoFinanzas.APROBAR, vm.estado.value.dialogo)
        vm.onConfirmar()

        assertTrue(vm.estado.value.finalizada)
        assertNull(vm.estado.value.dialogo)
        coVerify { rendicionRepo.aprobarFinanzas(match { it.id == 1L }, 9) }
    }

    @Test
    fun rechazar_exigeComentario() = runTest {
        coEvery { rendicionRepo.cambiarEstado(any(), any(), any(), any()) } just Runs
        val vm = revision()
        observar(vm.estado)

        vm.onAbrirDialogo(DialogoFinanzas.RECHAZAR)
        vm.onComentarioChange("no")
        vm.onConfirmar()
        assertNotNull(vm.estado.value.errorComentario)
        coVerify(exactly = 0) { rendicionRepo.cambiarEstado(any(), any(), any(), any()) }

        vm.onComentarioChange("  Fuera de la política de viajes  ")
        assertNull(vm.estado.value.errorComentario)
        vm.onConfirmar()
        coVerify { rendicionRepo.cambiarEstado(any(), EstadoRendicion.RECHAZADA, 9, "Fuera de la política de viajes") }
        assertTrue(vm.estado.value.finalizada)
    }

    @Test
    fun cerrarDialogo_yConfirmarSinDialogo_noHaceNada() = runTest {
        val vm = revision()
        observar(vm.estado)

        vm.onAbrirDialogo(DialogoFinanzas.APROBAR)
        vm.onCerrarDialogo()
        assertNull(vm.estado.value.dialogo)
        vm.onConfirmar()
        coVerify(exactly = 0) { rendicionRepo.aprobarFinanzas(any(), any()) }
    }

    @Test
    fun errorDelServidor_muestraAviso() = runTest {
        val avisos = capturarAvisos()
        coEvery { rendicionRepo.aprobarFinanzas(any(), any()) } throws errorHttp(409, "La rendición no está aprobada por la jefatura")
        val vm = revision()
        observar(vm.estado)

        vm.onAbrirDialogo(DialogoFinanzas.APROBAR)
        vm.onConfirmar()

        assertFalse(vm.estado.value.finalizada)
        assertNull(vm.estado.value.dialogo)
        assertEquals(listOf("La rendición no está aprobada por la jefatura"), avisos)
    }
}
