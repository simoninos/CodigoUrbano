package com.cookingplastic.triskeledu.ui.screens.login

sealed interface ServidorUiEvent {
    data object OnAbrir : ServidorUiEvent
    data object OnCerrar : ServidorUiEvent
    //el interruptor "Local": encendido usa este computador; apagado busca el servidor en la red
    data class OnLocalChange(val activo: Boolean) : ServidorUiEvent
    //vuelve a buscar en la red (modo automático)
    data object OnBuscar : ServidorUiEvent
}
