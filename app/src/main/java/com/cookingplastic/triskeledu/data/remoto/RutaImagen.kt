package com.cookingplastic.triskeledu.data.remoto

import okhttp3.HttpUrl

//ADM-03: dónde vive la imagen de un punto, según su imagenUri.
// - del servidor: "/api/puntos/imagenes/<id>.webp". Se guarda sin la dirección del servidor, porque esa cambia
//   (emulador, Wi-Fi del celular, Tailscale); la app la completa con la dirección que esté usando al mostrarla
// - del teléfono: "content://…" o "file://…", recién elegida en la galería o sacada con la cámara. Solo existe en
//   ese teléfono: PuntosConBackend la sube antes de guardar el punto
// - lo demás (la imagen de prueba incluida en la app, una URL https) se usa tal cual
object RutaImagen {

    const val PREFIJO = "/api/puntos/imagenes/"

    fun esDelServidor(uri: String?): Boolean = uri?.startsWith(PREFIJO) == true

    fun esDelTelefono(uri: String?): Boolean =
        uri != null && (uri.startsWith("content://") || uri.startsWith("file://"))

    //"/api/puntos/imagenes/a.webp" + http://100.68.77.64:8090/ -> http://100.68.77.64:8090/api/puntos/imagenes/a.webp
    fun completa(ruta: String, servidor: HttpUrl): String = servidor.resolve(ruta)?.toString() ?: ruta
}

//Convierte la imagen elegida en el teléfono a WebP liviano para subirla. Interfaz: las pruebas usan una versión falsa
fun interface PreparadorImagen {
    suspend fun webp(uri: String): ByteArray
}
