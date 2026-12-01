package com.cookingplastic.triskeledu.data.notificaciones

import com.cookingplastic.triskeledu.data.model.Notificacion
import com.cookingplastic.triskeledu.data.model.Preferencias
import com.cookingplastic.triskeledu.data.model.TipoNotificacion
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

//RN-24: interruptores de Configuración y un aviso de "Lugar cercano" por punto al día
class ReglaAvisosTest {

    @Test
    fun permitido_respetaCadaInterruptor_yLogroYSistemaSiempre() {
        val todoApagado = Preferencias(
            usuarioId = "U1", notifLugaresCercanos = false, notifNuevasCapsulas = false,
            notifSolicitudes = false, notifPuntosListos = false
        )

        assertFalse(ReglaAvisos.permitido(TipoNotificacion.SOLICITUD, todoApagado))
        assertTrue(ReglaAvisos.permitido(TipoNotificacion.SOLICITUD, todoApagado.copy(notifSolicitudes = true)))
        assertFalse(ReglaAvisos.permitido(TipoNotificacion.PUNTO_LISTO, todoApagado))
        assertTrue(ReglaAvisos.permitido(TipoNotificacion.LOGRO, todoApagado))
        assertTrue(ReglaAvisos.permitido(TipoNotificacion.SISTEMA, todoApagado))
    }

    @Test
    fun yaAvisadoHoy_conLaZonaDelTelefono() {
        val ahora = System.currentTimeMillis()
        val aviso = Notificacion(usuarioId = "U1", tipo = TipoNotificacion.LUGAR_CERCANO, titulo = "t", texto = "x",
            puntoId = "P1", creadaEn = ahora)

        assertTrue(ReglaAvisos.yaAvisadoHoy(listOf(aviso), "P1", ahora))
        assertFalse(ReglaAvisos.yaAvisadoHoy(listOf(aviso), "P2", ahora))
        //dos días después ya se puede avisar de nuevo
        assertFalse(ReglaAvisos.yaAvisadoHoy(listOf(aviso), "P1", ahora + 2 * 86_400_000L))
    }
}
