package com.example.groupe7app

import com.example.groupe7app.model.entity.Categoria
import com.example.groupe7app.model.entity.Gasto
import com.example.groupe7app.model.entity.Rendicion
import com.example.groupe7app.model.entity.Usuario
import com.example.groupe7app.model.enums.EstadoGasto
import com.example.groupe7app.model.enums.EstadoRendicion
import com.example.groupe7app.model.enums.MedioPago
import com.example.groupe7app.model.enums.Rol
import com.example.groupe7app.model.enums.TipoDocumento
import com.example.groupe7app.model.enums.TipoRendicion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flowOf
import com.example.groupe7app.model.preferences.SessionManager
import com.example.groupe7app.viewmodel.Avisos
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.rules.TestWatcher
import org.junit.runner.Description
import retrofit2.HttpException
import retrofit2.Response
import java.time.LocalDate
import java.time.LocalDateTime

// ---------- Regla: reemplaza Dispatchers.Main (que no existe en una prueba de JVM) ----------
// viewModelScope usa Dispatchers.Main; en las pruebas lo cambiamos por un dispatcher de prueba.
@OptIn(ExperimentalCoroutinesApi::class)
class MainDispatcherRule(
    private val dispatcher: TestDispatcher = UnconfinedTestDispatcher()
) : TestWatcher() {
    override fun starting(description: Description) = Dispatchers.setMain(dispatcher)
    override fun finished(description: Description) = Dispatchers.resetMain()
}

// Los StateFlow con stateIn(WhileSubscribed) solo calculan si alguien los está observando.
// Esto deja un "observador" en segundo plano durante la prueba.
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> TestScope.observar(flujo: StateFlow<T>) {
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { flujo.collect {} }
}

// Un error HTTP como los que responde el backend: {"status": 409, "message": "..."}
fun errorHttp(codigo: Int, mensaje: String = "Error de prueba"): HttpException =
    HttpException(
        Response.error<Any>(
            codigo,
            """{"status":$codigo,"message":"$mensaje"}""".toResponseBody("application/json".toMediaType())
        )
    )

// Guarda los mensajes que los ViewModels publican en Avisos (el Snackbar global)
@OptIn(ExperimentalCoroutinesApi::class)
fun TestScope.capturarAvisos(): List<String> {
    val recibidos = mutableListOf<String>()
    backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { Avisos.mensajes.collect { recibidos.add(it) } }
    return recibidos
}

// Sesión falsa: DataStore no existe en una prueba unitaria, así que se simula
fun sesion(id: Long? = 1L): SessionManager {
    val session = mockk<SessionManager>(relaxUnitFun = true)
    every { session.usuarioId } returns flowOf(id)
    every { session.temaOscuro } returns flowOf(null)
    return session
}

// ---------- Datos de prueba ----------
object Datos {
    val HOY: LocalDate = LocalDate.now()

    fun usuario(id: Long = 1, rol: Rol = Rol.TECNICO, nombre: String = "Matías Soto", tarjeta: Boolean = false) =
        Usuario(id = id, nombre = nombre, correo = "u$id@teqmed.cl", clave = "", rol = rol,
            jefaturaId = 5, tieneTarjeta = tarjeta)

    fun rendicion(
        id: Long = 1,
        estado: EstadoRendicion = EstadoRendicion.BORRADOR,
        usuarioId: Long = 1,
        fechaEnvio: LocalDateTime? = null
    ) = Rendicion(
        id = id, numero = "RND-2026-%06d".format(id), usuarioId = usuarioId, titulo = "Visita Los Ángeles",
        tipo = TipoRendicion.GASTOS_GENERALES, desde = HOY.minusDays(3), hasta = HOY,
        centroCosto = "CC-SERV-SUR", estado = estado, fechaEnvio = fechaEnvio
    )

    fun gasto(
        id: Long = 1,
        rendicionId: Long = 1,
        categoriaId: Long = 1,
        monto: Int = 10_000,
        admitido: Int = monto,
        medio: MedioPago = MedioPago.DINERO_PROPIO,
        estado: EstadoGasto = EstadoGasto.BORRADOR,
        justificacion: String? = null,
        montoAprobado: Int? = null,
        comentario: String? = null,
        respuesta: String? = null
    ) = Gasto(
        id = id, rendicionId = rendicionId, categoriaId = categoriaId, fechaDocumento = HOY,
        tipoDocumento = TipoDocumento.BOLETA, rutEmisor = "12345678-5", folio = "100$id",
        proveedor = "Copec", monto = monto, montoAdmitido = admitido, justificacion = justificacion,
        medioPago = medio, centroCosto = "CC-SERV-SUR", descripcion = "Combustible ida",
        rutaFoto = "/fotos/$id.jpg", estado = estado, montoAprobado = montoAprobado,
        comentarioRevision = comentario, respuestaTecnico = respuesta
    )

    fun categoria(
        id: Long = 1,
        nombre: String = "Combustible",
        porGasto: Int? = 80_000,
        diario: Int? = null,
        exceso: Boolean = true
    ) = Categoria(id = id, nombre = nombre, topePorGasto = porGasto, topeDiario = diario, permiteExceso = exceso)
}
