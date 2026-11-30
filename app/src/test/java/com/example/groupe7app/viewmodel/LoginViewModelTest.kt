package com.example.groupe7app.viewmodel

import com.example.groupe7app.Datos
import com.example.groupe7app.MainDispatcherRule
import com.example.groupe7app.model.enums.Rol
import com.example.groupe7app.model.repository.UsuarioRepository
import com.example.groupe7app.sesion
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class LoginViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val repo = mockk<UsuarioRepository>()
    private val session = sesion(null)
    private val vm by lazy { LoginViewModel(repo, session) }     // se crea dentro de cada prueba

    private fun escribir(correo: String, clave: String) {
        vm.onCorreoChange(correo)
        vm.onClaveChange(clave)
    }

    @Test
    fun formularioVacio_muestraErrores_yNoLlamaAlServidor() = runTest {
        vm.onIngresar()

        val e = vm.estado.value
        assertNotNull(e.errores.correo)
        assertNotNull(e.errores.clave)
        assertTrue(e.intentoEnviar)
        coVerify(exactly = 0) { repo.autenticar(any(), any()) }
    }

    @Test
    fun antesDelPrimerIntento_noValidaMientrasEscribe() {
        vm.onCorreoChange("malo")
        assertNull(vm.estado.value.errores.correo)
    }

    @Test
    fun despuesDelPrimerIntento_validaMientrasEscribe() {
        vm.onIngresar()
        vm.onCorreoChange("malo")
        assertNotNull(vm.estado.value.errores.correo)
        vm.onCorreoChange("matias@teqmed.cl")
        assertNull(vm.estado.value.errores.correo)
        vm.onClaveChange("Teq12345")
        assertNull(vm.estado.value.errores.clave)
    }

    @Test
    fun credencialesCorrectas_iniciaSesion_yEntregaElRol() = runTest {
        coEvery { repo.autenticar("matias@teqmed.cl", "Teq12345") } returns Datos.usuario(id = 1, rol = Rol.TECNICO)
        escribir("matias@teqmed.cl", "Teq12345")

        vm.onIngresar()

        assertEquals(Rol.TECNICO, vm.estado.value.rolIngresado)
        assertFalse(vm.estado.value.cargando)
        coVerify { session.iniciarSesion(1) }
    }

    @Test
    fun credencialesIncorrectas_muestraErrorGeneral() = runTest {
        coEvery { repo.autenticar(any(), any()) } returns null
        escribir("matias@teqmed.cl", "OtraClave1")

        vm.onIngresar()

        assertEquals("Correo o contraseña incorrectos", vm.estado.value.errorGeneral)
        assertNull(vm.estado.value.rolIngresado)
        coVerify(exactly = 0) { session.iniciarSesion(any()) }
    }

    @Test
    fun sinConexion_muestraElMensajeDeRed() = runTest {
        coEvery { repo.autenticar(any(), any()) } throws IOException("timeout")
        escribir("matias@teqmed.cl", "Teq12345")

        vm.onIngresar()

        assertTrue(vm.estado.value.errorGeneral!!.startsWith("Sin conexión"))
        assertFalse(vm.estado.value.cargando)
    }

    @Test
    fun escribir_borraElErrorGeneral_yLimpiarDejaTodoVacio() = runTest {
        coEvery { repo.autenticar(any(), any()) } returns null
        escribir("matias@teqmed.cl", "OtraClave1")
        vm.onIngresar()

        vm.onClaveChange("Teq12345")
        assertNull(vm.estado.value.errorGeneral)

        vm.limpiar()
        assertEquals(LoginUiState(), vm.estado.value)
    }
}
