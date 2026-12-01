package com.cookingplastic.triskeledu.ui.screens.login

import com.cookingplastic.triskeledu.data.model.RolUsuario
import com.cookingplastic.triskeledu.ui.shared.SesionUiState
import com.cookingplastic.triskeledu.ui.shared.UsuarioDemo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

//RN-18: los botones de P01 y P02b solo se ven atenuados; aquí se revisa cuándo. ACC-08: etiquetas del acceso rápido
class EstadosAccesoTest {

    @Test
    fun sesion_puedeIniciar_soloConCorreoYClaveSinErrores() {
        assertFalse(SesionUiState().puedeIniciar)
        assertTrue(SesionUiState(correo = "camila.explora@ejemplo.cl", clave = "Demo1234").puedeIniciar)
        assertFalse(SesionUiState(correo = "camila", clave = "Demo1234", errorCorreo = "Correo no válido").puedeIniciar)
        assertFalse(SesionUiState(correo = "camila.explora@ejemplo.cl", clave = "Demo1234", cargando = true).puedeIniciar)
    }

    @Test
    fun accesoRapido_etiquetaSegunNivelORevision() {
        assertEquals("camila_explora · Nvl 3", UsuarioDemo("camila_explora", "c@e.cl", RolUsuario.CLIENTE, 3, false).etiqueta)
        assertEquals("pendiente_demo · En revisión", UsuarioDemo("pendiente_demo", "p@e.cl", RolUsuario.CLIENTE, null, true).etiqueta)
        //el administrador no tiene nivel
        assertEquals("admin", UsuarioDemo("admin", "a@e.cl", RolUsuario.ADMINISTRADOR, null, false).etiqueta)
    }

    @Test
    fun recuperar_puedeEnviarCodigo_conCorreoSinErrorYSinCargar() {
        assertFalse(RecuperarUiState().puedeEnviarCodigo)
        assertTrue(RecuperarUiState(correo = "tomas.ruta@ejemplo.cl").puedeEnviarCodigo)
        assertFalse(RecuperarUiState(correo = "tomas", errorCorreo = "Correo no válido").puedeEnviarCodigo)
        assertFalse(RecuperarUiState(correo = "tomas.ruta@ejemplo.cl", cargando = true).puedeEnviarCodigo)
    }

    @Test
    fun recuperar_puedeCambiarClave_conCodigoDe6YClavesSinErrores() {
        val completo = RecuperarUiState(codigo = "123456", claveNueva = "Nueva1234", repetirClave = "Nueva1234")
        assertTrue(completo.puedeCambiarClave)
        assertFalse(completo.copy(codigo = "12345").puedeCambiarClave)
        assertFalse(completo.copy(repetirClave = "").puedeCambiarClave)
        assertFalse(completo.copy(errorRepetirClave = "No coinciden").puedeCambiarClave)
        assertFalse(completo.copy(cargando = true).puedeCambiarClave)
    }
}
