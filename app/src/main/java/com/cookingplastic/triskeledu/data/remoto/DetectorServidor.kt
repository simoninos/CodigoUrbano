package com.cookingplastic.triskeledu.data.remoto

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.asFlow
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.flatMapMerge
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.Inet4Address
import java.net.NetworkInterface
import java.util.concurrent.TimeUnit

//BKD-01: modo automático del "Servidor". Nadie escribe la IP: la app mira sus propias IPv4 de la red local (la del
//punto de acceso del celular, el Wi-Fi o la del emulador) y pregunta a cada vecino de esa red si es el gateway de
//Código Urbano. El gateway contesta en /api/descubrimiento con su nombre y los servicios que Eureka tiene arriba.
//Las tres piezas son parámetros para probarlo sin red ni Android
class DetectorServidor(
    private val ipsLocales: () -> List<String> = ::ipv4Locales,
    private val esServidor: suspend (HttpUrl) -> Boolean = { esGatewayCodigoUrbano(it) },
    private val puertos: List<Int> = DireccionServidor.PUERTOS_GATEWAY,
    private val simultaneas: Int = 64
) {

    //null si no hay gateway en ninguna de las redes del teléfono
    suspend fun buscar(): HttpUrl? = withContext(Dispatchers.IO) {
        primeroQueResponda(candidatos(ipsLocales(), puertos))
    }

    //pregunta a varios a la vez y se queda con el primero que conteste; al encontrarlo se dejan de lanzar preguntas
    @OptIn(FlowPreview::class)
    suspend fun primeroQueResponda(urls: List<HttpUrl>): HttpUrl? =
        urls.asFlow()
            .flatMapMerge(simultaneas) { url -> flow { if (esServidor(url)) emit(url) } }
            .firstOrNull()

    companion object {
        const val RUTA_DESCUBRIMIENTO = "api/descubrimiento"
        //lo que devuelve el gateway en "servicio": así no se confunde con otro equipo que tenga el 8090 abierto
        const val NOMBRE_GATEWAY = "codigourbano-gateway"

        //Por cada IPv4 a.b.c.d del teléfono, sus vecinos a.b.c.1 a a.b.c.254 (menos la propia) en cada puerto.
        //Una red /24 es la del punto de acceso de Android y la de casi todos los Wi-Fi
        fun candidatos(ips: List<String>, puertos: List<Int>): List<HttpUrl> {
            val propias = ips.toSet()
            return ips.mapNotNull { ip -> ip.split('.').takeIf { it.size == 4 }?.take(3)?.joinToString(".") }
                .distinct()
                .flatMap { red -> (1..254).map { "$red.$it" } }
                .filterNot { it in propias }
                .flatMap { anfitrion -> puertos.mapNotNull { "http://$anfitrion:$it/".toHttpUrlOrNull() } }
        }

        //IPv4 privadas de las interfaces encendidas (wlan, punto de acceso, la del emulador); sin la de loopback
        fun ipv4Locales(): List<String> = runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                .filter { runCatching { it.isUp && !it.isLoopback }.getOrDefault(false) }
                .flatMap { it.inetAddresses.toList() }
                .filterIsInstance<Inet4Address>()
                .filter { it.isSiteLocalAddress }
                .mapNotNull { it.hostAddress }
        }.getOrDefault(emptyList())

        //true solo si en esa dirección contesta el gateway de Código Urbano
        suspend fun esGatewayCodigoUrbano(url: HttpUrl, cliente: OkHttpClient = clienteDescubrimiento): Boolean =
            withContext(Dispatchers.IO) {
                runCatching {
                    val pedido = Request.Builder().url(url.resolve(RUTA_DESCUBRIMIENTO)!!).build()
                    cliente.newCall(pedido).execute().use { it.isSuccessful && it.body?.string()?.contains(NOMBRE_GATEWAY) == true }
                }.getOrDefault(false)
            }

        //tiempos cortos: en una red local quien no contesta en medio segundo no es el gateway
        private val clienteDescubrimiento by lazy {
            OkHttpClient.Builder().connectTimeout(500, TimeUnit.MILLISECONDS).readTimeout(1500, TimeUnit.MILLISECONDS).build()
        }
    }
}
