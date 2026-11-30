package com.example.groupe7app.viewmodel

import com.example.groupe7app.Datos
import com.example.groupe7app.MainDispatcherRule
import com.example.groupe7app.model.enums.EstadoRendicion
import com.example.groupe7app.model.repository.GastoRepository
import com.example.groupe7app.model.repository.RendicionRepository
import com.example.groupe7app.observar
import com.example.groupe7app.sesion
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class MisRendicionesViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val rendicionRepo = mockk<RendicionRepository>()
    private val gastoRepo = mockk<GastoRepository>()

    private val rendiciones = listOf(
        Datos.rendicion(id = 1, estado = EstadoRendicion.BORRADOR),
        Datos.rendicion(id = 2, estado = EstadoRendicion.ENVIADA),
        Datos.rendicion(id = 3, estado = EstadoRendicion.OBSERVADA),
        Datos.rendicion(id = 4, estado = EstadoRendicion.APROBADA_FINANZAS),
        Datos.rendicion(id = 5, estado = EstadoRendicion.PAGADA)
    )
    private val gastos = listOf(
        Datos.gasto(id = 1, rendicionId = 1, monto = 10_000),
        Datos.gasto(id = 2, rendicionId = 1, monto = 5_000),
        Datos.gasto(id = 3, rendicionId = 2, monto = 20_000)
    )

    private fun crear(): MisRendicionesViewModel {
        every { rendicionRepo.misRendiciones(1) } returns flowOf(rendiciones)
        every { gastoRepo.deUsuario(1) } returns flowOf(gastos)
        return MisRendicionesViewModel(sesion(1), rendicionRepo, gastoRepo)
    }

    @Test
    fun todas_conCantidadYTotalDeGastos() = runTest {
        val vm = crear()
        observar(vm.estado)

        val e = vm.estado.value
        assertFalse(e.cargando)
        assertEquals(5, e.rendiciones.size)
        val primera = e.rendiciones.first { it.rendicion.id == 1L }
        assertEquals(2, primera.cantidadGastos)
        assertEquals(15_000, primera.total)
        assertEquals(0, e.rendiciones.first { it.rendicion.id == 5L }.cantidadGastos)
    }

    @Test
    fun filtros() = runTest {
        val vm = crear()
        observar(vm.estado)

        vm.onFiltro(FiltroEstado.BORRADOR)
        assertEquals(listOf(1L), vm.estado.value.rendiciones.map { it.rendicion.id })

        vm.onFiltro(FiltroEstado.EN_APROBACION)
        assertEquals(listOf(2L, 4L), vm.estado.value.rendiciones.map { it.rendicion.id })

        vm.onFiltro(FiltroEstado.OBSERVADAS)
        assertEquals(listOf(3L), vm.estado.value.rendiciones.map { it.rendicion.id })
        assertEquals(FiltroEstado.OBSERVADAS, vm.estado.value.filtro)
        assertEquals("Observadas", FiltroEstado.OBSERVADAS.etiqueta)
    }

    @Test
    fun sinSesion_quedaCargando() = runTest {
        val vm = MisRendicionesViewModel(sesion(null), rendicionRepo, gastoRepo)
        observar(vm.estado)
        assertTrue(vm.estado.value.cargando)
    }
}
