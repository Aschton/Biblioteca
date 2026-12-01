// ================================================================================================
// Archivo   : CartViewModelTest.kt (src/test: prueba unitaria, se ejecuta en el PC sin emulador)
// Propósito : Verifica que el carrito calcule bien los totales y que no compre si el servidor
//             está caído. Los repositorios se simulan con MockK.
// ================================================================================================
package cl.duoc.museo.ui.viewmodel                         // Mismo paquete que la clase probada

import cl.duoc.museo.data.local.CartLine                    // Línea del carrito
import cl.duoc.museo.data.repository.Availability           // Respuesta de disponibilidad
import cl.duoc.museo.data.repository.CatalogRepository      // Dependencia que se simula
import cl.duoc.museo.data.repository.OrderRepository        // Dependencia que se simula
import cl.duoc.museo.testutil.Fixtures                      // Datos de prueba
import io.kotest.matchers.shouldBe                          // Verifica que dos valores sean iguales
import io.mockk.coEvery                                     // Programa la respuesta de una función suspend
import io.mockk.coVerify                                    // Comprueba que una función suspend se llamó
import io.mockk.every                                       // Programa la respuesta de una función normal
import io.mockk.mockk                                       // Crea un objeto simulado (mock)
import kotlinx.coroutines.Dispatchers                       // Hilos donde corren las corrutinas
import kotlinx.coroutines.ExperimentalCoroutinesApi         // setMain/resetMain son experimentales
import kotlinx.coroutines.flow.flowOf                       // Flujo con un valor fijo
import kotlinx.coroutines.launch                            // Inicia una corrutina
import kotlinx.coroutines.test.StandardTestDispatcher       // Dispatcher controlado por la prueba
import kotlinx.coroutines.test.advanceUntilIdle             // Ejecuta todas las corrutinas pendientes
import kotlinx.coroutines.test.resetMain                    // Restaura Dispatchers.Main
import kotlinx.coroutines.test.runTest                      // Ejecuta código suspend en una prueba
import kotlinx.coroutines.test.setMain                      // Reemplaza Dispatchers.Main
import org.junit.After                                      // Se ejecuta después de cada prueba
import org.junit.Before                                     // Se ejecuta antes de cada prueba
import org.junit.Test                                       // Marca cada función como prueba

// ================================================================================================
// Clase     : CartViewModelTest
// Propósito : Agrupa las pruebas del ViewModel del carrito.
// ================================================================================================
@OptIn(ExperimentalCoroutinesApi::class)
class CartViewModelTest {

    private val catalog = mockk<CatalogRepository>(relaxUnitFun = true) // Catálogo falso
    private val orders = mockk<OrderRepository>()                        // Pedidos falsos
    private val carritoDePrueba = listOf(                                // 2 libros de $10 + 1 curso de $50
        CartLine(Fixtures.product(id = 1, category = "LIBRO", price = 10.0), 2),
        CartLine(Fixtures.product(id = 2, category = "CURSO", price = 50.0), 1)
    )

    @Before
    fun prepararCorrutinas() {
        Dispatchers.setMain(StandardTestDispatcher())         // Main controlado por la prueba
        every { catalog.observeCart() } returns flowOf(carritoDePrueba)
    }

    @After
    fun restaurarCorrutinas() {
        Dispatchers.resetMain()                               // Restaura Main
    }

    // --------------------------------------------------------------------------------------------
    // Prueba    : 9. calcula subtotal, envío y total
    // Verifica  : 2 x $10 + $50 = $70; envío Chile estándar por 2 unidades físicas = $5;
    //             los cursos no pagan envío; total = $75.
    // --------------------------------------------------------------------------------------------
    @Test
    fun calculaSubtotalEnvioYTotal() = runTest {
        val viewModel = CartViewModel(catalog, orders)        // Preparar
        backgroundScope.launch { viewModel.state.collect {} } // Mantiene activo el estado de la pantalla

        advanceUntilIdle()                                    // Actuar: se calcula el estado
        val estado = viewModel.state.value

        estado.subtotal shouldBe 70.0                         // Verificar
        estado.shipping shouldBe 5.0
        estado.total shouldBe 75.0
    }

    // --------------------------------------------------------------------------------------------
    // Prueba    : 10. al confirmar sin servidor, muestra el error y no crea el pedido
    // Verifica  : que si ms-pedidos o MySQL están caídos, el usuario vea un mensaje y no se compre.
    // --------------------------------------------------------------------------------------------
    @Test
    fun confirmarCompra_sinServidor_muestraError() = runTest {
        coEvery { catalog.checkAvailability(any(), any()) } returns Availability(true, 9, false)
        coEvery { orders.placeOrder(any(), any(), any(), any()) } throws
            IllegalStateException("No se pudo conectar con el servidor")         // Preparar: servidor caído
        val viewModel = CartViewModel(catalog, orders)
        backgroundScope.launch { viewModel.state.collect {} }
        advanceUntilIdle()

        viewModel.checkout()                                  // Actuar: confirmar compra
        advanceUntilIdle()

        viewModel.event.value shouldBe CartEvent.Error("No se pudo conectar con el servidor") // Verificar
        viewModel.busy.value shouldBe false                   // Ya no está procesando
        coVerify(exactly = 1) { orders.placeOrder(any(), any(), any(), any()) } // Lo intentó una vez
    }
}
