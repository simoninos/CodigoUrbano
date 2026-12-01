package com.cookingplastic.triskeledu.data.local

import androidx.sqlite.db.SupportSQLiteDatabase
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

//La carga inicial corre al instalar la app. Si un INSERT olvida una columna obligatoria, la app se cierra al abrirla
//por primera vez (pasó con escaneoSimulado en Room v4). Aquí se revisa cada INSERT sin un teléfono
class CargaInicialTest {

    private val llamadas = mutableListOf<Pair<String, Array<out Any?>>>()

    private fun cargar(): List<Pair<String, Array<out Any?>>> {
        val db = mockk<SupportSQLiteDatabase>(relaxed = true)
        every { db.execSQL(any(), any()) } answers { llamadas += firstArg<String>() to secondArg<Array<out Any?>>() }
        CargaInicial.onCreate(db)
        return llamadas
    }

    private fun columnas(sql: String) = sql.substringAfter("(").substringBefore(")").split(",").map { it.trim() }

    @Test
    fun cadaInsert_tieneTantosValoresComoColumnas() {
        val inserts = cargar()

        assertTrue(inserts.isNotEmpty())
        inserts.forEach { (sql, valores) ->
            assertEquals(sql, columnas(sql).size, sql.count { it == '?' })
            assertEquals(sql, columnas(sql).size, valores.size)
        }
    }

    @Test
    fun progreso_incluyeLasColumnasDeRoomV4() {
        val progreso = cargar().filter { it.first.startsWith("INSERT INTO progreso_puntos") }

        assertEquals(DatosPrueba.progreso.size, progreso.size)
        val cols = columnas(progreso.first().first)
        assertTrue("escaneoSimulado" in cols)
        assertTrue("escaneoPrecision" in cols)
        assertTrue("codigoQrLeido" in cols)
        //escaneoSimulado es NOT NULL: nunca va null
        progreso.forEach { (sql, valores) -> assertTrue(valores[columnas(sql).indexOf("escaneoSimulado")] != null) }
    }

    @Test
    fun cargaLasSeisTablasEnOrden() {
        val tablas = cargar().map { it.first.substringAfter("INSERT INTO ").substringBefore(" ") }.distinct()

        assertEquals(listOf("usuarios", "preferencias", "capsulas", "puntos_interes", "progreso_puntos", "comentarios"), tablas)
    }
}
