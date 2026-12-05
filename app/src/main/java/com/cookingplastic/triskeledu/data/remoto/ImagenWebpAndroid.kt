package com.cookingplastic.triskeledu.data.remoto

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max
import kotlin.math.roundToInt

//ADM-03: la foto del administrador se achica (lado mayor de 1600 px como máximo) y se guarda como WebP con
//calidad 80 antes de subirla. Una foto de cámara de varios MB queda en unos cientos de KB: sube rápido aunque
//sea por datos móviles o Tailscale, y los clientes la descargan rápido
class ImagenWebpAndroid(private val context: Context) : PreparadorImagen {

    override suspend fun webp(uri: String): ByteArray = withContext(Dispatchers.IO) {
        val bitmap = try {
            decodificar(Uri.parse(uri))
        } catch (e: Exception) {
            throw IOException("No se pudo leer la imagen elegida", e)
        }
        val salida = ByteArrayOutputStream()
        val formato = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) Bitmap.CompressFormat.WEBP_LOSSY
        else @Suppress("DEPRECATION") Bitmap.CompressFormat.WEBP
        bitmap.compress(formato, CALIDAD, salida)
        bitmap.recycle()
        salida.toByteArray()
    }

    private fun decodificar(uri: Uri): Bitmap {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            //ImageDecoder respeta la orientación de la foto (EXIF): no queda de lado
            val fuente = ImageDecoder.createSource(context.contentResolver, uri)
            return ImageDecoder.decodeBitmap(fuente) { decodificador, info, _ ->
                val escala = escala(info.size.width, info.size.height)
                if (escala < 1f) {
                    decodificador.setTargetSize((info.size.width * escala).roundToInt(), (info.size.height * escala).roundToInt())
                }
                //en memoria normal: compress() no puede leer un bitmap de hardware
                decodificador.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
        }
        //Android 8 y 8.1: primero se mide y después se lee reducida
        val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, medidas) }
        var muestra = 1
        while (max(medidas.outWidth, medidas.outHeight) / (muestra * 2) >= LADO_MAXIMO) muestra *= 2
        val opciones = BitmapFactory.Options().apply { inSampleSize = muestra }
        val leida = context.contentResolver.openInputStream(uri).use { BitmapFactory.decodeStream(it, null, opciones) }
            ?: throw IOException("El archivo no es una imagen")
        val escala = escala(leida.width, leida.height)
        if (escala >= 1f) return leida
        return Bitmap.createScaledBitmap(leida, (leida.width * escala).roundToInt(), (leida.height * escala).roundToInt(), true)
            .also { if (it != leida) leida.recycle() }
    }

    private fun escala(ancho: Int, alto: Int): Float = minOf(1f, LADO_MAXIMO.toFloat() / max(ancho, alto))

    companion object {
        const val LADO_MAXIMO = 1600
        const val CALIDAD = 80
    }
}
