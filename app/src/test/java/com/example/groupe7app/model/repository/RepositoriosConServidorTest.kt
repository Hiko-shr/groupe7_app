package com.example.groupe7app.model.repository

import com.example.groupe7app.Datos
import com.example.groupe7app.model.dao.GastoDao
import com.example.groupe7app.model.dao.HistorialDao
import com.example.groupe7app.model.dao.PagoDao
import com.example.groupe7app.model.dao.RendicionDao
import com.example.groupe7app.model.dao.UsuarioDao
import com.example.groupe7app.model.database.AppDatabase
import com.example.groupe7app.model.enums.EstadoRendicion
import com.example.groupe7app.model.remote.AccionRequest
import com.example.groupe7app.model.remote.GastoDto
import com.example.groupe7app.model.remote.HistorialDto
import com.example.groupe7app.model.remote.RendicionDto
import com.example.groupe7app.model.remote.RendicionesApi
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
import org.junit.Test

// Lecturas y envíos cuando el servidor SÍ responde.
// Room guarda esas listas dentro de una transacción (withTransaction), que solo existe en un
// teléfono real; aquí se comprueba que se pidieron los datos correctos al microservicio y que
// la pantalla igual recibe lo que hay en Room.
class RepositoriosConServidorTest {

    private val rendicionDao = mockk<RendicionDao>(relaxUnitFun = true)
    private val gastoDao = mockk<GastoDao>(relaxUnitFun = true)
    private val historialDao = mockk<HistorialDao>(relaxUnitFun = true)
    private val pagoDao = mockk<PagoDao>(relaxUnitFun = true)
    private val usuarioDao = mockk<UsuarioDao>(relaxUnitFun = true)
    private val db = mockk<AppDatabase>()

    init {
        every { db.rendicionDao() } returns rendicionDao
        every { db.gastoDao() } returns gastoDao
        every { db.historialDao() } returns historialDao
        every { db.pagoDao() } returns pagoDao
        every { db.usuarioDao() } returns usuarioDao
    }

    private val api = mockk<RendicionesApi>()
    private val usuariosApi = mockk<UsuariosApi>()
    private val rendiciones = RendicionRepository(db, api, usuariosApi)
    private val gastos = GastoRepository(db, api, usuariosApi)

    private fun rendicionDto(id: Long, estado: EstadoRendicion = EstadoRendicion.BORRADOR) = RendicionDto(
        id = id, numero = "RND-2026-%06d".format(id), usuarioId = 1, titulo = "Visita Los Ángeles",
        desde = "2026-11-17", hasta = "2026-11-20", centroCosto = "CC-SERV-SUR", estado = estado
    )

    private val gastoDto = GastoDto(
        id = 7, rendicionId = 1, categoriaId = 1, fechaDocumento = "2026-11-20", proveedor = "Copec",
        monto = 10_000, montoAdmitido = 10_000, centroCosto = "CC-SERV-SUR", descripcion = "Combustible ida"
    )

    @Test
    fun misRendiciones_pideLasDelTecnico() = runTest {
        every { rendicionDao.misRendiciones(1) } returns flowOf(listOf(Datos.rendicion()))
        coEvery { api.rendiciones(any(), any(), any()) } returns listOf(rendicionDto(1), rendicionDto(2))

        assertEquals(listOf(listOf(Datos.rendicion())), rendiciones.misRendiciones(1).toList())
        coVerify { api.rendiciones(1, null, null) }
    }

    @Test
    fun porEstado_pideLasDeEseEstado() = runTest {
        every { rendicionDao.porEstado(EstadoRendicion.APROBADA_JEFATURA) } returns flowOf(emptyList())
        coEvery { api.rendiciones(any(), any(), any()) } returns listOf(rendicionDto(3, EstadoRendicion.APROBADA_JEFATURA))

        rendiciones.porEstado(EstadoRendicion.APROBADA_JEFATURA).toList()
        coVerify { api.rendiciones(null, EstadoRendicion.APROBADA_JEFATURA, null) }
    }

    @Test
    fun historial_pideLosRegistrosDeLaRendicion() = runTest {
        every { historialDao.deRendicion(1) } returns flowOf(emptyList())
        coEvery { api.historial(1) } returns listOf(
            HistorialDto(id = 1, rendicionId = 1, estadoNuevo = "BORRADOR", usuarioId = 1, fecha = "2026-11-20T10:00:00")
        )

        rendiciones.historial(1).toList()
        coVerify { api.historial(1) }
    }

    @Test
    fun bandejaJefatura_pideElEquipoAMsUsuarios_yLuegoSusRendicionesEnviadas() = runTest {
        every { rendicionDao.bandejaJefatura(5) } returns flowOf(emptyList())
        coEvery { usuariosApi.listar(5) } returns listOf(UsuarioDto(id = 1, rol = "TECNICO"), UsuarioDto(id = 2, rol = "TECNICO"))
        coEvery { api.rendiciones(any(), any(), any()) } returns listOf(rendicionDto(4, EstadoRendicion.ENVIADA))

        rendiciones.bandejaJefatura(5).toList()

        coVerify { usuarioDao.guardarTodos(match { it.size == 2 }) }       // la consulta de Room los necesita
        coVerify { api.rendiciones(null, EstadoRendicion.ENVIADA, "1,2") }
    }

    @Test
    fun bandejaJefatura_sinEquipo_noPideRendiciones() = runTest {
        every { rendicionDao.bandejaJefatura(5) } returns flowOf(emptyList())
        coEvery { usuariosApi.listar(5) } returns emptyList()

        rendiciones.bandejaJefatura(5).toList()
        coVerify(exactly = 0) { api.rendiciones(any(), any(), any()) }
    }

    @Test
    fun gastosDeRendicion_pideLosDeEsaRendicion() = runTest {
        every { gastoDao.deRendicion(1) } returns flowOf(listOf(Datos.gasto()))
        coEvery { api.gastos(any(), any(), any(), any()) } returns listOf(gastoDto)

        assertEquals(listOf(listOf(Datos.gasto())), gastos.deRendicion(1).toList())
        coVerify { api.gastos(1, null, null, null) }
    }

    @Test
    fun enviar_mandaLaAccion_yGuardaLaRendicionEnviada() = runTest {
        coEvery { api.enviar(1, any()) } returns rendicionDto(1, EstadoRendicion.ENVIADA)
        coEvery { api.gastos(any(), any(), any(), any()) } returns listOf(gastoDto)

        // Después se refrescan los gastos en una transacción de Room (no disponible en la prueba)
        runCatching { rendiciones.enviar(Datos.rendicion(id = 1), 1) }

        coVerify { api.enviar(1, AccionRequest(1, null)) }
        coVerify { rendicionDao.guardar(match { it.estado == EstadoRendicion.ENVIADA }) }
        coVerify { api.gastos(1, null, null, null) }
    }

    @Test
    fun aprobarFinanzas_mandaLaAccion_yGuardaLaRendicionAprobada() = runTest {
        coEvery { api.aprobarFinanzas(1, any()) } returns rendicionDto(1, EstadoRendicion.APROBADA_FINANZAS)
        coEvery { api.gastos(any(), any(), any(), any()) } returns listOf(gastoDto)

        runCatching { rendiciones.aprobarFinanzas(Datos.rendicion(id = 1), 9) }

        coVerify { api.aprobarFinanzas(1, AccionRequest(9)) }
        coVerify { rendicionDao.guardar(match { it.estado == EstadoRendicion.APROBADA_FINANZAS }) }
    }
}
