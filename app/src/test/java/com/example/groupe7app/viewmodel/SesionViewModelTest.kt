package com.example.groupe7app.viewmodel

import com.example.groupe7app.Datos
import com.example.groupe7app.MainDispatcherRule
import com.example.groupe7app.model.preferences.SessionManager
import com.example.groupe7app.model.repository.UsuarioRepository
import com.example.groupe7app.observar
import com.example.groupe7app.sesion
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class SesionViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val repo = mockk<UsuarioRepository>()

    @Test
    fun alAbrir_parteEnCargando() {
        val vm = SesionViewModel(sesion(null), repo)
        assertEquals(EstadoSesion.Cargando, vm.estado.value)
    }

    @Test
    fun sinUsuarioGuardado_vaAlLogin() = runTest {
        val vm = SesionViewModel(sesion(null), repo)
        observar(vm.estado)
        assertEquals(EstadoSesion.SinSesion, vm.estado.value)
    }

    @Test
    fun conUsuarioGuardado_quedaActiva() = runTest {
        every { repo.obtener(1) } returns flowOf(Datos.usuario())
        val vm = SesionViewModel(sesion(1), repo)
        observar(vm.estado)

        val estado = vm.estado.value
        assertTrue(estado is EstadoSesion.Activa)
        assertEquals("Matías Soto", (estado as EstadoSesion.Activa).usuario.nombre)
    }

    @Test
    fun usuarioQueYaNoExiste_vaAlLogin() = runTest {
        every { repo.obtener(1) } returns flowOf(null)
        val vm = SesionViewModel(sesion(1), repo)
        observar(vm.estado)
        assertEquals(EstadoSesion.SinSesion, vm.estado.value)
    }

    @Test
    fun tema_seLeeYSeGuardaEnDataStore() = runTest {
        val session: SessionManager = sesion(null)
        every { session.temaOscuro } returns flowOf(true)
        val vm = SesionViewModel(session, repo)
        observar(vm.temaOscuro)

        assertEquals(true, vm.temaOscuro.value)
        vm.cambiarTema(false)
        coVerify { session.setTemaOscuro(false) }
    }

    @Test
    fun cerrarSesion_borraElUsuarioGuardado() = runTest {
        val session = sesion(1)
        val vm = SesionViewModel(session, repo)
        vm.cerrarSesion()
        coVerify { session.cerrarSesion() }
    }
}
