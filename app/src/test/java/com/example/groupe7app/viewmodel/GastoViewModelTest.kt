package com.example.groupe7app.viewmodel

import com.example.groupe7app.Datos
import com.example.groupe7app.MainDispatcherRule
import com.example.groupe7app.capturarAvisos
import com.example.groupe7app.errorHttp
import com.example.groupe7app.model.entity.CentroCosto
import com.example.groupe7app.model.entity.Gasto
import com.example.groupe7app.model.enums.EstadoGasto
import com.example.groupe7app.model.enums.MedioPago
import com.example.groupe7app.model.enums.TipoDocumento
import com.example.groupe7app.model.repository.CatalogoRepository
import com.example.groupe7app.model.repository.GastoRepository
import com.example.groupe7app.model.repository.RendicionRepository
import com.example.groupe7app.model.repository.UsuarioRepository
import com.example.groupe7app.sesion
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import java.io.IOException

class GastoViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val usuarioRepo = mockk<UsuarioRepository>()
    private val rendicionRepo = mockk<RendicionRepository>()
    private val gastoRepo = mockk<GastoRepository>()
    private val catalogoRepo = mockk<CatalogoRepository>()

    // Combustible: tope 80.000 por gasto y permite exceso (con justificación)
    // Alimentación: tope 15.000 diario y NO permite exceso
    private val combustible = Datos.categoria(id = 1, nombre = "Combustible", porGasto = 80_000, exceso = true)
    private val alimentacion = Datos.categoria(id = 2, nombre = "Alimentación", porGasto = null, diario = 15_000, exceso = false)

    @Before
    fun preparar() {
        every { catalogoRepo.categorias } returns flowOf(listOf(combustible, alimentacion))
        every { catalogoRepo.centrosCosto } returns flowOf(listOf(CentroCosto("CC-SERV-SUR", "Servicio Sur")))
        every { usuarioRepo.obtener(1) } returns flowOf(Datos.usuario(tarjeta = false))
        every { rendicionRepo.obtener(1) } returns flowOf(Datos.rendicion(id = 1))
        coEvery { gastoRepo.acumuladoDelDia(any(), any(), any(), any()) } returns 0
        coEvery { gastoRepo.rendicionDelDuplicado(any(), any(), any()) } returns null
        coEvery { gastoRepo.guardar(any()) } returns 10L
    }

    private fun nuevo(): GastoViewModel =
        GastoViewModel(sesion(1), usuarioRepo, rendicionRepo, gastoRepo, catalogoRepo).also { it.cargar(1, null) }

    // Un formulario completo y válido: boleta de Copec por $50.000
    private fun GastoViewModel.llenar(monto: String = "50000") {
        onCategoriaChange(combustible)
        onFotoChange("/fotos/boleta.jpg")
        onTipoDocumentoChange(TipoDocumento.BOLETA)
        onRutChange("12.345.678-5")
        onFolioChange("1001")
        onProveedorChange(" Copec ")
        onMontoChange(monto)
        onMedioPagoChange(MedioPago.DINERO_PROPIO)
        onDescripcionChange("Combustible ida a Los Ángeles")
        onOrdenTrabajoChange("")
    }

    // ---------- Carga ----------
    @Test
    fun gastoNuevo_tomaElCentroDeCostoDeLaRendicion() = runTest {
        val e = nuevo().estado.value
        assertNull(e.gastoId)
        assertEquals("CC-SERV-SUR", e.centroCosto)
        assertEquals(2, e.categorias.size)
        assertEquals(1, e.centros.size)
        assertFalse(e.tieneTarjeta)
        assertTrue(e.editable)
    }

    @Test
    fun cargarDosVeces_noRecarga() = runTest {
        val vm = nuevo()
        vm.onProveedorChange("Shell")
        vm.cargar(1, null)                       // por ejemplo, al girar la pantalla
        assertEquals("Shell", vm.estado.value.proveedor)
    }

    @Test
    fun editarGastoObservado_cargaSusDatosYElComentario() = runTest {
        coEvery { gastoRepo.obtener(5) } returns
            Datos.gasto(id = 5, monto = 92_000, admitido = 92_000, estado = EstadoGasto.OBSERVADO, comentario = "La foto está borrosa")
        coEvery { catalogoRepo.categoria(1) } returns combustible
        val vm = GastoViewModel(sesion(1), usuarioRepo, rendicionRepo, gastoRepo, catalogoRepo)

        vm.cargar(1, 5)
        val e = vm.estado.value

        assertEquals(5L, e.gastoId)
        assertEquals("92000", e.monto)
        assertEquals("La foto está borrosa", e.comentarioJefatura)
        assertTrue(e.editable)
        assertEquals(12_000, e.tope?.exceso)       // se recalcula el tope al abrir
    }

    @Test
    fun gastoAprobado_noEsEditable() = runTest {
        coEvery { gastoRepo.obtener(5) } returns Datos.gasto(id = 5, estado = EstadoGasto.APROBADO, comentario = "ok")
        coEvery { catalogoRepo.categoria(1) } returns combustible
        val vm = GastoViewModel(sesion(1), usuarioRepo, rendicionRepo, gastoRepo, catalogoRepo)

        vm.cargar(1, 5)

        assertFalse(vm.estado.value.editable)
        assertNull(vm.estado.value.comentarioJefatura)   // solo se muestra si está OBSERVADO
    }

    // ---------- Filtros de los campos ----------
    @Test
    fun campos_filtranLoQueNoCorresponde() = runTest {
        val vm = nuevo()
        vm.onRutChange("12.345.678-k!#")
        vm.onFolioChange("12a34")
        vm.onMontoChange("$ 1.000.000")

        assertEquals("12.345.678-K", vm.estado.value.rutEmisor)
        assertEquals("1234", vm.estado.value.folio)
        assertEquals("1000000", vm.estado.value.monto)
    }

    // ---------- Tope (RN-01) ----------
    @Test
    fun tope_porGasto_superado_pideJustificacion() = runTest {
        val vm = nuevo()
        vm.onCategoriaChange(combustible)
        vm.onMontoChange("92000")

        val tope = vm.estado.value.tope!!
        assertEquals(12_000, tope.exceso)
        assertTrue(tope.requiereJustificacion)
    }

    @Test
    fun tope_diario_restaLoYaGastadoEseDia() = runTest {
        coEvery { gastoRepo.acumuladoDelDia(1, 2, any(), 0) } returns 8_000
        val vm = nuevo()
        vm.onCategoriaChange(alimentacion)
        vm.onFechaChange(Datos.HOY)
        vm.onMontoChange("10000")

        val tope = vm.estado.value.tope!!
        assertEquals(7_000, tope.admitido)
        assertEquals(3_000, tope.exceso)
    }

    // ---------- Ubicación ----------
    @Test
    fun ubicacion() = runTest {
        val vm = nuevo()
        vm.onBuscandoUbicacion()
        assertTrue(vm.estado.value.buscandoUbicacion)

        vm.onUbicacion(-36.82, -73.05)
        assertEquals(-36.82, vm.estado.value.latitud!!, 0.0001)
        assertFalse(vm.estado.value.buscandoUbicacion)

        vm.onUbicacionError("Sin permiso de ubicación")
        assertEquals("Sin permiso de ubicación", vm.estado.value.mensajeUbicacion)
    }

    // ---------- Guardar ----------
    @Test
    fun formularioVacio_muestraErrores_yNoGuarda() = runTest {
        val vm = nuevo()
        vm.onGuardar()

        val err = vm.estado.value.errores
        assertNotNull(err.categoria)
        assertNotNull(err.foto)
        assertNotNull(err.rut)
        assertNotNull(err.folio)
        assertNotNull(err.proveedor)
        assertNotNull(err.monto)
        assertNotNull(err.medioPago)
        assertNotNull(err.descripcion)
        coVerify(exactly = 0) { gastoRepo.guardar(any()) }
    }

    @Test
    fun despuesDeIntentar_cadaCambioRevalida() = runTest {
        val vm = nuevo()
        vm.onGuardar()
        vm.onProveedorChange("Copec")
        assertNull(vm.estado.value.errores.proveedor)
    }

    @Test
    fun formularioValido_guardaElGasto() = runTest {
        val enviado = slot<Gasto>()
        coEvery { gastoRepo.guardar(capture(enviado)) } returns 10L
        val vm = nuevo()
        vm.llenar()

        vm.onGuardar()

        assertTrue(vm.estado.value.guardado)
        with(enviado.captured) {
            assertEquals(0L, id)                        // nuevo → POST
            assertEquals(1L, rendicionId)
            assertEquals("12345678-5", rutEmisor)       // normalizado
            assertEquals("Copec", proveedor)            // sin espacios
            assertEquals(50_000, montoAdmitido)
            assertNull(justificacion)
            assertNull(ordenTrabajo)
            assertEquals("CC-SERV-SUR", centroCosto)
        }
    }

    @Test
    fun ticket_noLlevaRutNiFolio() = runTest {
        val enviado = slot<Gasto>()
        coEvery { gastoRepo.guardar(capture(enviado)) } returns 10L
        val vm = nuevo()
        vm.llenar()
        vm.onTipoDocumentoChange(TipoDocumento.TICKET)

        vm.onGuardar()

        assertNull(enviado.captured.rutEmisor)
        assertNull(enviado.captured.folio)
        coVerify(exactly = 0) { gastoRepo.rendicionDelDuplicado(any(), any(), any()) }
    }

    @Test
    fun excesoSinJustificacion_noGuarda_yConJustificacionSi() = runTest {
        val enviado = slot<Gasto>()
        coEvery { gastoRepo.guardar(capture(enviado)) } returns 10L
        val vm = nuevo()
        vm.llenar(monto = "92000")

        vm.onGuardar()
        assertNotNull(vm.estado.value.errores.justificacion)

        vm.onJustificacionChange("Viaje largo con equipos médicos")
        vm.onGuardar()
        assertEquals("Viaje largo con equipos médicos", enviado.captured.justificacion)
        assertEquals(92_000, enviado.captured.montoAdmitido)     // permite exceso: se admite completo
    }

    @Test
    fun tarjetaSinTenerla_daError() = runTest {
        val vm = nuevo()
        vm.llenar()
        vm.onMedioPagoChange(MedioPago.TARJETA_CORPORATIVA)
        vm.onGuardar()
        assertNotNull(vm.estado.value.errores.medioPago)
    }

    @Test
    fun comprobanteDuplicado_marcaElFolio_yNoGuarda() = runTest {
        coEvery { gastoRepo.rendicionDelDuplicado("12345678-5", "1001", 0) } returns "RND-2026-000004"
        val vm = nuevo()
        vm.llenar()

        vm.onGuardar()

        assertEquals("Este comprobante ya está rendido en RND-2026-000004", vm.estado.value.errores.folio)
        coVerify(exactly = 0) { gastoRepo.guardar(any()) }
    }

    @Test
    fun conflicto409DelServidor_seMuestraEnElFolio() = runTest {
        coEvery { gastoRepo.guardar(any()) } throws errorHttp(409, "Este comprobante ya está rendido en RND-2026-000002")
        val vm = nuevo()
        vm.llenar()

        vm.onGuardar()

        assertEquals("Este comprobante ya está rendido en RND-2026-000002", vm.estado.value.errores.folio)
        assertFalse(vm.estado.value.guardado)
    }

    @Test
    fun sinConexion_muestraAviso() = runTest {
        val avisos = capturarAvisos()
        coEvery { gastoRepo.guardar(any()) } throws IOException("timeout")
        val vm = nuevo()
        vm.llenar()

        vm.onGuardar()

        assertFalse(vm.estado.value.guardando)
        assertFalse(vm.estado.value.guardado)
        assertTrue(avisos.single().startsWith("Sin conexión"))
    }

    @Test
    fun editarObservado_exigeRespuesta_yConservaElId() = runTest {
        val enviado = slot<Gasto>()
        coEvery { gastoRepo.guardar(capture(enviado)) } returns 5L
        coEvery { gastoRepo.obtener(5) } returns
            Datos.gasto(id = 5, estado = EstadoGasto.OBSERVADO, comentario = "La foto está borrosa")
        coEvery { catalogoRepo.categoria(1) } returns combustible
        val vm = GastoViewModel(sesion(1), usuarioRepo, rendicionRepo, gastoRepo, catalogoRepo)
        vm.cargar(1, 5)

        vm.onGuardar()
        assertNotNull(vm.estado.value.errores.respuesta)

        vm.onRespuestaChange("Adjunté una foto nueva")
        vm.onCentroCostoChange("CC-SERV-SUR")
        vm.onGuardar()

        assertEquals(5L, enviado.captured.id)                       // mismo gasto → PUT
        assertEquals("Adjunté una foto nueva", enviado.captured.respuestaTecnico)
        assertEquals(EstadoGasto.OBSERVADO, enviado.captured.estado)  // el estado lo cambia el servidor
    }
}
