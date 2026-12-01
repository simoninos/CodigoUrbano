package com.cookingplastic.triskeledu.ui.screens.login

//P01, "Servidor": la dirección del API Gateway que usa la app (BKD-01). Nadie la escribe: Local o automática
data class ServidorUiState(
    //la que se usa ahora, para mostrarla bajo "Acceso rápido"
    val actual: String = "",
    val deFabrica: String = "",
    //true = el backend está en este computador (emulador o adb reverse); false = se busca en la red
    val modoLocal: Boolean = true,
    val dialogoAbierto: Boolean = false,
    //buscando el gateway en la red, o probando las direcciones locales
    val buscando: Boolean = false,
    //null = sin resultado todavía; true = el gateway respondió; false = no se encontró o no responde
    val responde: Boolean? = null,
    val mensaje: String? = null
)
