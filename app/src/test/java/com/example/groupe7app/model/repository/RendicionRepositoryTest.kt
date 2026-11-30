package com.example.groupe7app.model.repository

import com.example.groupe7app.Datos
import com.example.groupe7app.model.dao.GastoDao
import com.example.groupe7app.model.dao.HistorialDao
import com.example.groupe7app.model.dao.PagoDao
import com.example.groupe7app.model.dao.RendicionDao
import com.example.groupe7app.model.dao.UsuarioDao
import com.example.groupe7app.model.database.AppDatabase
import com.example.groupe7app.model.entity.Pago
import com.example.groupe7app.model.enums.EstadoRendicion
import com.example.groupe7app.model.remote.CambioEstadoRequest
import com.example.groupe7app.model.remote.PagoDto
import com.example.groupe7app.model.remote.PagoRequest
import com.example.groupe7app.model.remote.RendicionDto
import com.example.groupe7app.model.remote.RendicionesApi
import com.example.groupe7app.model.remote.UsuariosApi
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException
import java.time.LocalDate

class RendicionRepositoryTest {

    private val rendicionDao = mockk<RendicionDao>(relaxUnitFun = true)
    private val gastoDao = mockk<GastoDao>(relaxUnitFun = true)
    private val historialDao = mockk<HistorialDao>(relaxUnitFun = true)
    private val pagoDao = mockk<PagoDao>(relaxUnitFun = true)
    private val usuarioDao = mockk<UsuarioDao>(relaxUnitFun = true)
    private val db = mockk<AppDatabase>()

    // El repositorio pide los DAO al construirse, así que se configuran primero
    init {
        every { db.rendicionDao() } returns rendicionDao
        every { db.gastoDao() } returns gastoDao
        every { db.historialDao() } returns historialDao
        every { db.pagoDao() } returns pagoDao
        every { db.usuarioDao() } returns usuarioDao
    }

    private val api = mockk<RendicionesApi>()
    private val usuariosApi = mockk<UsuariosApi>()
    private val repo = RendicionRepository(db, api, usuariosApi)

    private fun dto(id: Long = 9, estado: EstadoRendicion = EstadoRendicion.BORRADOR) = RendicionDto(
        id = id, numero = "RND-2026-%06d".format(id), usuarioId = 1, titulo = "Visita Los Ángeles",
        desde = "2026-11-17", hasta = "2026-11-20", centroCosto = "CC-SERV-SUR", estado = estado
    )

    // ---------- Lecturas ----------
    @Test
    fun obtener_entregaRoom_yGuardaLaVersionDelServidor() = runTest {
        every { rendicionDao.obtener(9) } returns flowOf(Datos.rendicion(id = 9))
        coEvery { api.rendicion(9) } returns dto()

        assertEquals(1, repo.obtener(9).toList().size)
        coVerify { rendicionDao.guardar(match { it.numero == "RND-2026-000009" }) }
    }

    @Test
    fun misRendiciones_sinServidor_entregaRoom() = runTest {
        every { rendicionDao.misRendiciones(1) } returns flowOf(listOf(Datos.rendicion()))
        coEvery { api.rendiciones(any(), any(), any()) } throws IOException("sin red")

        assertEquals(listOf(listOf(Datos.rendicion())), repo.misRendiciones(1).toList())
    }

    @Test
    fun bandejaJefatura_sinServidor_entregaRoom() = runTest {
        every { rendicionDao.bandejaJefatura(5) } returns flowOf(emptyList())
        coEvery { usuariosApi.listar(5) } throws IOException("sin red")

        assertEquals(listOf(emptyList<Any>()), repo.bandejaJefatura(5).toList())
    }

    @Test
    fun porEstado_sinServidor_entregaRoom() = runTest {
        every { rendicionDao.porEstado(EstadoRendicion.APROBADA_JEFATURA) } returns flowOf(emptyList())
        coEvery { api.rendiciones(any(), any(), any()) } throws IOException("sin red")

        assertEquals(1, repo.porEstado(EstadoRendicion.APROBADA_JEFATURA).toList().size)
    }

