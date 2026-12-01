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
    //pocas a la vez: muchas conexiones juntas saturan el Wi-Fi y el gateway no alcanza a contestar
    private val simultaneas: Int = 24,
    //en el teléfono queda en logcat (filtro: DetectorServidor), para saber qué se revisó si no lo encuentra
    private val registrar: (String) -> Unit = { println("DetectorServidor: $it") }
) {

    //Primero la última dirección que funcionó (si no es local); después cada vecino de la red.
    //null si no hay gateway en ninguna de las redes del teléfono
    suspend fun buscar(preferida: HttpUrl? = null): HttpUrl? = withContext(Dispatchers.IO) {
        val ips = ipsLocales()
        registrar("IP del teléfono: $ips")
        if (preferida != null && !esLocal(preferida) && esServidor(preferida)) {
            registrar("responde la última dirección: $preferida")
            return@withContext preferida
        }
        val urls = candidatos(ips, puertos)
        registrar("revisando ${urls.size} direcciones en ${redes(ips)}")
        primeroQueResponda(urls).also { registrar(if (it == null) "no se encontró el gateway" else "gateway encontrado: $it") }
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

        //Por cada IPv4 a.b.c.d del teléfono, sus vecinos a.b.c.1 a a.b.c.254 (menos la propia). Primero todos en el
        //primer puerto (8090, el del gateway) y después en el siguiente. Una red /24 es la del punto de acceso de
        //Android y la de casi todos los Wi-Fi
        fun candidatos(ips: List<String>, puertos: List<Int>): List<HttpUrl> {
            val propias = ips.toSet()
            val anfitriones = prefijos(ips)
                .flatMap { red -> (1..254).map { "$red.$it" } }
                .filterNot { it in propias }
            return puertos.flatMap { puerto -> anfitriones.mapNotNull { "http://$it:$puerto/".toHttpUrlOrNull() } }
        }

        //"10.84.210.55" -> "10.84.210"
        private fun prefijos(ips: List<String>) =
            ips.mapNotNull { ip -> ip.split('.').takeIf { it.size == 4 }?.take(3)?.joinToString(".") }.distinct()

        //las redes revisadas, para el aviso: ["10.84.210.x"]
        fun redes(ips: List<String>): List<String> = prefijos(ips).map { "$it.x" }

        //rmnet y ccmni son los datos móviles (Qualcomm y MediaTek); v4-/clat, el túnel IPv4 de la red móvil;
        //tun e ipsec, las VPN. wlan, ap, swlan (punto de acceso), eth y rndis/usb (compartir por USB) sí se revisan
        private val INTERFACES_MOVILES = listOf("rmnet", "ccmni", "pdp", "v4-", "clat", "dummy", "tun", "ipsec", "seth", "rev_rmnet")

        fun esInterfazDeRedLocal(nombre: String?): Boolean =
            nombre != null && INTERFACES_MOVILES.none { nombre.lowercase().startsWith(it) }

        //direcciones que solo sirven en modo Local: no se buscan ni se conservan en modo automático
        fun esLocal(url: HttpUrl): Boolean = url.host == "localhost" || url.host == "127.0.0.1" || url.host == "10.0.2.2"

        //IPv4 privadas de las interfaces encendidas (wlan, punto de acceso, la del emulador); sin la de loopback ni las
        //de datos móviles, que también usan direcciones 10.x y solo alargaban la búsqueda
        fun ipv4Locales(): List<String> = runCatching {
            NetworkInterface.getNetworkInterfaces()?.toList().orEmpty()
                .filter { runCatching { it.isUp && !it.isLoopback && esInterfazDeRedLocal(it.name) }.getOrDefault(false) }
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

        //el Wi-Fi puede tardar en encontrar al computador la primera vez: se le da 1,5 s para conectar
        private val clienteDescubrimiento by lazy {
            OkHttpClient.Builder().connectTimeout(1500, TimeUnit.MILLISECONDS).readTimeout(2500, TimeUnit.MILLISECONDS).build()
        }
    }
}
