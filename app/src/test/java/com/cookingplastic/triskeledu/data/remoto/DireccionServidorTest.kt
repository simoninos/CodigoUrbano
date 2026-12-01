package com.cookingplastic.triskeledu.data.remoto

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

//BKD-01: la dirección del gateway que usa la app (Local o detectada en la red) y su normalización
@OptIn(ExperimentalCoroutinesApi::class)
class DireccionServidorTest {

    private var guardada: String? = null
    private fun direccion() = DireccionServidor("http://10.0.2.2:8080/", leer = { guardada }, guardar = { guardada = it })

    @Before
    fun antes() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun despues() = Dispatchers.resetMain()

    @Test
    fun normalizar_aceptaLoQueSeEscribeEnLaDemo() {
        assertEquals("http://192.168.43.10:8080/", DireccionServidor.normalizar("192.168.43.10").toString())
        assertEquals("http://192.168.43.10:9000/", DireccionServidor.normalizar(" 192.168.43.10:9000 ").toString())
        assertEquals("http://192.168.43.10:8080/", DireccionServidor.normalizar("http://192.168.43.10:8080/api/puntos?x=1").toString())
        assertEquals("https://gateway.ejemplo.cl:8080/", DireccionServidor.normalizar("https://gateway.ejemplo.cl").toString())
        assertNull(DireccionServidor.normalizar(""))
        assertNull(DireccionServidor.normalizar("192.168 .43.10"))
        assertNull(DireccionServidor.normalizar("ftp://192.168.43.10"))
    }

    @Test
    fun sinNadaGuardado_usaLaDeFabrica_yLaQueSeGuardaSobreviveAlReiniciar() {
        val primera = direccion()
        assertEquals("http://10.0.2.2:8080/", primera.actual.value.toString())

        primera.cambiar("http://192.168.43.10:8080/".toHttpUrl())

        //otra instancia = la app abierta de nuevo
        assertEquals("http://192.168.43.10:8080/", direccion().actual.value.toString())
        direccion().restablecer()
        assertNull(guardada)
    }

    @Test
    fun cadaPeticionVaALaDireccionGuardadaEnEseMomento() = runTest {
        val servidor = MockWebServer().apply { start() }
        servidor.enqueue(MockResponse().setBody("[]"))
        servidor.enqueue(MockResponse().setBody("[]"))
        val dir = direccion()
        //Retrofit se crea con la dirección de fábrica, que aquí no existe
        val api = ClienteBackend.crear("http://10.0.2.2:8080/", token = { null }, alVencer = {}, servidor = { dir.actual.value })
        try {
            dir.cambiar(servidor.url("/"))
            api.puntos()
            api.capsulas()

            assertEquals("/api/puntos", servidor.takeRequest().path)
            assertEquals("/api/capsulas", servidor.takeRequest().path)
        } finally {
            servidor.shutdown()
        }
    }

    @Test
    fun responde_soloSiElGatewayContesta() = runTest {
        val servidor = MockWebServer().apply { start() }
        servidor.enqueue(MockResponse().setBody("""{"status":"UP"}"""))
        val url = servidor.url("/")

        assertTrue(DireccionServidor.responde(url))
        assertEquals("/actuator/health", servidor.takeRequest().path)
        servidor.shutdown()
        assertFalse(DireccionServidor.responde(url))
    }
}