    @Test
    fun historial_sinServidor_entregaRoom() = runTest {
        every { historialDao.deRendicion(9) } returns flowOf(emptyList())
        coEvery { api.historial(9) } throws IOException("sin red")

        assertEquals(1, repo.historial(9).toList().size)
    }

    // ---------- Escrituras ----------
    @Test
    fun crear_devuelveElIdQueAsignoElServidor() = runTest {
        coEvery { api.crearRendicion(any()) } returns dto(id = 9)

        val id = repo.crear(Datos.rendicion(id = 0).copy(numero = ""))

        assertEquals(9L, id)
        coVerify { rendicionDao.guardar(match { it.id == 9L && it.numero == "RND-2026-000009" }) }
    }

    @Test
    fun crear_siElServidorRechaza_noGuardaNada() = runTest {
        coEvery { api.crearRendicion(any()) } throws IOException("sin red")

        assertTrue(runCatching { repo.crear(Datos.rendicion(id = 0)) }.exceptionOrNull() is IOException)
        coVerify(exactly = 0) { rendicionDao.guardar(any()) }
    }

    @Test
    fun actualizar_haceUnPutConElId() = runTest {
        coEvery { api.actualizarRendicion(9, any()) } returns dto(id = 9)

        repo.actualizar(Datos.rendicion(id = 9))
        coVerify { rendicionDao.guardar(match { it.id == 9L }) }
    }

    @Test
    fun eliminar_correcto() = runTest {
        val r = Datos.rendicion(id = 9)
        coEvery { api.eliminarRendicion(9) } returns Response.success(Unit)

        repo.eliminar(r)
        coVerify { rendicionDao.eliminar(r) }
    }

    @Test
    fun eliminar_noBorrador_elServidorRechaza() = runTest {
        coEvery { api.eliminarRendicion(9) } returns
            Response.error(409, "{}".toResponseBody("application/json".toMediaType()))

        assertTrue(runCatching { repo.eliminar(Datos.rendicion(id = 9)) }.exceptionOrNull() is HttpException)
        coVerify(exactly = 0) { rendicionDao.eliminar(any()) }
    }

    @Test
    fun cambiarEstado_mandaElEstadoYElComentario() = runTest {
        coEvery { api.cambiarEstado(9, any()) } returns dto(estado = EstadoRendicion.RECHAZADA)

        repo.cambiarEstado(Datos.rendicion(id = 9), EstadoRendicion.RECHAZADA, 7, "Fuera de la política")

        coVerify { api.cambiarEstado(9, CambioEstadoRequest(EstadoRendicion.RECHAZADA, 7, "Fuera de la política")) }
        coVerify { rendicionDao.guardar(match { it.estado == EstadoRendicion.RECHAZADA }) }
    }

    @Test
    fun registrarPago_guardaElPago_yRecargaLasRendicionesPagadas() = runTest {
        val enviado = slot<PagoRequest>()
        coEvery { api.registrarPago(capture(enviado)) } returns
            PagoDto(id = 1, fecha = "2026-11-25", numeroOperacion = "OP-1234", monto = 20_000, usuarioFinanzasId = 9)
        coEvery { api.rendicion(1) } returns dto(id = 1, estado = EstadoRendicion.PAGADA)
        coEvery { api.rendicion(2) } returns dto(id = 2, estado = EstadoRendicion.PAGADA)

        val pago = Pago(fecha = LocalDate.of(2026, 11, 25), numeroOperacion = "OP-1234", monto = 20_000, usuarioFinanzasId = 9)
        repo.registrarPago(pago, listOf(Datos.rendicion(id = 1), Datos.rendicion(id = 2)))

        assertEquals(listOf(1L, 2L), enviado.captured.rendicionIds)
        coVerify { pagoDao.guardar(match { it.numeroOperacion == "OP-1234" }) }
        coVerify(exactly = 2) { rendicionDao.guardar(match { it.estado == EstadoRendicion.PAGADA }) }
    }
}
