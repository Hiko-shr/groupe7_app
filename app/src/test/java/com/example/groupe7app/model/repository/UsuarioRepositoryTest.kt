package com.example.groupe7app.model.repository

import com.example.groupe7app.Datos
import com.example.groupe7app.errorHttp
import com.example.groupe7app.model.dao.UsuarioDao
import com.example.groupe7app.model.enums.Rol
import com.example.groupe7app.model.remote.LoginRequest
import com.example.groupe7app.model.remote.UsuarioDto
import com.example.groupe7app.model.remote.UsuariosApi
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import java.io.IOException

class UsuarioRepositoryTest {

    private val dao = mockk<UsuarioDao>(relaxUnitFun = true)
    private val api = mockk<UsuariosApi>()
    private val repo = UsuarioRepository(dao, api)

    private val dto = UsuarioDto(id = 1, nombre = "Matías Soto", correo = "matias@teqmed.cl", rol = "TECNICO", jefaturaId = 5)

    @Test
    fun autenticar_correcto_devuelveUsuarioYLoGuardaEnRoom() = runTest {
        coEvery { api.login(any()) } returns dto

        val usuario = repo.autenticar("  Matias@Teqmed.cl ", "Teq12345")

        assertEquals(1L, usuario?.id)
        assertEquals(Rol.TECNICO, usuario?.rol)
        coVerify { api.login(LoginRequest("matias@teqmed.cl", "Teq12345")) }   // correo limpio
        coVerify { dao.guardar(match { it.id == 1L }) }
    }

    @Test
    fun autenticar_401_devuelveNull() = runTest {
        coEvery { api.login(any()) } throws errorHttp(401, "Correo o contraseña incorrectos")
        assertNull(repo.autenticar("matias@teqmed.cl", "malaclave"))
        coVerify(exactly = 0) { dao.guardar(any()) }
    }

    @Test
    fun autenticar_otroErrorHttp_seLanza() = runTest {
        coEvery { api.login(any()) } throws errorHttp(500)
        val error = runCatching { repo.autenticar("matias@teqmed.cl", "Teq12345") }.exceptionOrNull()
        assertTrue(error is HttpException)
    }

    @Test
    fun autenticar_sinConexion_seLanza() = runTest {
        coEvery { api.login(any()) } throws IOException("sin red")
        val error = runCatching { repo.autenticar("matias@teqmed.cl", "Teq12345") }.exceptionOrNull()
        assertTrue(error is IOException)
    }

    @Test
    fun obtener_entregaRoom_yGuardaLoDelServidor() = runTest {
        every { dao.obtener(1) } returns flowOf(Datos.usuario())
        coEvery { api.obtener(1) } returns dto

        assertEquals(listOf(Datos.usuario()), repo.obtener(1).toList())
        coVerify { dao.guardar(match { it.correo == "matias@teqmed.cl" }) }
    }

    @Test
    fun obtener_sinServidor_igualEntregaRoom() = runTest {
        every { dao.obtener(1) } returns flowOf(Datos.usuario())
        coEvery { api.obtener(1) } throws IOException("sin red")

        assertEquals(listOf(Datos.usuario()), repo.obtener(1).toList())
        coVerify(exactly = 0) { dao.guardar(any()) }
    }

    @Test
    fun deEquipo_sincronizaLosTecnicosDeLaJefatura() = runTest {
        every { dao.deEquipo(5) } returns flowOf(emptyList())
        coEvery { api.listar(5) } returns listOf(dto, dto.copy(id = 2, correo = "ana@teqmed.cl"))

        repo.deEquipo(5).toList()
        coVerify { dao.guardarTodos(match { it.size == 2 }) }
    }

    @Test
    fun todos_sincronizaTodosLosUsuarios() = runTest {
        every { dao.todos() } returns flowOf(emptyList())
        coEvery { api.listar(any()) } returns listOf(dto)

        repo.todos().toList()
        coVerify { dao.guardarTodos(match { it.size == 1 }) }
    }
}
