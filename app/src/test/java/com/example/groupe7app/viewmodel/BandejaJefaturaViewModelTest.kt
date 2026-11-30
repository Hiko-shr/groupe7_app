package com.example.groupe7app.viewmodel

import com.example.groupe7app.Datos
import com.example.groupe7app.MainDispatcherRule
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
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import java.time.LocalDateTime

class BandejaJefaturaViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val rendicionRepo = mockk<RendicionRepository>()
    private val gastoRepo = mockk<GastoRepository>()
    private val usuarioRepo = mockk<UsuarioRepository>()

    @Test
    fun pendientes_conTecnicoTotalAlertasYDiasDeEspera() = runTest {
        every { rendicionRepo.bandejaJefatura(5) } returns flowOf(listOf(
            Datos.rendicion(id = 1, estado = EstadoRendicion.ENVIADA, usuarioId = 1,
                fechaEnvio = LocalDateTime.now().minusDays(3)),
            Datos.rendicion(id = 2, estado = EstadoRendicion.ENVIADA, usuarioId = 8)     // técnico desconocido, sin fecha
        ))
        every { gastoRepo.deEquipo(5) } returns flowOf(listOf(
            Datos.gasto(id = 1, rendicionId = 1, monto = 92_000, admitido = 80_000),          // supera el tope
            Datos.gasto(id = 2, rendicionId = 1, monto = 20_000, justificacion = "Viaje largo"), // con justificación
            Datos.gasto(id = 3, rendicionId = 1, monto = 8_000)
        ))
        every { usuarioRepo.deEquipo(5) } returns flowOf(listOf(Datos.usuario(id = 1, nombre = "Matías Soto")))

        val vm = BandejaJefaturaViewModel(sesion(5), rendicionRepo, gastoRepo, usuarioRepo)
        observar(vm.estado)
        val e = vm.estado.value

        assertFalse(e.cargando)
        val primera = e.pendientes[0]
        assertEquals("Matías Soto", primera.tecnico)
        assertEquals(3, primera.cantidadGastos)
        assertEquals(120_000, primera.total)
        assertEquals(2, primera.alertas)
        assertEquals(3, primera.diasEspera)

        val segunda = e.pendientes[1]
        assertEquals("", segunda.tecnico)
        assertEquals(0, segunda.cantidadGastos)
        assertEquals(0, segunda.diasEspera)
    }
}
