package com.cookingplastic.triskeledu.ui.screens.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.cookingplastic.triskeledu.TriskeleduApp
import com.cookingplastic.triskeledu.data.remoto.DetectorServidor
import com.cookingplastic.triskeledu.data.remoto.DireccionServidor
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import okhttp3.HttpUrl

//P01, "Servidor": ya no se escribe ninguna IP. "Local" usa el backend del mismo computador (emulador o adb reverse);
//al apagarlo, la app busca sola el gateway en la red del celular. Al abrir el Login se revisa la dirección guardada:
//si ya no responde, en Local se prueban las direcciones locales y en automático se vuelve a buscar en la red
class ServidorViewModel(
    private val direccion: DireccionServidor,
    //se pueden reemplazar en las pruebas; en la app preguntan al gateway
    private val probar: suspend (HttpUrl) -> Boolean = { DireccionServidor.responde(it) },
    //recibe la última dirección que funcionó en la red (se prueba primero)
    private val detectar: suspend (HttpUrl?) -> HttpUrl? = { DetectorServidor().buscar(it) },
    //las redes del teléfono, para decir en el aviso dónde se buscó
    private val redes: () -> List<String> = { DetectorServidor.redes(DetectorServidor.ipv4Locales()) }
) : ViewModel() {

    private val _estado = MutableStateFlow(
        ServidorUiState(deFabrica = mostrar(direccion.deFabrica), modoLocal = direccion.modoLocal.value)
    )
    val estado: StateFlow<ServidorUiState> = _estado.asStateFlow()

    private var tarea: Job? = null

    init {
        viewModelScope.launch {
            direccion.actual.collect { url -> _estado.update { it.copy(actual = mostrar(url)) } }
        }
        viewModelScope.launch {
            direccion.modoLocal.collect { local -> _estado.update { it.copy(modoLocal = local) } }
        }
        if (direccion.modoLocal.value) revisarLocal() else revisarAutomatico()
    }

    fun onEvent(evento: ServidorUiEvent) {
        when (evento) {
            ServidorUiEvent.OnAbrir -> _estado.update { it.copy(dialogoAbierto = true) }
            ServidorUiEvent.OnCerrar -> _estado.update { it.copy(dialogoAbierto = false) }
            is ServidorUiEvent.OnLocalChange -> if (evento.activo) activarLocal() else {
                direccion.desactivarLocal()
                buscar()
            }
            ServidorUiEvent.OnBuscar -> buscar()
        }
    }

    private fun activarLocal() = lanzar { elegirLocal(sinRespuesta = direccion.deFabrica) }

    //al abrir en Local: la guardada se usa mientras responda (teléfono por USB: localhost con adb reverse). Si no,
    //se eligen de nuevo las locales; sin respuesta se conserva la guardada, por si el backend se está encendiendo
    private fun revisarLocal() = lanzar {
        if (probar(direccion.actual.value)) {
            _estado.update { it.copy(responde = true, mensaje = null) }
        } else {
            elegirLocal(sinRespuesta = direccion.actual.value)
        }
    }

    //prueba a la vez las direcciones locales y usa la primera de la lista que responda
    private suspend fun elegirLocal(sinRespuesta: HttpUrl) {
        val candidatas = DireccionServidor.candidatosLocales(direccion.deFabrica)
        val respuestas = coroutineScope { candidatas.map { async { probar(it) } }.awaitAll() }
        val elegida = candidatas.zip(respuestas).firstOrNull { it.second }?.first
        direccion.usarLocal(elegida ?: sinRespuesta)
        _estado.update { it.copy(responde = elegida != null, mensaje = if (elegida == null) SIN_LOCAL else null) }
    }

    private fun buscar() = lanzar { buscarEnLaRed() }

    //la última encontrada en la red se usa mientras responda; si no, se busca de nuevo sin preguntar.
    //localhost o 10.0.2.2 no cuentan aquí: solo sirven en modo Local (cable USB o emulador)
    private fun revisarAutomatico() = lanzar {
        val actual = direccion.actual.value
        if (!DetectorServidor.esLocal(actual) && probar(actual)) {
            _estado.update { it.copy(responde = true, mensaje = null) }
        } else {
            buscarEnLaRed()
        }
    }

    private suspend fun buscarEnLaRed() {
        val anterior = direccion.actual.value.takeUnless { DetectorServidor.esLocal(it) }
        val encontrada = detectar(anterior)
        if (encontrada != null) direccion.usarDetectada(encontrada)
        val aviso = if (encontrada != null) null else redes().let { r -> if (r.isEmpty()) NO_ENCONTRADO else "$NO_ENCONTRADO (se buscó en ${r.joinToString()})" }
        _estado.update { it.copy(responde = encontrada != null, mensaje = aviso) }
    }

    //una búsqueda a la vez: cambiar el interruptor cancela la anterior
    private fun lanzar(bloque: suspend () -> Unit) {
        tarea?.cancel()
        _estado.update { it.copy(buscando = true, responde = null, mensaje = null) }
        tarea = viewModelScope.launch {
            try {
                bloque()
            } finally {
                _estado.update { it.copy(buscando = false) }
            }
        }
    }

    companion object {
        const val NO_ENCONTRADO = "No se encontró el servidor en esta red. Revisa que el computador esté conectado " +
            "a la red del celular y que el backend esté encendido. Si es la primera vez en este computador, ejecuta " +
            "demo\\preparar-red.ps1 del backend (abre el firewall)"
        const val SIN_LOCAL = "El backend local no responde. Enciéndelo en este computador (docker compose up -d)"

        //sin la barra final, que no aporta al leerla
        fun mostrar(url: HttpUrl): String = url.toString().removeSuffix("/")

        val Factory: ViewModelProvider.Factory = viewModelFactory {
            initializer {
                val app = this[ViewModelProvider.AndroidViewModelFactory.APPLICATION_KEY] as TriskeleduApp
                ServidorViewModel(app.container.direccionServidor)
            }
        }
    }
}
