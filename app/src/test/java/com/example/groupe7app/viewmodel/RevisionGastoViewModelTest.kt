package com.example.groupe7app.viewmodel

import com.example.groupe7app.Datos
import com.example.groupe7app.MainDispatcherRule
import com.example.groupe7app.capturarAvisos
import com.example.groupe7app.errorHttp
import com.example.groupe7app.model.entity.Gasto
import com.example.groupe7app.model.enums.EstadoGasto
import com.example.groupe7app.model.enums.EstadoRendicion
import com.example.groupe7app.model.enums.MotivoRechazo
import com.example.groupe7app.model.repository.CatalogoRepository
import com.example.groupe7app.model.repository.GastoRepository
import com.example.groupe7app.model.repository.RendicionRepository
import com.example.groupe7app.model.repository.UsuarioRepository
import com.example.groupe7app.sesion
import io.mockk.Runs
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.just
import io.mockk.mockk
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

class RevisionGastoViewModelTest {

    @get:Rule val main = MainDispatcherRule()

    private val gastoRepo = mockk<GastoRepository>()
    private val rendicionRepo = mockk<RendicionRepository>()
    private val catalogoRepo = mockk<CatalogoRepository>()
    private val usuarioRepo = mockk<UsuarioRepository>()

    // Boleta de 92.000 con tope 80.000: se propone aprobar 80.000
    private val enviado = Datos.gasto(id = 3, monto = 92_000, admitido = 80_000, estado = EstadoGasto.ENVIADO)

    @Before
    fun preparar() {
        coEvery { catalogoRepo.categoria(1) } returns Datos.categoria()
        every { rendicionRepo.obtener(1) } returns flowOf(Datos.rendicion(id = 1, estado = EstadoRendicion.ENVIADA))
        every { usuarioRepo.obtener(1) } returns flowOf(Datos.usuario())
        coEvery { gastoRepo.resolver(any(), any(), any(), any(), any(), any()) } just Runs
    }

    private fun crear(gasto: Gasto? = enviado): RevisionGastoViewModel {
        coEvery { gastoRepo.obtener(3) } returns gasto
        return RevisionGastoViewModel(sesion(5), gastoRepo, rendicionRepo, catalogoRepo, usuarioRepo)
            .also { it.cargar(3) }
    }

    // ---------- Carga ----------
    @Test
    fun cargar_proponeAprobarLoAdmitido() = runTest {
        val e = crear().estado.value
        assertEquals("80000", e.montoAprobado)
        assertEquals("Combustible", e.categoria)
        assertEquals("Matías Soto", e.tecnico)
        assertNull(e.decision)
        assertTrue(e.editable)
    }

    @Test
    fun cargar_gastoYaObservado_muestraLaDecisionPrevia() = runTest {
        val e = crear(enviado.copy(estado = EstadoGasto.OBSERVADO, comentarioRevision = "Falta la foto")).estado.value
        assertEquals(Decision.OBSERVAR, e.decision)
        assertEquals("Falta la foto", e.comentario)
    }

    @Test
    fun cargar_otrasDecisionesPrevias() = runTest {
        assertEquals(Decision.APROBAR, crear(enviado.copy(estado = EstadoGasto.APROBADO, montoAprobado = 70_000)).estado.value.decision)
        assertEquals(Decision.RECHAZAR, crear(enviado.copy(estado = EstadoGasto.RECHAZADO)).estado.value.decision)
    }

    @Test
    fun cargar_rendicionYaNoEnRevision_noEsEditable() = runTest {
        every { rendicionRepo.obtener(1) } returns flowOf(Datos.rendicion(id = 1, estado = EstadoRendicion.APROBADA_JEFATURA))
        assertFalse(crear().estado.value.editable)
    }

    @Test
    fun cargar_gastoInexistente_quedaVacio() = runTest {
        val vm = crear(gasto = null)
        assertNull(vm.estado.value.gasto)
        vm.onGuardar()                                   // sin gasto no hace nada
        coVerify(exactly = 0) { gastoRepo.resolver(any(), any(), any(), any(), any(), any()) }
    }

    // ---------- Validaciones por decisión ----------
    @Test
    fun sinDecision_daError() = runTest {
        val vm = crear()
        vm.onGuardar()
        assertNotNull(vm.estado.value.errores.decision)
    }

    @Test
    fun aprobar_montoMayorAlComprobante_daError_yAlCorregirSeQuita() = runTest {
        val vm = crear()
        vm.onDecisionChange(Decision.APROBAR)
        vm.onMontoAprobadoChange("100000")
        vm.onGuardar()
        assertNotNull(vm.estado.value.errores.montoAprobado)

        vm.onMontoAprobadoChange("$ 80.000")
        assertEquals("80000", vm.estado.value.montoAprobado)
        assertNull(vm.estado.value.errores.montoAprobado)
    }

    @Test
    fun aprobar_correcto() = runTest {
        val vm = crear()
        vm.onDecisionChange(Decision.APROBAR)
        vm.onGuardar()

        assertTrue(vm.estado.value.guardado)
        coVerify { gastoRepo.resolver(enviado, EstadoGasto.APROBADO, 5, 80_000, null, null) }
    }

    @Test
    fun observar_exigeComentario() = runTest {
        val vm = crear()
        vm.onDecisionChange(Decision.OBSERVAR)
        vm.onComentarioChange("corto")
        vm.onGuardar()
        assertNotNull(vm.estado.value.errores.comentario)

        vm.onComentarioChange("La boleta no se lee bien")
        vm.onGuardar()
        coVerify { gastoRepo.resolver(enviado, EstadoGasto.OBSERVADO, 5, null, "La boleta no se lee bien", null) }
    }

    @Test
    fun rechazar_exigeMotivo_yComentarioSiEsOtro() = runTest {
        val vm = crear()
        vm.onDecisionChange(Decision.RECHAZAR)
        vm.onGuardar()
        assertNotNull(vm.estado.value.errores.motivo)

        vm.onMotivoChange(MotivoRechazo.OTRO)
        assertNotNull(vm.estado.value.errores.comentario)

        vm.onMotivoChange(MotivoRechazo.NO_RELACIONADO)
        vm.onGuardar()
        coVerify { gastoRepo.resolver(enviado, EstadoGasto.RECHAZADO, 5, null, null, MotivoRechazo.NO_RELACIONADO) }
    }

    @Test
    fun errorDelServidor_muestraAviso() = runTest {
        val avisos = capturarAvisos()
        coEvery { gastoRepo.resolver(any(), any(), any(), any(), any(), any()) } throws
            errorHttp(409, "La rendición no está en revisión")
        val vm = crear()
        vm.onDecisionChange(Decision.APROBAR)

        vm.onGuardar()

        assertFalse(vm.estado.value.guardado)
        assertFalse(vm.estado.value.guardando)
        assertEquals(listOf("La rendición no está en revisión"), avisos)
    }
}
