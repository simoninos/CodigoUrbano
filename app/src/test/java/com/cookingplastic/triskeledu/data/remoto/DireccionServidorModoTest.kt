package com.cookingplastic.triskeledu.data.remoto

import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

//BKD-01: modo Local y automático. Lo que se elige sobrevive al cerrar la app
class DireccionServidorModoTest {

    private var url: String? = null
    private var modo: String? = null
    private fun direccion() = DireccionServidor(
        "http://10.0.2.2:8080/", leer = { url }, guardar = { url = it }, leerModo = { modo }, guardarModo = { modo = it }
    )

    @Test
    fun sinNadaGuardado_parteEnLocal() {
        assertTrue(direccion().modoLocal.value)
    }

    @Test
    fun conModoAutoGuardado_parteEnAutomatico() {
        modo = DireccionServidor.MODO_AUTO
        assertFalse(direccion().modoLocal.value)
    }

    @Test
    fun usarDetectada_guardaLaDireccionYElModo_yLaRecuerdaAlReabrir() {
        direccion().usarDetectada("http://192.168.43.25:8090/".toHttpUrl())

        assertEquals("auto", modo)
        val reabierta = direccion()
        assertFalse(reabierta.modoLocal.value)
        assertEquals("http://192.168.43.25:8090/", reabierta.actual.value.toString())
    }

    @Test
    fun desactivarLocal_cambiaElModo_peroNoLaDireccion() {
        val dir = direccion()
        dir.desactivarLocal()

        assertFalse(dir.modoLocal.value)
        assertEquals("http://10.0.2.2:8080/", dir.actual.value.toString())
    }

    @Test
    fun usarLocal_vuelveALaDeFabrica() {
        val dir = direccion()
        dir.usarDetectada("http://192.168.43.25:8090/".toHttpUrl())

        dir.usarLocal()

        assertTrue(dir.modoLocal.value)
        assertEquals("local", modo)
        assertEquals("http://10.0.2.2:8080/", dir.actual.value.toString())
    }

    @Test
    fun usarLocal_conLocalhost_quedaGuardado() {
        direccion().usarLocal("http://localhost:8090/".toHttpUrl())

        assertEquals("http://localhost:8090/", direccion().actual.value.toString())
    }

    @Test
    fun candidatosLocales_primeroLaDeFabrica_despuesEmuladorYLocalhost_enLosDosPuertos() {
        val candidatas = DireccionServidor.candidatosLocales("http://10.0.2.2:8080/".toHttpUrl()).map { it.toString() }

        assertEquals("http://10.0.2.2:8080/", candidatas.first())
        assertTrue("http://10.0.2.2:8090/" in candidatas)
        assertTrue("http://localhost:8090/" in candidatas)
        assertTrue("http://localhost:8080/" in candidatas)
        assertEquals(candidatas.size, candidatas.distinct().size)
    }

    @Test
    fun puertosDelGateway_primeroEl8090() {
        assertEquals(listOf(8090, 8080), DireccionServidor.PUERTOS_GATEWAY)
    }
}
