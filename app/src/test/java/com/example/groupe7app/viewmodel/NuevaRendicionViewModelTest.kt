package com.example.groupe7app.viewmodel

import com.example.groupe7app.MainDispatcherRule
import com.example.groupe7app.capturarAvisos
import com.example.groupe7app.errorHttp
import com.example.groupe7app.model.entity.CentroCosto
import com.example.groupe7app.model.entity.Rendicion
import com.example.groupe7app.model.enums.TipoRendicion
import com.example.groupe7app.model.repository.CatalogoRepository
import com.example.groupe7app.model.repository.RendicionRepository
import com.example.groupe7app.sesion
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import java.time.LocalDate

class NuevaRendicionViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val rendicionRepo = mockk<RendicionRepository>()
    private val catalogoRepo = mockk<CatalogoRepository>()
    private val hoy = LocalDate.now()

    private fun crear(usuarioId: Long? = 1): NuevaRendicionViewModel {
        every { catalogoRepo.centrosCosto } returns flowOf(listOf(CentroCosto("CC-SERV-SUR", "Servicio Sur")))
        return NuevaRendicionViewModel(sesion(usuarioId), rendicionRepo, catalogoRepo)
    }

    private fun NuevaRendicionViewModel.llenar() {
        onTituloChange("  Visita Los Ángeles  ")
        onDesdeChange(hoy.minusDays(2))
        onHastaChange(hoy)
        onCentroCostoChange("CC-SERV-SUR")
        onObservacionChange("   ")
    }

    @Test
    fun alCrear_cargaLosCentrosDeCosto() {
        assertEquals(1, crear().estado.value.centros.size)
    }

    @Test
    fun formularioVacio_muestraErrores_yNoGuarda() = runTest {
        val vm = crear()
        vm.onGuardar()

        val errores = vm.estado.value.errores
        assertNotNull(errores.titulo)
        assertNotNull(errores.periodo)
        assertNotNull(errores.centroCosto)
        coVerify(exactly = 0) { rendicionRepo.crear(any()) }
    }

    @Test
    fun despuesDeIntentar_seRevalidaAlEscribir() = runTest {
        val vm = crear()
        vm.onGuardar()
        vm.onTituloChange("Visita Los Ángeles")
        assertNull(vm.estado.value.errores.titulo)
    }

    @Test
    fun comision_exigeDestino() = runTest {
        val vm = crear()
        vm.llenar()
        vm.onTipoChange(TipoRendicion.COMISION_SERVICIO)
        vm.onGuardar()
        assertNotNull(vm.estado.value.errores.destino)
    }

    @Test
    fun datosValidos_creaLaRendicion() = runTest {
        val enviada = slot<Rendicion>()
        coEvery { rendicionRepo.crear(capture(enviada)) } returns 9L
        val vm = crear()
        vm.llenar()

        vm.onGuardar()

        assertEquals(9L, vm.estado.value.guardadaId)
        assertFalse(vm.estado.value.guardando)
        with(enviada.captured) {
            assertEquals("", numero)                    // lo asigna el servidor
            assertEquals(1L, usuarioId)
            assertEquals("Visita Los Ángeles", titulo)  // sin espacios
            assertNull(destino)                         // no es comisión
            assertNull(observacion)                     // vacía → null
        }
    }

    @Test
    fun comisionConDestino_loGuarda() = runTest {
        val enviada = slot<Rendicion>()
        coEvery { rendicionRepo.crear(capture(enviada)) } returns 9L
        val vm = crear()
        vm.llenar()
        vm.onTipoChange(TipoRendicion.COMISION_SERVICIO)
        vm.onDestinoChange(" Los Ángeles ")

        vm.onGuardar()

        assertEquals("Los Ángeles", enviada.captured.destino)
    }

    @Test
    fun errorDelServidor_seMuestraEnElAviso() = runTest {
        val avisos = capturarAvisos()
        coEvery { rendicionRepo.crear(any()) } throws errorHttp(400, "El período no puede superar 31 días")
        val vm = crear()
        vm.llenar()

        vm.onGuardar()

        assertNull(vm.estado.value.guardadaId)
        assertFalse(vm.estado.value.guardando)
        assertEquals(listOf("El período no puede superar 31 días"), avisos)
    }

    @Test
    fun sinSesion_noGuarda() = runTest {
        val vm = crear(usuarioId = null)
        vm.llenar()
        vm.onGuardar()
        coVerify(exactly = 0) { rendicionRepo.crear(any()) }
    }
}
