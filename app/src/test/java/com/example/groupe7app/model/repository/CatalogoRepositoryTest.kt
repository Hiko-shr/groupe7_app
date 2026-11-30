package com.example.groupe7app.model.repository

import com.example.groupe7app.Datos
import com.example.groupe7app.model.dao.CategoriaDao
import com.example.groupe7app.model.dao.CentroCostoDao
import com.example.groupe7app.model.remote.CategoriaDto
import com.example.groupe7app.model.remote.CentroCostoDto
import com.example.groupe7app.model.remote.RendicionesApi
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import java.io.IOException

class CatalogoRepositoryTest {

    private val categoriaDao = mockk<CategoriaDao>(relaxUnitFun = true)
    private val centroDao = mockk<CentroCostoDao>(relaxUnitFun = true)
    private val api = mockk<RendicionesApi>()
    private lateinit var repo: CatalogoRepository

    @Before
    fun preparar() {
        // Los Flow se arman al crear el repositorio, así que se configuran antes
        every { categoriaDao.todas() } returns flowOf(listOf(Datos.categoria()))
        every { centroDao.todos() } returns flowOf(emptyList())
        repo = CatalogoRepository(categoriaDao, centroDao, api)
    }

    @Test
    fun categorias_reemplazaLasLocalesPorLasDelServidor() = runTest {
        coEvery { api.categorias() } returns listOf(
            CategoriaDto(1, "Combustible", 80_000, null, true),
            CategoriaDto(2, "Alimentación", null, 15_000, false)
        )

        assertEquals(listOf(listOf(Datos.categoria())), repo.categorias.toList())
        coVerify { categoriaDao.eliminarExcepto(listOf(1L, 2L)) }
        coVerify { categoriaDao.guardarTodas(match { it.size == 2 }) }
    }

    @Test
    fun centrosCosto_reemplazaLosLocalesPorLosDelServidor() = runTest {
        coEvery { api.centrosCosto() } returns listOf(CentroCostoDto("CC-SERV-SUR", "Servicio Sur"))

        repo.centrosCosto.toList()
        coVerify { centroDao.eliminarExcepto(listOf("CC-SERV-SUR")) }
        coVerify { centroDao.guardarTodos(match { it.single().codigo == "CC-SERV-SUR" }) }
    }

    @Test
    fun categoria_siEstaEnRoom_noLlamaAlServidor() = runTest {
        coEvery { categoriaDao.obtener(1) } returns Datos.categoria()

        assertEquals("Combustible", repo.categoria(1)?.nombre)
        coVerify(exactly = 0) { api.categorias() }
    }

    @Test
    fun categoria_siNoEsta_laDescargaYVuelveABuscar() = runTest {
        val nueva = Datos.categoria(id = 3, nombre = "Peajes")
        coEvery { categoriaDao.obtener(3) } returnsMany listOf(null, nueva)
        coEvery { api.categorias() } returns listOf(CategoriaDto(3, "Peajes", null, null, true))

        assertEquals("Peajes", repo.categoria(3)?.nombre)
        coVerify { categoriaDao.guardarTodas(any()) }
    }

    @Test
    fun categoria_sinServidorNiRoom_devuelveNull() = runTest {
        coEvery { categoriaDao.obtener(9) } returns null
        coEvery { api.categorias() } throws IOException("sin red")

        assertNull(repo.categoria(9))
    }
}
