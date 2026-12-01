// ================================================================================================
// Archivo   : MuseumDetailViewModelTest.kt (src/test: prueba unitaria, se ejecuta en el PC sin emulador)
// Propósito : Verifica que la ficha de un museo cargue el clima de la API externa y que maneje
//             el error si no hay conexión. Los repositorios se simulan con MockK.
// ================================================================================================
package cl.duoc.museo.ui.viewmodel                         // Mismo paquete que la clase probada

import androidx.lifecycle.SavedStateHandle                  // Recibe el id del museo (como en la navegación)
import cl.duoc.museo.data.repository.MuseumRepository       // Dependencia que se simula
import cl.duoc.museo.data.repository.WeatherInfo            // Modelo del clima
import cl.duoc.museo.data.repository.WeatherRepository      // Dependencia que se simula (API externa)
import cl.duoc.museo.testutil.Fixtures                      // Datos de prueba
import io.kotest.matchers.shouldBe                          // Verifica que dos valores sean iguales
import io.kotest.matchers.string.shouldContain              // Verifica que un texto contenga otro
import io.mockk.coEvery                                     // Programa la respuesta de una función suspend
import io.mockk.every                                       // Programa la respuesta de una función normal
import io.mockk.mockk                                       // Crea un objeto simulado (mock)
import kotlinx.coroutines.Dispatchers                       // Hilos donde corren las corrutinas
import kotlinx.coroutines.ExperimentalCoroutinesApi         // setMain/resetMain son experimentales
import kotlinx.coroutines.flow.flowOf                       // Flujo con un valor fijo
import kotlinx.coroutines.test.StandardTestDispatcher       // Dispatcher controlado por la prueba
import kotlinx.coroutines.test.advanceUntilIdle             // Ejecuta todas las corrutinas pendientes
import kotlinx.coroutines.test.resetMain                    // Restaura Dispatchers.Main
import kotlinx.coroutines.test.runTest                      // Ejecuta código suspend en una prueba
import kotlinx.coroutines.test.setMain                      // Reemplaza Dispatchers.Main
import org.junit.After                                      // Se ejecuta después de cada prueba
import org.junit.Before                                     // Se ejecuta antes de cada prueba
import org.junit.Test                                       // Marca cada función como prueba
import java.io.IOException                                  // Error típico de red

// ================================================================================================
// Clase     : MuseumDetailViewModelTest
// Propósito : Agrupa las pruebas del ViewModel de la ficha de museo.
// ================================================================================================
@OptIn(ExperimentalCoroutinesApi::class)
class MuseumDetailViewModelTest {

    private val museums = mockk<MuseumRepository>(relaxUnitFun = true) // Repositorio falso de museos
    private val weather = mockk<WeatherRepository>()                     // API del clima falsa
    private val museo = Fixtures.museum(id = 1)                          // Museo en Santiago (-33.43, -70.64)
    private val climaDePrueba = WeatherInfo(
        temperature = 22, apparentTemperature = 21, humidity = 40, windSpeed = 10,
        description = "Despejado", emoji = "☀️", isDay = true, days = emptyList()
    )

    // --------------------------------------------------------------------------------------------
    // Función   : prepararCorrutinas
    // Propósito : viewModelScope usa Dispatchers.Main, que no existe fuera de Android. Se reemplaza
    //             por un dispatcher de prueba; runTest lo usa para controlar el tiempo.
    // --------------------------------------------------------------------------------------------
    @Before
    fun prepararCorrutinas() {
        Dispatchers.setMain(StandardTestDispatcher())         // Main controlado por la prueba
        every { museums.observeMuseum(1) } returns flowOf(museo)
        every { museums.observeIsFavorite(1) } returns flowOf(false)
        coEvery { museums.getMuseum(1) } returns museo
    }

    // --------------------------------------------------------------------------------------------
    // Función   : restaurarCorrutinas
    // Propósito : Devuelve Dispatchers.Main a su estado original para no afectar otras pruebas.
    // --------------------------------------------------------------------------------------------
    @After
    fun restaurarCorrutinas() {
        Dispatchers.resetMain()                               // Restaura Main
    }

    private fun crearViewModel() =
        MuseumDetailViewModel(SavedStateHandle(mapOf("id" to 1L)), museums, weather)

    // --------------------------------------------------------------------------------------------
    // Prueba    : 7. al abrir la ficha, carga el clima del museo
    // Verifica  : que el estado del clima pase a Success con los datos de la API externa.
    // --------------------------------------------------------------------------------------------
    @Test
    fun alAbrir_cargaElClimaDelMuseo() = runTest {
        coEvery { weather.getWeather(-33.43, -70.64) } returns Result.success(climaDePrueba) // Preparar

        val viewModel = crearViewModel()                      // Actuar: init pide el clima
        advanceUntilIdle()                                    // Espera a que termine la corrutina

        viewModel.weather.value shouldBe WeatherUiState.Success(climaDePrueba) // Verificar
    }

    // --------------------------------------------------------------------------------------------
    // Prueba    : 8. si falla la API del clima, guarda un mensaje de error
    // Verifica  : que la app no se cierre y que la tarjeta muestre el error con opción de reintentar.
    // --------------------------------------------------------------------------------------------
    @Test
    fun siFallaElClima_guardaElError() = runTest {
        coEvery { weather.getWeather(any(), any()) } returns Result.failure(IOException("Sin conexión")) // Preparar

        val viewModel = crearViewModel()                      // Actuar
        advanceUntilIdle()

        val estado = viewModel.weather.value as WeatherUiState.Error // Verificar: quedó en error
        estado.message shouldContain "clima"                  // Con un mensaje para el usuario
    }
}
