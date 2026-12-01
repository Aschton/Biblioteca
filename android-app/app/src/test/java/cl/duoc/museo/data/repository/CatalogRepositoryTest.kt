// ================================================================================================
// Archivo   : CatalogRepositoryTest.kt (src/test: prueba unitaria, se ejecuta en el PC sin emulador)
// Propósito : Verifica que CatalogRepository lea y elimine productos en el microservicio ms-catalogo,
//             usando la API y la base local (Room) simuladas con MockK.
// ================================================================================================
package cl.duoc.museo.data.repository                      // Mismo paquete que la clase probada

import cl.duoc.museo.data.SessionManager                    // Sesión del usuario
import cl.duoc.museo.data.local.AppDatabase                 // Base local (Room)
import cl.duoc.museo.data.local.ProductDao                  // Tabla local de productos
import cl.duoc.museo.data.remote.CatalogoApi                // Dependencia que se simula (microservicio)
import cl.duoc.museo.testutil.Fixtures                      // Datos de prueba
import io.kotest.matchers.shouldBe                          // Verifica que dos valores sean iguales
import io.mockk.coEvery                                     // Programa la respuesta de una función suspend
import io.mockk.coVerify                                    // Comprueba que una función suspend se llamó
import io.mockk.every                                       // Programa la respuesta de una función normal
import io.mockk.mockk                                       // Crea un objeto simulado (mock)
import kotlinx.coroutines.test.runTest                      // Ejecuta código suspend dentro de una prueba
import org.junit.Test                                       // Marca cada función como prueba
import retrofit2.Response                                   // Tipo de respuesta del DELETE

// ================================================================================================
// Clase     : CatalogRepositoryTest
// Propósito : Agrupa las pruebas del repositorio del catálogo.
// ================================================================================================
class CatalogRepositoryTest {

    private val api = mockk<CatalogoApi>()                  // Microservicio falso
    private val productDao = mockk<ProductDao>(relaxUnitFun = true) // Tabla falsa: acepta escrituras
    private val db = mockk<AppDatabase> { every { productDao() } returns productDao }
    private val session = mockk<SessionManager>()
    private val repository = CatalogRepository(db, api, session) // Repositorio real con dependencias falsas

    // --------------------------------------------------------------------------------------------
    // Prueba    : 4. refresh guarda los productos que entrega el microservicio
    // Verifica  : que los productos del GET /api/products se guarden en la base local.
    // --------------------------------------------------------------------------------------------
    @Test
    fun refresh_guardaLosProductosDelMicroservicio() = runTest {
        coEvery { api.products(any(), any()) } returns listOf(Fixtures.productDto(1), Fixtures.productDto(2)) // Preparar

        val conectado = repository.refresh()                  // Actuar

        conectado shouldBe true                               // Verificar: hubo conexión
        coVerify { productDao.upsertAll(match { it.size == 2 }) } // Se guardaron los 2 productos
    }

    // --------------------------------------------------------------------------------------------
    // Prueba    : 5. delete elimina en el microservicio y en la base local
    // Verifica  : que se llame al DELETE /api/products/{id} y después se borre la copia local.
    // --------------------------------------------------------------------------------------------
    @Test
    fun delete_eliminaEnElMicroservicioYEnLaCache() = runTest {
        coEvery { api.deleteProduct(2) } returns Response.success(Unit) // Preparar: el servidor acepta

        val eliminado = repository.delete(Fixtures.product(id = 2)) // Actuar

        eliminado shouldBe true                               // Verificar
        coVerify(exactly = 1) { api.deleteProduct(2) }        // Se pidió al microservicio
        coVerify(exactly = 1) { productDao.deleteById(2) }    // Y se borró localmente
    }
}
