package com.cookingplastic.triskeledu.data.remoto

import kotlinx.coroutines.test.runTest
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

//BKD-01: modo automático. La app encuentra el gateway en su red sin que nadie escriba una dirección
class DetectorServidorTest {

    private val puertos = listOf(8090, 8080)

    @Test
    fun candidatos_sonLosVecinosDeLaRed_primeroTodosEn8090_sinLaPropia() {
        val urls = DetectorServidor.candidatos(listOf("192.168.43.20"), puertos)

        assertEquals(253 * 2, urls.size)
        assertEquals("http://192.168.43.1:8090/", urls.first().toString())
        assertEquals("http://192.168.43.2:8090/", urls[1].toString())
        assertTrue(urls.take(253).all { it.port == 8090 })
        assertTrue(urls.none { it.host == "192.168.43.20" })
        assertEquals("http://192.168.43.254:8080/", urls.last().toString())
    }

    @Test
    fun buscar_laUltimaDireccionResponde_noRevisaLaRed() = runTest {
        var preguntas = 0
        val ultima = "http://10.84.210.248:8090/".toHttpUrl()
        val detector = DetectorServidor(ipsLocales = { listOf("10.84.210.55") }, esServidor = { preguntas++; it == ultima },
            registrar = {})

        assertEquals(ultima, detector.buscar(ultima))
        assertEquals(1, preguntas)
    }

    @Test
    fun buscar_laUltimaEsLocal_seIgnora_yRevisaLaRed() = runTest {
        val preguntadas = mutableListOf<String>()
        val detector = DetectorServidor(ipsLocales = { listOf("10.84.210.55") },
            esServidor = { preguntadas += it.host; it.host == "10.84.210.248" }, registrar = {})

        assertEquals("10.84.210.248", detector.buscar("http://localhost:8090/".toHttpUrl())?.host)
        assertTrue("localhost" !in preguntadas)
    }

    @Test
    fun registra_loQueReviso() = runTest {
        val registro = mutableListOf<String>()
        DetectorServidor(ipsLocales = { listOf("10.84.210.55") }, esServidor = { false }, registrar = { registro += it }).buscar()

        assertTrue(registro.any { "506 direcciones en [10.84.210.x]" in it })
        assertTrue(registro.last().contains("no se encontró"))
    }

    @Test
    fun interfaces_seRevisanWifiYPuntoDeAcceso_noLosDatosMoviles() {
        listOf("wlan0", "swlan0", "ap0", "eth0", "rndis0").forEach { assertTrue(it, DetectorServidor.esInterfazDeRedLocal(it)) }
        listOf("rmnet_data1", "ccmni0", "v4-rmnet_data1", "tun0", null).forEach { assertFalse("$it", DetectorServidor.esInterfazDeRedLocal(it)) }
    }

    @Test
    fun redes_yDireccionesLocales() {
        assertEquals(listOf("10.84.210.x", "192.168.43.x"), DetectorServidor.redes(listOf("10.84.210.55", "192.168.43.1", "10.84.210.9")))
        assertTrue(DetectorServidor.esLocal("http://localhost:8090/".toHttpUrl()))
        assertTrue(DetectorServidor.esLocal("http://10.0.2.2:8080/".toHttpUrl()))
        assertFalse(DetectorServidor.esLocal("http://10.84.210.248:8090/".toHttpUrl()))
    }

    @Test
    fun candidatos_dosIpsDeLaMismaRed_noSeRepiten() {
        val urls = DetectorServidor.candidatos(listOf("10.0.2.15", "10.0.2.16"), listOf(8090))

        assertEquals(252, urls.size)
        assertEquals(urls.size, urls.distinct().size)
        assertTrue(urls.any { it.toString() == "http://10.0.2.2:8090/" })
    }

    @Test
    fun candidatos_dosRedes_seBuscanLasDos() {
        val urls = DetectorServidor.candidatos(listOf("192.168.43.1", "10.0.2.15"), listOf(8090))

        assertEquals(253 * 2, urls.size)
        assertTrue(urls.any { it.host.startsWith("192.168.43.") })
        assertTrue(urls.any { it.host.startsWith("10.0.2.") })
    }

