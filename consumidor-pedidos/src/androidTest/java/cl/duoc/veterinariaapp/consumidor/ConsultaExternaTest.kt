package cl.duoc.veterinariaapp.consumidor

import android.content.ContentValues
import android.content.pm.PackageManager
import android.database.Cursor
import android.net.Uri
import android.os.Process
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeFalse
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Consulta del Content Provider de VeterinariaApp desde otra aplicación (Fase 6, E01 a E04).
 *
 * Se ejecuta en el proceso de la variante consumidora, con su UID y sus permisos. El contrato se copia
 * del contrato público de VeterinariaApp. Los argumentos `pedido` y `estado` indican un pedido que el
 * procedimiento de la fase dejó persistido en VeterinariaApp y su estado vigente.
 */
@RunWith(AndroidJUnit4::class)
class ConsultaExternaTest {
    private val contexto = InstrumentationRegistry.getInstrumentation().targetContext
    private val resolver = contexto.contentResolver
    private val argumentos = InstrumentationRegistry.getArguments()
    private val pedidos = Uri.parse("content://cl.duoc.veterinariaapp.pedidos/pedidos")
    private val columnas = listOf("id_pedido", "estado", "total_clp", "fecha")
    private val permiso = "cl.duoc.veterinariaapp.permission.LEER_PEDIDOS"

    private fun filas(cursor: Cursor?): List<List<String>> = checkNotNull(cursor) { "El proveedor no respondió." }.use { c ->
        assertEquals(columnas, c.columnNames.toList())
        buildList { while (c.moveToNext()) add((0 until c.columnCount).map { c.getString(it) }) }
    }

    /** Identidad de la consumidora: paquete y UID distintos de VeterinariaApp. */
    private fun identidad(): String {
        val propio = contexto.packageManager.getApplicationInfo("cl.duoc.veterinariaapp", 0).uid
        assertNotEquals("Identidad distinta de VeterinariaApp", propio, Process.myUid())
        return "paquete=${contexto.packageName} uid=${Process.myUid()} uidVeterinariaApp=$propio"
    }

    /** E01 y E02: una aplicación autorizada consulta el listado y un pedido, con su estado vigente. */
    @Test fun unaAplicacionAutorizadaConsultaLosPedidos() {
        assumeTrue(BuildConfig.AUTORIZADO)
        Log.i(ETIQUETA, identidad())
        assertEquals(PackageManager.PERMISSION_GRANTED, contexto.checkSelfPermission(permiso))
        val pedido = requireNotNull(argumentos.getString("pedido")) { "Falta el argumento pedido." }
        val listado = filas(resolver.query(pedidos, null, null, null, null))
        Log.i(ETIQUETA, "listado=$listado")
        assertTrue("El listado contiene $pedido", listado.any { it[0] == pedido })
        val individual = filas(resolver.query(pedidos.buildUpon().appendPath(pedido).build(), null, null, null, null))
        Log.i(ETIQUETA, "individual=$individual")
        assertEquals(listado.filter { it[0] == pedido }, individual)
        argumentos.getString("estado")?.let { assertEquals(it, individual.single()[1]) }
        assertEquals(emptyList<List<String>>(), filas(resolver.query(pedidos.buildUpon().appendPath("PED-999").build(), null, null, null, null)))
    }

    /** E03: la autorización de lectura no permite escribir ni ampliar la consulta. */
    @Test fun laLecturaNoAutorizaEscrituraNiColumnasPrivadas() {
        assumeTrue(BuildConfig.AUTORIZADO)
        val valores = ContentValues().apply { put("estado", "ENTREGADO") }
        assertThrows(SecurityException::class.java) { resolver.insert(pedidos, valores) }
        assertThrows(SecurityException::class.java) { resolver.update(pedidos, valores, null, null) }
        assertThrows(SecurityException::class.java) { resolver.delete(pedidos, null, null) }
        assertThrows(IllegalArgumentException::class.java) { resolver.query(pedidos, arrayOf("correo"), null, null, null)?.close() }
        assertThrows(IllegalArgumentException::class.java) {
            resolver.query(pedidos.buildUpon().path("clientes").build(), null, null, null, null)?.close()
        }
        assertThrows(IllegalArgumentException::class.java) { resolver.query(pedidos, null, "1=1", null, null)?.close() }
    }

    /** E04: una aplicación sin el permiso recibe una denegación al leer y al escribir. */
    @Test fun unaAplicacionSinPermisoRecibeUnaDenegacion() {
        assumeFalse(BuildConfig.AUTORIZADO)
        Log.i(ETIQUETA, identidad())
        assertEquals(PackageManager.PERMISSION_DENIED, contexto.checkSelfPermission(permiso))
        val lectura = assertThrows(SecurityException::class.java) { resolver.query(pedidos, null, null, null, null)?.close() }
        Log.i(ETIQUETA, "denegacion=${lectura.message}")
        assertThrows(SecurityException::class.java) {
            resolver.query(pedidos.buildUpon().appendPath("PED-001").build(), null, null, null, null)?.close()
        }
        assertThrows(SecurityException::class.java) { resolver.delete(pedidos, null, null) }
    }

    private companion object {
        const val ETIQUETA = "ConsultaExterna"
    }
}
