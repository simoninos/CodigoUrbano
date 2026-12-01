package com.cookingplastic.triskeledu.ui.screens.login

import com.cookingplastic.triskeledu.data.remoto.DireccionServidor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

//P01, "Servidor": Local o búsqueda automática, sin escribir direcciones
@OptIn(ExperimentalCoroutinesApi::class)
class ServidorViewModelTest {

    private var url: String? = null
    private var modo: String? = null
    private fun direccion() = DireccionServidor(
        "http://10.0.2.2:8080/", leer = { url }, guardar = { url = it }, leerModo = { modo }, guardarModo = { modo = it }
    )
    private val detectada = "http://192.168.43.25:8090/".toHttpUrl()

    @Before
    fun antes() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun despues() = Dispatchers.resetMain()

    @Test
    fun alAbrir_enLocal_muestraLaDeFabrica_sinBuscar() {
        var busquedas = 0
        val vm = ServidorViewModel(direccion(), probar = { true }, detectar = { busquedas++; detectada })

        assertTrue(vm.estado.value.modoLocal)
        assertEquals("http://10.0.2.2:8080", vm.estado.value.actual)
        assertEquals(0, busquedas)
    }

    @Test
    fun alAbrir_enLocal_siLaDeFabricaNoResponde_eligeLocalhostDelUsb() {
        //teléfono por USB con adb reverse tcp:8090: 10.0.2.2 no existe, localhost:8090 sí
        val vm = ServidorViewModel(direccion(), probar = { it.host == "localhost" && it.port == 8090 }, detectar = { null })

        assertTrue(vm.estado.value.modoLocal)
        assertEquals("http://localhost:8090", vm.estado.value.actual)
        assertEquals(true, vm.estado.value.responde)
        assertEquals("http://localhost:8090/", url)
    }

    @Test
    fun alAbrir_enLocal_sinBackend_conservaLaGuardada_yAvisa() {
        url = "http://localhost:8090/"
        val vm = ServidorViewModel(direccion(), probar = { false }, detectar = { null })

        assertEquals("http://localhost:8090", vm.estado.value.actual)
        assertEquals(false, vm.estado.value.responde)
        assertEquals(ServidorViewModel.SIN_LOCAL, vm.estado.value.mensaje)
    }

    @Test
    fun abrirYCerrarElDialogo() {
        val vm = ServidorViewModel(direccion(), probar = { true }, detectar = { null })

        vm.onEvent(ServidorUiEvent.OnAbrir)
        assertTrue(vm.estado.value.dialogoAbierto)
        vm.onEvent(ServidorUiEvent.OnCerrar)
        assertFalse(vm.estado.value.dialogoAbierto)
    }

    @Test
    fun apagarLocal_buscaEnLaRed_yUsaLaEncontrada() {
        val dir = direccion()
        val vm = ServidorViewModel(dir, probar = { true }, detectar = { detectada })

        vm.onEvent(ServidorUiEvent.OnLocalChange(false))

        assertFalse(vm.estado.value.modoLocal)
        assertEquals("http://192.168.43.25:8090", vm.estado.value.actual)
        assertEquals(true, vm.estado.value.responde)
        assertFalse(vm.estado.value.buscando)
        assertEquals("auto", modo)
    }

    @Test
    fun apagarLocal_sinServidorEnLaRed_avisa_yQuedaEnAutomatico() {
        val vm = ServidorViewModel(direccion(), probar = { true }, detectar = { null })

        vm.onEvent(ServidorUiEvent.OnLocalChange(false))

        assertEquals(false, vm.estado.value.responde)
        assertTrue(vm.estado.value.mensaje!!.startsWith(ServidorViewModel.NO_ENCONTRADO))
        assertFalse(vm.estado.value.modoLocal)
        assertEquals("http://10.0.2.2:8080", vm.estado.value.actual)
    }

    @Test
    fun mientrasBusca_estadoBuscando() = runTest {
        val espera = CompletableDeferred<HttpUrl?>()
        val vm = ServidorViewModel(direccion(), probar = { true }, detectar = { espera.await() })

        vm.onEvent(ServidorUiEvent.OnLocalChange(false))
        assertTrue(vm.estado.value.buscando)
        assertNull(vm.estado.value.responde)

        espera.complete(detectada)
        assertFalse(vm.estado.value.buscando)
        assertEquals(true, vm.estado.value.responde)
    }

    @Test
    fun buscarDeNuevo_vuelveAPreguntar() {
        var busquedas = 0
        val vm = ServidorViewModel(direccion(), probar = { true }, detectar = { busquedas++; if (busquedas == 1) null else detectada })

        vm.onEvent(ServidorUiEvent.OnLocalChange(false))
        vm.onEvent(ServidorUiEvent.OnBuscar)

        assertEquals(2, busquedas)
        assertEquals(true, vm.estado.value.responde)
        assertNull(vm.estado.value.mensaje)
    }

