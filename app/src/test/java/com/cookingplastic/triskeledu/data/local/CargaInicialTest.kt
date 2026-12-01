package com.cookingplastic.triskeledu.data.local

import androidx.sqlite.db.SupportSQLiteDatabase
import com.cookingplastic.triskeledu.data.model.Capsula
import com.cookingplastic.triskeledu.data.model.Comentario
import com.cookingplastic.triskeledu.data.model.ProgresoPunto
import com.cookingplastic.triskeledu.data.model.PuntoInteres
import com.cookingplastic.triskeledu.data.model.Usuario
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Modifier

//La carga inicial escribe el SQL a mano: si a una tabla se le agrega una columna y no se agrega aquí, la app se cae
//al abrirse por primera vez en un teléfono nuevo (pasó con escaneoSimulado, de la versión 4)
class CargaInicialTest {

    private val sentencias = mutableListOf<Pair<String, Array<out Any?>>>()

    private fun cargar() {
        val db = mockk<SupportSQLiteDatabase>(relaxed = true)
        every { db.execSQL(any(), any()) } answers { sentencias += firstArg<String>() to secondArg() }
        CargaInicial.onCreate(db)
    }

    private fun columnas(tabla: String): Set<String> = sentencias.first { it.first.startsWith("INSERT INTO $tabla ") }
        .first.substringAfter("(").substringBefore(")").split(",").map { it.trim() }.toSet()

    private fun campos(entidad: Class<*>, embebido: String? = null): Set<String> = entidad.declaredFields
        .filter { !Modifier.isStatic(it.modifiers) && !it.isSynthetic && it.name != embebido }
        .map { it.name }.toSet()

    @Test
    fun cadaTablaRecibeTodosLosCamposDeSuEntidad() {
        cargar()
        assertEquals(campos(Usuario::class.java), columnas("usuarios"))
        assertEquals(campos(Capsula::class.java), columnas("capsulas"))
        assertEquals(campos(Comentario::class.java), columnas("comentarios"))
        assertEquals(
            campos(PuntoInteres::class.java, "ubicacion") + setOf("latitud", "longitud", "altitud"),
            columnas("puntos_interes")
        )
        assertEquals(
            campos(ProgresoPunto::class.java, "escaneoUbicacion") +
                    setOf("escaneo_latitud", "escaneo_longitud", "escaneo_altitud"),
            columnas("progreso_puntos")
        )
    }

    @Test
    fun cadaInsertTieneTantosValoresComoColumnas() {
        cargar()
        assertTrue(sentencias.isNotEmpty())
        sentencias.forEach { (sql, valores) ->
            val tabla = sql.substringAfter("INSERT INTO ").substringBefore(" ")
            assertEquals(sql, columnas(tabla).size, sql.count { it == '?' })
            assertEquals(sql, columnas(tabla).size, valores.size)
        }
    }
}
