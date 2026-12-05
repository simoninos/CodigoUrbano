package com.cookingplastic.triskeledu.data.remoto

import com.cookingplastic.triskeledu.data.local.DatosPrueba
import okhttp3.HttpUrl.Companion.toHttpUrl
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

//ADM-03: qué imagenUri se sube, cuál viene del servidor y cómo se completa con la dirección en uso
class RutaImagenTest {

    private val ruta = "/api/puntos/imagenes/da3f85ab-b25d-422b-b2c7-87be76300ac2.webp"

    @Test
    fun laRutaDelServidor_seCompletaConLaDireccionQueUseLaApp() {
        assertEquals(
            "http://100.68.77.64:8090/api/puntos/imagenes/da3f85ab-b25d-422b-b2c7-87be76300ac2.webp",
            RutaImagen.completa(ruta, "http://100.68.77.64:8090/".toHttpUrl())
        )
        assertEquals(
            "http://10.0.2.2:8090/api/puntos/imagenes/da3f85ab-b25d-422b-b2c7-87be76300ac2.webp",
            RutaImagen.completa(ruta, "http://10.0.2.2:8090".toHttpUrl())
        )
    }

    @Test
    fun soloLasImagenesDelTelefono_seSuben() {
        assertTrue(RutaImagen.esDelTelefono("content://media/external/images/media/31"))
        assertTrue(RutaImagen.esDelTelefono("file:///data/user/0/com.cookingplastic.triskeledu/cache/foto.jpg"))
        assertFalse(RutaImagen.esDelTelefono(ruta))
        assertFalse(RutaImagen.esDelTelefono(DatosPrueba.IMAGEN_PRUEBA))
        assertFalse(RutaImagen.esDelTelefono("https://upload.wikimedia.org/foto.jpg"))
    }

    @Test
    fun soloLaRutaDelServidor_seCompleta() {
        assertTrue(RutaImagen.esDelServidor(ruta))
        assertFalse(RutaImagen.esDelServidor(DatosPrueba.IMAGEN_PRUEBA))
        assertFalse(RutaImagen.esDelServidor("content://media/external/images/media/31"))
        assertFalse(RutaImagen.esDelServidor(null))
    }
}