    @Test
    fun candidatos_sinRedOConTextoQueNoEsIpv4_quedaVacio() {
        assertTrue(DetectorServidor.candidatos(emptyList(), puertos).isEmpty())
        assertTrue(DetectorServidor.candidatos(listOf("fe80::1", "no-es-ip"), puertos).isEmpty())
    }

    @Test
    fun ipv4Locales_soloDireccionesPrivadas() {
        //en la máquina de pruebas puede no haber red: lo que haya debe ser IPv4 privada
        DetectorServidor.ipv4Locales().forEach { ip ->
            assertEquals(4, ip.split('.').size)
            assertFalse(ip.startsWith("127."))
        }
    }

    @Test
    fun buscar_encuentraElGatewayEnLaRedDelPuntoDeAcceso() = runTest {
        val detector = DetectorServidor(
            ipsLocales = { listOf("192.168.43.1") },
            esServidor = { it.toString() == "http://192.168.43.25:8090/" },
            puertos = puertos
        )

        assertEquals("http://192.168.43.25:8090/", detector.buscar().toString())
    }

    @Test
    fun buscar_enElEmulador_encuentraElComputador() = runTest {
        val detector = DetectorServidor(
            ipsLocales = { listOf("10.0.2.15") },
            esServidor = { it.host == "10.0.2.2" && it.port == 8080 },
            puertos = puertos
        )

        assertEquals("http://10.0.2.2:8080/", detector.buscar().toString())
    }

    @Test
    fun buscar_sinGateway_devuelveNull() = runTest {
        val detector = DetectorServidor(ipsLocales = { listOf("192.168.43.1") }, esServidor = { false }, puertos = puertos)

        assertNull(detector.buscar())
    }

    @Test
    fun buscar_sinRed_devuelveNull_sinPreguntarANadie() = runTest {
        var preguntas = 0
        val detector = DetectorServidor(ipsLocales = { emptyList() }, esServidor = { preguntas++; true })

        assertNull(detector.buscar())
        assertEquals(0, preguntas)
    }

    @Test
    fun primeroQueResponda_conVariosDeUnaVez_devuelveUnoQueResponde() = runTest {
        val urls = (1..20).map { "http://192.168.1.$it:8090/".toHttpUrl() }
        val detector = DetectorServidor(esServidor = { it.host == "192.168.1.7" }, simultaneas = 4)

        assertEquals("192.168.1.7", detector.primeroQueResponda(urls)?.host)
    }

    @Test
    fun primeroQueResponda_listaVacia_devuelveNull() = runTest {
        assertNull(DetectorServidor(esServidor = { true }).primeroQueResponda(emptyList()))
    }

    @Test
    fun esGateway_soloSiContestaConElNombreDeCodigoUrbano() = runTest {
        val servidor = MockWebServer().apply { start() }
        try {
            servidor.enqueue(MockResponse().setBody("""{"servicio":"codigourbano-gateway","servicios":["ms-usuarios"]}"""))
            assertTrue(DetectorServidor.esGatewayCodigoUrbano(servidor.url("/")))
            assertEquals("/api/descubrimiento", servidor.takeRequest().path)

            servidor.enqueue(MockResponse().setBody("""{"status":"UP"}"""))
            assertFalse(DetectorServidor.esGatewayCodigoUrbano(servidor.url("/")))

            servidor.enqueue(MockResponse().setResponseCode(404).setBody("codigourbano-gateway"))
            assertFalse(DetectorServidor.esGatewayCodigoUrbano(servidor.url("/")))
        } finally {
            servidor.shutdown()
        }
    }

    @Test
    fun esGateway_sinNadieEscuchando_esFalse() = runTest {
        val servidor = MockWebServer().apply { start() }
        val url = servidor.url("/")
        servidor.shutdown()

        assertFalse(DetectorServidor.esGatewayCodigoUrbano(url))
    }
}
