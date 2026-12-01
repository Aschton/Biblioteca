// ================================================================================================
// Archivo   : WeatherRepositoryTest.kt (src/test: prueba unitaria, se ejecuta en el PC sin emulador)
// Propósito : Verifica que WeatherRepository entregue el clima de la API externa Open-Meteo,
//             usando una OpenMeteoApi simulada con MockK. No se conecta al servidor real.
// ================================================================================================
package cl.duoc.museo.data.repository                      // Mismo paquete que la clase probada

import cl.duoc.museo.data.remote.CurrentWeatherDto          // Modelo: clima actual
import cl.duoc.museo.data.remote.DailyWeatherDto            // Modelo: pronóstico diario
import cl.duoc.museo.data.remote.ForecastDto                // Modelo: respuesta completa
import cl.duoc.museo.data.remote.OpenMeteoApi               // Dependencia que se simula
import io.kotest.matchers.shouldBe                          // Verifica que dos valores sean iguales
import io.mockk.coEvery                                     // Programa la respuesta de una función suspend
import io.mockk.coVerify                                    // Comprueba que una función suspend se llamó
import io.mockk.mockk                                       // Crea un objeto simulado (mock)
import kotlinx.coroutines.test.runTest                      // Ejecuta código suspend dentro de una prueba
import org.junit.Test                                       // Marca cada función como prueba
import java.io.IOException                                  // Error típico de red

// ================================================================================================
// Clase     : WeatherRepositoryTest
// Propósito : Agrupa las pruebas del repositorio de la API externa.
// ================================================================================================
class WeatherRepositoryTest {

    private val api = mockk<OpenMeteoApi>()                 // API falsa: no hace peticiones HTTP
    private val repository = WeatherRepository(api)         // Repositorio real que usa la API falsa

    private val climaDePrueba = ForecastDto(                // Datos que "responderá" la API falsa
        latitude = -33.43, longitude = -70.64,
        current = CurrentWeatherDto(temperature = 21.6, humidity = 40, apparentTemperature = 20.4,
            isDay = 1, weatherCode = 0, windSpeed = 9.7),
        daily = DailyWeatherDto(
            time = listOf("2026-11-24", "2026-11-25", "2026-11-26"),
            weatherCode = listOf(0, 3, 61),
            maxTemperature = listOf(28.4, 25.0, 19.6),
            minTemperature = listOf(11.5, 10.0, 9.4)
        )
    )

    // --------------------------------------------------------------------------------------------
    // Prueba    : 1. getWeather devuelve el clima traducido para la pantalla
    // Verifica  : que redondee las temperaturas y traduzca el código de clima a texto en español.
    // --------------------------------------------------------------------------------------------
    @Test
    fun getWeather_devuelveElClimaTraducido() = runTest {
        coEvery { api.forecast(any(), any(), any(), any(), any(), any()) } returns climaDePrueba // Preparar

        val clima = repository.getWeather(-33.43, -70.64).getOrThrow()   // Actuar

        clima.temperature shouldBe 22                         // Verificar: 21.6 redondeado
        clima.description shouldBe "Despejado"                // Código 0 = Despejado
        clima.days.size shouldBe 3                            // Pronóstico de 3 días
        clima.days[0].label shouldBe "Hoy"                    // El primer día se llama "Hoy"
    }

    // --------------------------------------------------------------------------------------------
    // Prueba    : 2. getWeather pide el clima de la ubicación del museo
    // Verifica  : que el repositorio pase a la API la latitud y longitud correctas, una sola vez.
    // --------------------------------------------------------------------------------------------
    @Test
    fun getWeather_pideLaUbicacionDelMuseo() = runTest {
        coEvery { api.forecast(any(), any(), any(), any(), any(), any()) } returns climaDePrueba // Preparar

        repository.getWeather(-12.06, -77.03)                 // Actuar: museo en Lima

        coVerify(exactly = 1) { api.forecast(-12.06, -77.03, any(), any(), any(), any()) } // Verificar
    }

    // --------------------------------------------------------------------------------------------
    // Prueba    : 3. getWeather cuando falla la red devuelve un error controlado
    // Verifica  : que la app no se cierre: el repositorio entrega un Result con error.
    // --------------------------------------------------------------------------------------------
    @Test
    fun getWeather_cuandoFallaLaRed_devuelveError() = runTest {
        coEvery { api.forecast(any(), any(), any(), any(), any(), any()) } throws IOException("Sin conexión") // Preparar

        val resultado = repository.getWeather(0.0, 0.0)      // Actuar

        resultado.isFailure shouldBe true                     // Verificar: hubo error
        resultado.exceptionOrNull()?.message shouldBe "Sin conexión" // Es el mismo error de la API
    }
}
