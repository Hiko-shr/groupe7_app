package com.example.groupe7app.model.remote

import com.example.groupe7app.errorHttp
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import retrofit2.HttpException
import retrofit2.Response
import java.io.IOException

class ApiErrorTest {

    @Test
    fun errorHttp_muestraElMensajeDelServidor() {
        val e = errorHttp(409, "Este comprobante ya está rendido en RND-2026-000004")
        assertEquals("Este comprobante ya está rendido en RND-2026-000004", e.mensajeApi())
        assertEquals(409, e.codigoHttp())
    }

    @Test
    fun errorHttp_sinJson_muestraElCodigo() {
        val e = HttpException(Response.error<Any>(500, "falla".toResponseBody("text/plain".toMediaType())))
        assertEquals("Error del servidor (500)", e.mensajeApi())
    }

    @Test
    fun sinConexion_muestraMensajeDeRed() {
        assertTrue(IOException("timeout").mensajeApi().startsWith("Sin conexión"))
        assertNull(IOException().codigoHttp())
    }

    @Test
    fun otroError_usaSuMensaje() {
        assertEquals("algo pasó", IllegalStateException("algo pasó").mensajeApi())
        assertEquals("Error inesperado", IllegalStateException().mensajeApi())
    }

    @Test
    fun exigirExito_respuesta2xx_noLanza() {
        Response.success(Unit).exigirExito()
    }

    @Test
    fun exigirExito_respuestaDeError_lanzaHttpException() {
        val respuesta = Response.error<Unit>(409, "{}".toResponseBody("application/json".toMediaType()))
        try {
            respuesta.exigirExito()
            fail("Debía lanzar HttpException")
        } catch (e: HttpException) {
            assertEquals(409, e.code())
        }
    }
}
