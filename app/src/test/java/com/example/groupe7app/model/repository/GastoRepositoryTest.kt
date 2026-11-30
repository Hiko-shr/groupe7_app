package com.example.groupe7app.model.repository

import com.example.groupe7app.Datos
import com.example.groupe7app.model.dao.GastoDao
import com.example.groupe7app.model.database.AppDatabase
import com.example.groupe7app.model.enums.EstadoGasto
import com.example.groupe7app.model.enums.EstadoRendicion
import com.example.groupe7app.model.enums.MotivoRechazo
import com.example.groupe7app.model.remote.AcumuladoDto
import com.example.groupe7app.model.remote.DuplicadoDto
import com.example.groupe7app.model.remote.GastoDto
import com.example.groupe7app.model.remote.RendicionesApi
import com.example.groupe7app.model.remote.ResolucionRequest
import com.example.groupe7app.model.remote.UsuarioDto
import com.example.groupe7app.model.remote.UsuariosApi
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class GastoRepositoryTest {

    private val dao = mockk<GastoDao>(relaxUnitFun = true)
    private val db = mockk<AppDatabase>()
    init { every { db.gastoDao() } returns dao }        // antes de crear el repositorio
    private val api = mockk<RendicionesApi>()
    private val usuariosApi = mockk<UsuariosApi>()
    private val repo = GastoRepository(db, api, usuariosApi)

    // Lo que respondería ms-rendiciones
    private fun dto(id: Long = 7, rendicionId: Long = 1) = GastoDto(
        id = id, rendicionId = rendicionId, categoriaId = 1, fechaDocumento = "2026-11-20",
        proveedor = "Copec", monto = 10_000, montoAdmitido = 10_000, centroCosto = "CC-SERV-SUR",
        descripcion = "Combustible ida", rutaFoto = "/fotos/7.jpg"
    )

    // ---------- Lecturas ----------
    @Test
    fun deUsuario_entregaRoom_yGuardaLosDelServidor() = runTest {
        every { dao.deUsuario(1) } returns flowOf(listOf(Datos.gasto()))
        coEvery { api.gastos(any(), any(), any(), any()) } returns listOf(dto())

        assertEquals(listOf(listOf(Datos.gasto())), repo.deUsuario(1).toList())
        coVerify { api.gastos(null, 1, null, null) }
        coVerify { dao.guardarTodos(match { it.single().id == 7L }) }
    }

    @Test
    fun deEquipo_pideLosIdsAMsUsuarios_yLuegoLosGastos() = runTest {
        every { dao.deEquipo(5) } returns flowOf(emptyList())
        coEvery { usuariosApi.listar(5) } returns listOf(UsuarioDto(id = 1, rol = "TECNICO"), UsuarioDto(id = 2, rol = "TECNICO"))
        coEvery { api.gastos(any(), any(), any(), any()) } returns listOf(dto())

        repo.deEquipo(5).toList()
        coVerify { api.gastos(null, null, "1,2", null) }
        coVerify { dao.guardarTodos(any()) }
    }

    @Test
    fun deEquipo_sinTecnicos_noPideGastos() = runTest {
        every { dao.deEquipo(5) } returns flowOf(emptyList())
        coEvery { usuariosApi.listar(5) } returns emptyList()

        repo.deEquipo(5).toList()
        coVerify(exactly = 0) { api.gastos(any(), any(), any(), any()) }
    }

    @Test
    fun deRendicionesEnEstado_sincroniza() = runTest {
        every { dao.deRendicionesEnEstado(EstadoRendicion.APROBADA_JEFATURA) } returns flowOf(emptyList())
        coEvery { api.gastos(any(), any(), any(), any()) } returns listOf(dto())

        repo.deRendicionesEnEstado(EstadoRendicion.APROBADA_JEFATURA).toList()
        coVerify { api.gastos(null, null, null, EstadoRendicion.APROBADA_JEFATURA) }
        coVerify { dao.guardarTodos(any()) }
    }

    @Test
    fun deRendicion_sinServidor_entregaRoom() = runTest {
        every { dao.deRendicion(1) } returns flowOf(listOf(Datos.gasto()))
        coEvery { api.gastos(any(), any(), any(), any()) } throws IOException("sin red")

        assertEquals(listOf(listOf(Datos.gasto())), repo.deRendicion(1).toList())
    }

    @Test
    fun obtener_conServidor_devuelveSuVersionYLaGuarda() = runTest {
        coEvery { api.gasto(7) } returns dto()

        assertEquals(7L, repo.obtener(7)?.id)
        coVerify { dao.guardar(match { it.id == 7L }) }
    }

    @Test
    fun obtener_sinServidor_usaRoom() = runTest {
        coEvery { api.gasto(7) } throws IOException("sin red")
        coEvery { dao.obtener(7) } returns Datos.gasto(id = 7)

        assertEquals(7L, repo.obtener(7)?.id)
    }

    // ---------- Escrituras ----------
    @Test
    fun guardar_gastoNuevo_haceUnPostYDevuelveElIdDelServidor() = runTest {
        coEvery { api.crearGasto(any()) } returns dto(id = 15)

        val id = repo.guardar(Datos.gasto(id = 0))

        assertEquals(15L, id)
        coVerify(exactly = 0) { api.actualizarGasto(any(), any()) }
        coVerify { dao.guardar(match { it.id == 15L }) }
    }

    @Test
    fun guardar_gastoExistente_haceUnPut() = runTest {
        coEvery { api.actualizarGasto(7, any()) } returns dto(id = 7)

        assertEquals(7L, repo.guardar(Datos.gasto(id = 7)))
        coVerify(exactly = 0) { api.crearGasto(any()) }
    }

    @Test
    fun guardar_siElServidorRechaza_noTocaRoom() = runTest {
        coEvery { api.crearGasto(any()) } throws IOException("sin red")

        val error = runCatching { repo.guardar(Datos.gasto(id = 0)) }.exceptionOrNull()
        assertTrue(error is IOException)
        coVerify(exactly = 0) { dao.guardar(any()) }
    }

    @Test
    fun eliminar_correcto_loBorraDeRoom() = runTest {
        val gasto = Datos.gasto(id = 7)
        coEvery { api.eliminarGasto(7) } returns Response.success(Unit)

        repo.eliminar(gasto)
        coVerify { dao.eliminar(gasto) }
    }

    @Test
    fun eliminar_rechazadoPorElServidor_noLoBorraDeRoom() = runTest {
        coEvery { api.eliminarGasto(7) } returns
            Response.error(409, """{"message":"El gasto ya está en revisión"}""".toResponseBody("application/json".toMediaType()))

        val error = runCatching { repo.eliminar(Datos.gasto(id = 7)) }.exceptionOrNull()
        assertTrue(error is HttpException)
        coVerify(exactly = 0) { dao.eliminar(any()) }
    }

    // ---------- Reglas RN-01 y RN-02 ----------
    @Test
    fun duplicado_preguntaAlServidor() = runTest {
        coEvery { api.duplicado("12345678-5", "1001", 0) } returns DuplicadoDto("RND-2026-000004")
        assertEquals("RND-2026-000004", repo.rendicionDelDuplicado("12345678-5", "1001"))
    }

    @Test
    fun duplicado_noEncontrado() = runTest {
        coEvery { api.duplicado(any(), any(), any()) } returns DuplicadoDto(null)
        assertNull(repo.rendicionDelDuplicado("12345678-5", "1001"))
    }

    @Test
    fun duplicado_sinServidor_revisaEnRoom() = runTest {
        coEvery { api.duplicado(any(), any(), any()) } throws IOException("sin red")
        coEvery { dao.rendicionDelDuplicado("12345678-5", "1001", 0) } returns "RND-2026-000002"

        assertEquals("RND-2026-000002", repo.rendicionDelDuplicado("12345678-5", "1001"))
    }

    @Test
    fun acumulado_preguntaAlServidor() = runTest {
        coEvery { api.acumulado(1, 2, Datos.HOY.toString(), 0) } returns AcumuladoDto(8_000)
        assertEquals(8_000, repo.acumuladoDelDia(1, 2, Datos.HOY))
    }

    @Test
    fun acumulado_sinServidor_sumaEnRoom() = runTest {
        coEvery { api.acumulado(any(), any(), any(), any()) } throws IOException("sin red")
        coEvery { dao.acumuladoDelDia(1, 2, Datos.HOY, 0) } returns 5_000

        assertEquals(5_000, repo.acumuladoDelDia(1, 2, Datos.HOY))
    }

    // ---------- Jefatura ----------
    @Test
    fun resolver_enviaLaDecisionYGuardaElResultado() = runTest {
        coEvery { api.resolver(7, any()) } returns dto().copy(estado = EstadoGasto.RECHAZADO)

        repo.resolver(Datos.gasto(id = 7), EstadoGasto.RECHAZADO, usuarioId = 5, motivo = MotivoRechazo.NO_RELACIONADO)

        coVerify { api.resolver(7, ResolucionRequest(EstadoGasto.RECHAZADO, 5, null, null, MotivoRechazo.NO_RELACIONADO)) }
        coVerify { dao.guardar(match { it.estado == EstadoGasto.RECHAZADO }) }
    }
}
