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
//al apagarlo, la app busca sola el gateway en la red del celular. En modo automático, si la dirección guardada ya no
//responde al abrir el Login (otra red, otra IP), se vuelve a buscar
class ServidorViewModel(
    private val direccion: DireccionServidor,
    //se pueden reemplazar en las pruebas; en la app preguntan al gateway
    private val probar: suspend (HttpUrl) -> Boolean = { DireccionServidor.responde(it) },
    private val detectar: suspend () -> HttpUrl? = { DetectorServidor().buscar() }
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

    //prueba a la vez las direcciones locales y usa la primera de la lista que responda
    private fun activarLocal() = lanzar { elegirLocal() }

    //al abrir en Local: si la dirección guardada (o la de fábrica) no responde, se prueban las demás locales sin
    //tocar el interruptor. Así un teléfono por USB con adb reverse llega solo a localhost
    private fun revisarLocal() = lanzar {
        if (probar(direccion.actual.value)) {
            _estado.update { it.copy(responde = true, mensaje = null) }
        } else {
            elegirLocal()
        }
    }

    private suspend fun elegirLocal() {
        val candidatas = DireccionServidor.candidatosLocales(direccion.deFabrica)
        val respuestas = coroutineScope { candidatas.map { async { probar(it) } }.awaitAll() }
        val elegida = candidatas.zip(respuestas).firstOrNull { it.second }?.first
        //sin respuesta queda la de fábrica: el backend puede estar encendiéndose
        direccion.usarLocal(elegida ?: direccion.deFabrica)
        _estado.update { it.copy(responde = elegida != null, mensaje = if (elegida == null) SIN_LOCAL else null) }
    }

    private fun buscar() = lanzar {
        val encontrada = detectar()
        if (encontrada != null) direccion.usarDetectada(encontrada)
        _estado.update { it.copy(responde = encontrada != null, mensaje = if (encontrada == null) NO_ENCONTRADO else null) }
    }

    //la última encontrada se usa mientras responda; si no, se busca de nuevo sin preguntar
    private fun revisarAutomatico() = lanzar {
        if (probar(direccion.actual.value)) {
            _estado.update { it.copy(responde = true, mensaje = null) }
        } else {
            val encontrada = detectar()
            if (encontrada != null) direccion.usarDetectada(encontrada)
            _estado.update { it.copy(responde = encontrada != null, mensaje = if (encontrada == null) NO_ENCONTRADO else null) }
        }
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
            "a la red del celular, que el backend esté encendido y que el firewall deje pasar el puerto 8090"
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
