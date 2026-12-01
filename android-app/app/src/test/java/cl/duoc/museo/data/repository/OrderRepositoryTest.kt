// ================================================================================================
// Archivo   : OrderRepositoryTest.kt (src/test: prueba unitaria, se ejecuta en el PC sin emulador)
// Propósito : Verifica que OrderRepository NO cree pedidos si el microservicio ms-pedidos no responde.
// ================================================================================================
package cl.duoc.museo.data.repository                      // Mismo paquete que la clase probada

import cl.duoc.museo.data.SessionManager                    // Sesión del usuario
import cl.duoc.museo.data.local.AppDatabase                 // Base local (Room)
import cl.duoc.museo.data.local.OrderDao                    // Tabla local de pedidos
import cl.duoc.museo.data.remote.PedidosApi                 // Dependencia que se simula (microservicio)
import cl.duoc.museo.testutil.Fixtures                      // Datos de prueba
import io.kotest.assertions.throwables.shouldThrow          // Verifica que se lance una excepción
import io.kotest.matchers.shouldBe                          // Verifica que dos valores sean iguales
import io.mockk.coEvery                                     // Programa la respuesta de una función suspend
import io.mockk.coVerify                                    // Comprueba que una función suspend se llamó
import io.mockk.every                                       // Programa la respuesta de una función normal
import io.mockk.mockk                                       // Crea un objeto simulado (mock)
import kotlinx.coroutines.test.runTest                      // Ejecuta código suspend dentro de una prueba
import org.junit.Test                                       // Marca cada función como prueba
import java.io.IOException                                  // Error típico de red

// ================================================================================================
// Clase     : OrderRepositoryTest
// Propósito : Agrupa las pruebas del repositorio de pedidos.
// ================================================================================================
class OrderRepositoryTest {

    private val api = mockk<PedidosApi>()                   // Microservicio falso
    private val orderDao = mockk<OrderDao>(relaxUnitFun = true)
    private val db = mockk<AppDatabase> { every { orderDao() } returns orderDao }
    private val session = mockk<SessionManager>()
    private val catalog = mockk<CatalogRepository>(relaxUnitFun = true)
    private val notifications = mockk<NotificationRepository>(relaxUnitFun = true)
    private val repository = OrderRepository(db, api, session, catalog, notifications)

    // --------------------------------------------------------------------------------------------
    // Prueba    : 6. placeOrder sin servidor lanza error y no toca nada
    // Verifica  : que si ms-pedidos (o MySQL) está caído, la compra no se guarde, no se descuente
    //             stock y no se vacíe el carrito.
    // --------------------------------------------------------------------------------------------
    @Test
    fun placeOrder_sinServidor_lanzaErrorYNoGuardaNada() = runTest {
        coEvery { session.current() } returns Fixtures.user()                 // Preparar: hay sesión
        coEvery { api.createOrder(any()) } throws IOException("Sin conexión")   // El servidor falla
        val carrito = listOf(Fixtures.cartLine(Fixtures.product(id = 1, price = 10.0), 2))

        val error = shouldThrow<IllegalStateException> {                       // Actuar
            repository.placeOrder(carrito, "Chile", "ESTANDAR", 5.0)
        }

        error.message shouldBe OrderRepository.NO_SERVER                        // Verificar: mensaje claro
        coVerify(exactly = 0) { orderDao.upsert(any()) }                         // No se guardó el pedido
        coVerify(exactly = 0) { catalog.decreaseStock(any(), any()) }           // No se descontó stock
        coVerify(exactly = 0) { catalog.clearCart() }                           // El carrito sigue igual
    }
}
