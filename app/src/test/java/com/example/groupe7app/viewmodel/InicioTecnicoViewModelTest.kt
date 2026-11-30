package com.example.groupe7app.viewmodel

import com.example.groupe7app.Datos
import com.example.groupe7app.MainDispatcherRule
import com.example.groupe7app.model.enums.EstadoGasto
import com.example.groupe7app.model.enums.EstadoRendicion
import com.example.groupe7app.model.repository.GastoRepository
import com.example.groupe7app.model.repository.RendicionRepository
import com.example.groupe7app.model.repository.UsuarioRepository
import com.example.groupe7app.observar
import com.example.groupe7app.sesion
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test

class InicioTecnicoViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val usuarioRepo = mockk<UsuarioRepository>()
    private val rendicionRepo = mockk<RendicionRepository>()
    private val gastoRepo = mockk<GastoRepository>()

    @Test
    fun resumenDelMes_sumaPorEstado() = runTest {
        // Vienen de la más nueva a la más antigua
        every { usuarioRepo.obtener(1) } returns flowOf(Datos.usuario())
        every { rendicionRepo.misRendiciones(1) } returns flowOf(listOf(
            Datos.rendicion(id = 7, estado = EstadoRendicion.BORRADOR),
            Datos.rendicion(id = 6, estado = EstadoRendicion.OBSERVADA),
            Datos.rendicion(id = 5, estado = EstadoRendicion.PAGADA),
            Datos.rendicion(id = 4, estado = EstadoRendicion.APROBADA_FINANZAS),
            Datos.rendicion(id = 3, estado = EstadoRendicion.APROBADA_JEFATURA),
            Datos.rendicion(id = 2, estado = EstadoRendicion.ENVIADA),
            Datos.rendicion(id = 1, estado = EstadoRendicion.BORRADOR)
        ))
        every { gastoRepo.deUsuario(1) } returns flowOf(listOf(
            Datos.gasto(id = 1, rendicionId = 7, monto = 1_000),
            Datos.gasto(id = 2, rendicionId = 1, monto = 2_000),
            Datos.gasto(id = 3, rendicionId = 2, monto = 3_000),
            Datos.gasto(id = 4, rendicionId = 3, monto = 4_000),
            Datos.gasto(id = 5, rendicionId = 4, monto = 5_000),
            Datos.gasto(id = 6, rendicionId = 5, monto = 6_000),
            Datos.gasto(id = 7, rendicionId = 6, monto = 7_000, estado = EstadoGasto.OBSERVADO),
            Datos.gasto(id = 8, rendicionId = 6, monto = 8_000, estado = EstadoGasto.APROBADO)
        ))

        val vm = InicioTecnicoViewModel(sesion(1), usuarioRepo, rendicionRepo, gastoRepo)
        observar(vm.estado)
        val e = vm.estado.value

        assertEquals("Matías Soto", e.nombre)
        assertEquals(3_000, e.resumen.enBorrador)          // 1.000 + 2.000
        assertEquals(7_000, e.resumen.enAprobacion)        // ENVIADA + APROBADA_JEFATURA
        assertEquals(5_000, e.resumen.porReembolsar)
        assertEquals(6_000, e.resumen.reembolsado)
        assertEquals(1, e.observadas.size)
        assertEquals(1, e.observadas.first().cantidadGastos)  // solo cuenta los OBSERVADOS
        assertEquals(7L, e.enCurso?.rendicion?.id)          // el borrador más nuevo
        assertEquals(false, e.cargando)
    }

    @Test
    fun sinRendiciones_noHayEnCurso() = runTest {
        every { usuarioRepo.obtener(1) } returns flowOf(null)
        every { rendicionRepo.misRendiciones(1) } returns flowOf(emptyList())
        every { gastoRepo.deUsuario(1) } returns flowOf(emptyList())

        val vm = InicioTecnicoViewModel(sesion(1), usuarioRepo, rendicionRepo, gastoRepo)
        observar(vm.estado)

        assertNull(vm.estado.value.enCurso)
        assertEquals("", vm.estado.value.nombre)
        assertEquals(ResumenMes(), vm.estado.value.resumen)
    }
}
