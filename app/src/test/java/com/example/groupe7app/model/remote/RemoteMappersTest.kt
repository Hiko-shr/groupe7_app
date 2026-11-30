package com.example.groupe7app.model.remote

import com.example.groupe7app.Datos
import com.example.groupe7app.model.entity.Pago
import com.example.groupe7app.model.enums.EstadoGasto
import com.example.groupe7app.model.enums.EstadoRendicion
import com.example.groupe7app.model.enums.MedioPago
import com.example.groupe7app.model.enums.Rol
import com.example.groupe7app.model.enums.TipoRendicion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

// Los mappers traducen el JSON del backend a entidades de Room y viceversa
class RemoteMappersTest {

    @Test
    fun usuarioDto_aEntidad_convierteRolYNoGuardaClave() {
        val u = UsuarioDto(id = 1, nombre = "Matías Soto", correo = "matias@teqmed.cl",
            rol = "JEFATURA", jefaturaId = null, tieneTarjeta = true).aEntidad()
        assertEquals(Rol.JEFATURA, u.rol)
        assertEquals("", u.clave)
        assertEquals(true, u.tieneTarjeta)
    }

    @Test
    fun catalogos_aEntidad() {
        val c = CategoriaDto(id = 2, nombre = "Alimentación", topeDiario = 15_000, permiteExceso = false).aEntidad()
        assertEquals(15_000, c.topeDiario)
        assertNull(c.topePorGasto)
        val cc = CentroCostoDto("CC-SERV-SUR", "Servicio Sur").aEntidad()
        assertEquals("CC-SERV-SUR", cc.codigo)
    }

    @Test
    fun rendicionDto_aEntidad_convierteFechas() {
        val r = RendicionDto(id = 4, numero = "RND-2026-000004", usuarioId = 1, titulo = "Visita",
            tipo = TipoRendicion.COMISION_SERVICIO, destino = "Los Ángeles",
            desde = "2026-11-16", hasta = "2026-11-20", centroCosto = "CC-SERV-SUR",
            estado = EstadoRendicion.ENVIADA, fechaEnvio = "2026-11-22T23:10:05").aEntidad()
        assertEquals(LocalDate.of(2026, 11, 16), r.desde)
        assertEquals(LocalDateTime.of(2026, 11, 22, 23, 10, 5), r.fechaEnvio)
        assertEquals(EstadoRendicion.ENVIADA, r.estado)
    }

    @Test
    fun rendicionDto_sinFechaEnvio() {
        val r = RendicionDto(desde = "2026-11-16", hasta = "2026-11-20").aEntidad()
        assertNull(r.fechaEnvio)
    }

    @Test
    fun rendicion_aRequest_mandaFechasComoTexto() {
        val req = Datos.rendicion().copy(desde = LocalDate.of(2026, 11, 1), hasta = LocalDate.of(2026, 11, 5)).aRequest()
        assertEquals("2026-11-01", req.desde)
        assertEquals("2026-11-05", req.hasta)
        assertEquals(1L, req.usuarioId)
    }

    @Test
    fun historialDto_aEntidad() {
        val h = HistorialDto(id = 3, rendicionId = 4, estadoAnterior = "BORRADOR", estadoNuevo = "ENVIADA",
            usuarioId = 1, fecha = "2026-11-22T10:00:00").aEntidad()
        assertNull(h.gastoId)
        assertEquals("ENVIADA", h.estadoNuevo)
        assertEquals(LocalDateTime.of(2026, 11, 22, 10, 0), h.fecha)
    }

    @Test
    fun gastoDto_aEntidad_sinFotoQuedaVacia() {
        val g = GastoDto(id = 7, rendicionId = 4, categoriaId = 1, fechaDocumento = "2026-11-20",
            proveedor = "Copec", monto = 92_000, montoAdmitido = 80_000, estado = EstadoGasto.APROBADO,
            rutaFoto = null).aEntidad()
        assertEquals("", g.rutaFoto)
        assertEquals(LocalDate.of(2026, 11, 20), g.fechaDocumento)
        assertEquals(EstadoGasto.APROBADO, g.estado)
    }

    @Test
    fun gasto_aRequest_fotoVaciaViajaComoNull() {
        val req = Datos.gasto(monto = 50_000).copy(rutaFoto = "").aRequest()
        assertNull(req.rutaFoto)
        assertEquals(50_000, req.monto)
        assertEquals(MedioPago.DINERO_PROPIO, req.medioPago)
        assertEquals(Datos.HOY.toString(), req.fechaDocumento)
    }

    @Test
    fun pago_idaYVuelta() {
        val req = Pago(fecha = LocalDate.of(2026, 11, 25), numeroOperacion = "OP-1234", monto = 20_000,
            usuarioFinanzasId = 9).aRequest(listOf(1L, 2L))
        assertEquals("2026-11-25", req.fecha)
        assertEquals(listOf(1L, 2L), req.rendicionIds)

        val pago = PagoDto(id = 1, fecha = "2026-11-25", numeroOperacion = "OP-1234", monto = 20_000,
            usuarioFinanzasId = 9).aEntidad()
        assertEquals(LocalDate.of(2026, 11, 25), pago.fecha)
    }

    @Test
    fun comoLista_unePorComas() {
        assertEquals("1,2,3", listOf(1L, 2L, 3L).comoLista())
        assertEquals("", emptyList<Long>().comoLista())
    }
}
