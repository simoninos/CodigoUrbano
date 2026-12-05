package com.cookingplastic.triskeledu

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.cookingplastic.triskeledu.data.externo.USER_AGENT_APP
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import okhttp3.OkHttpClient

//Aplplication es un objeto que se crea una vez y vive mientras esté la app abierta, es como un contenedor.
class TriskeleduApp : Application(), SingletonImageLoader.Factory {

    //Como se requiere el context, solo se prepara
    lateinit var container: AppContainer
        private set

    //trabajos que duran lo mismo que la app (no una pantalla); SupervisorJob: si uno falla, los demás siguen
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    //Y aquí arranca la app, da el contexto y arranca
    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        //SIM-03: al abrir la app (o al iniciar sesión) se sincroniza lo pendiente apenas haya red
        container.sincronizarAlEntrar(alcance)
    }

    //Coil descarga las imágenes (la miniatura de Wikipedia) con el User-Agent de la app: Wikimedia rechaza el genérico
    override fun newImageLoader(context: PlatformContext): ImageLoader {
        val cliente = OkHttpClient.Builder()
            .addInterceptor { cadena ->
                cadena.proceed(cadena.request().newBuilder().header("User-Agent", USER_AGENT_APP).build())
            }
            .build()
        return ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { cliente })) }
            .build()
    }
}