    @Test
    fun encenderLocal_usaLaPrimeraLocalQueResponde() {
        modo = DireccionServidor.MODO_AUTO
        url = detectada.toString()
        val vm = ServidorViewModel(direccion(), probar = { it.host == "localhost" && it.port == 8090 || it == detectada }, detectar = { null })

        vm.onEvent(ServidorUiEvent.OnLocalChange(true))

        assertTrue(vm.estado.value.modoLocal)
        assertEquals("http://localhost:8090", vm.estado.value.actual)
        assertEquals(true, vm.estado.value.responde)
        assertEquals("local", modo)
    }

    @Test
    fun encenderLocal_sinRespuesta_quedaLaDeFabrica_yAvisa() {
        modo = DireccionServidor.MODO_AUTO
        url = detectada.toString()
        var primera = true
        //la guardada responde al abrir (no busca); después nada responde
        val vm = ServidorViewModel(direccion(), probar = { if (primera) { primera = false; true } else false }, detectar = { null })

        vm.onEvent(ServidorUiEvent.OnLocalChange(true))

        assertEquals("http://10.0.2.2:8080", vm.estado.value.actual)
        assertEquals(false, vm.estado.value.responde)
        assertEquals(ServidorViewModel.SIN_LOCAL, vm.estado.value.mensaje)
    }

    @Test
    fun enAutomatico_siLaGuardadaResponde_noBusca() {
        modo = DireccionServidor.MODO_AUTO
        url = detectada.toString()
        var busquedas = 0
        val vm = ServidorViewModel(direccion(), probar = { true }, detectar = { busquedas++; null })

        assertEquals(0, busquedas)
        assertEquals(true, vm.estado.value.responde)
        assertEquals("http://192.168.43.25:8090", vm.estado.value.actual)
    }

    @Test
    fun enAutomatico_siLaGuardadaNoResponde_buscaSola() {
        modo = DireccionServidor.MODO_AUTO
        url = "http://192.168.43.99:8090/"
        val vm = ServidorViewModel(direccion(), probar = { false }, detectar = { detectada })

        assertEquals("http://192.168.43.25:8090", vm.estado.value.actual)
        assertEquals(true, vm.estado.value.responde)
    }

    @Test
    fun enAutomatico_sinGuardadaQueResponda_niServidorEnLaRed_avisa() {
        modo = DireccionServidor.MODO_AUTO
        val vm = ServidorViewModel(direccion(), probar = { false }, detectar = { null })

        assertEquals(false, vm.estado.value.responde)
        assertTrue(vm.estado.value.mensaje!!.startsWith(ServidorViewModel.NO_ENCONTRADO))
    }

    @Test
    fun cambiarElInterruptor_cancelaLaBusquedaAnterior() = runTest {
        val espera = CompletableDeferred<HttpUrl?>()
        val dir = direccion()
        val vm = ServidorViewModel(dir, probar = { it == dir.deFabrica }, detectar = { espera.await() })

        vm.onEvent(ServidorUiEvent.OnLocalChange(false))
        vm.onEvent(ServidorUiEvent.OnLocalChange(true))
        espera.complete(detectada)

        assertTrue(vm.estado.value.modoLocal)
        assertEquals("http://10.0.2.2:8080", vm.estado.value.actual)
    }

    @Test
    fun enAutomatico_conLocalhostGuardado_buscaEnLaRed_sinUsarLocalhost() {
        //venía de Local con adb reverse: aunque localhost responda, en automático hay que buscar en la red
        modo = DireccionServidor.MODO_AUTO
        url = "http://localhost:8090/"
        var anterior: HttpUrl? = detectada
        val vm = ServidorViewModel(direccion(), probar = { true }, detectar = { anterior = it; detectada })

        assertNull(anterior)
        assertEquals("http://192.168.43.25:8090", vm.estado.value.actual)
    }

    @Test
    fun buscar_pasaLaUltimaDireccionDeLaRed_paraProbarlaPrimero() {
        modo = DireccionServidor.MODO_AUTO
        url = "http://192.168.43.99:8090/"
        var anterior: HttpUrl? = null
        ServidorViewModel(direccion(), probar = { false }, detectar = { anterior = it; detectada })

        assertEquals("http://192.168.43.99:8090/", anterior.toString())
    }

    @Test
    fun aviso_diceEnQueRedSeBusco() {
        val vm = ServidorViewModel(direccion(), probar = { true }, detectar = { null }, redes = { listOf("10.84.210.x") })

        vm.onEvent(ServidorUiEvent.OnLocalChange(false))

        assertEquals("${ServidorViewModel.NO_ENCONTRADO} (se buscó en 10.84.210.x)", vm.estado.value.mensaje)
    }

    @Test
    fun mostrar_quitaLaBarraFinal() {
        assertEquals("http://10.0.2.2:8080", ServidorViewModel.mostrar("http://10.0.2.2:8080/".toHttpUrl()))
    }
}
