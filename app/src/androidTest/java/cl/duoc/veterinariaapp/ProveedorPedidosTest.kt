package cl.duoc.veterinariaapp

import android.content.ContentValues
import android.database.Cursor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cl.duoc.veterinariaapp.datos.EstadoPedido
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TestRule
import org.junit.runner.RunWith

/**
 * Fase 6: integración de [ProveedorPedidos] con Room (C01 a C07), mediante `ContentResolver` dentro del
 * proceso de la aplicación y con el grafo persistente aislado. La autorización entre aplicaciones se
 * comprueba desde las aplicaciones consumidoras del módulo `:consumidor-pedidos`.
 */
@RunWith(AndroidJUnit4::class)
class ProveedorPedidosTest {
    private val grafo = GrafoConRepositorio()

    @get:Rule val regla: TestRule = grafo

    private val resolver = contextoAplicacion.contentResolver

    private fun filas(cursor: Cursor?): List<List<String>> = checkNotNull(cursor).use { c ->
        buildList { while (c.moveToNext()) add((0 until c.columnCount).map { c.getString(it) }) }
    }

    /** C01: el listado devuelve los pedidos persistidos con las columnas del contrato. */
    @Test fun elListadoDevuelveLosPedidosPersistidos() {
        grafo.sembrarPedidos()
        val pedidos = grafo.repositorio.pedidosConfirmados()
        resolver.query(ContratoPedidos.URI_PEDIDOS, null, null, null, null).use { cursor ->
            assertEquals(ContratoPedidos.COLUMNAS.toList(), checkNotNull(cursor).columnNames.toList())
        }
        assertEquals(
            pedidos.map { listOf(it.idPedido, "CONFIRMADO", it.importes.total.toString(), it.fecha.toString()) },
            filas(resolver.query(ContratoPedidos.URI_PEDIDOS, null, null, null, null))
        )
    }

    /** C02 y C03: consulta individual, proyección parcial e identificador inexistente. */
    @Test fun consultaIndividualYPedidoInexistente() {
        grafo.sembrarPedidos()
        val total = checkNotNull(grafo.repositorio.pedido("PED-002")).importes.total
        assertEquals(
            listOf(listOf("PED-002", total.toString())),
            filas(resolver.query(ContratoPedidos.uriPedido("PED-002"), arrayOf(ContratoPedidos.ID_PEDIDO, ContratoPedidos.TOTAL_CLP), null, null, null))
        )
        assertEquals(emptyList<List<String>>(), filas(resolver.query(ContratoPedidos.uriPedido("PED-999"), null, null, null, null)))
    }

    /** C04: un cambio de estado persistido se refleja en la consulta siguiente. */
    @Test fun reflejaElCambioDeEstadoPersistido() {
        grafo.sembrarPedidos()
        grafo.repositorio.cambiarEstadoPedido("PED-001", EstadoPedido.EN_PREPARACION)
        assertEquals(
            listOf(listOf("EN_PREPARACION")),
            filas(resolver.query(ContratoPedidos.uriPedido("PED-001"), arrayOf(ContratoPedidos.ESTADO), null, null, null))
        )
    }

    /** C05: URI, identificadores, columnas, filtros y ordenamientos no admitidos se rechazan. */
    @Test fun rechazaUriColumnasYClausulasNoAdmitidas() {
        grafo.sembrarPedidos()
        val base = ContratoPedidos.URI_PEDIDOS
        val rechazos = listOf(
            { resolver.query(base.buildUpon().path("clientes").build(), null, null, null, null) },
            { resolver.query(base.buildUpon().appendPath("PED-001").appendPath("lineas").build(), null, null, null, null) },
            { resolver.query(ContratoPedidos.uriPedido("PED-1"), null, null, null, null) },
            { resolver.query(ContratoPedidos.uriPedido("1 OR 1=1"), null, null, null, null) },
            { resolver.query(base, arrayOf("cliente_id"), null, null, null) },
            { resolver.query(base, arrayOf(ContratoPedidos.ID_PEDIDO, "correo"), null, null, null) },
            { resolver.query(base, null, "estado = ?", arrayOf("CONFIRMADO"), null) },
            { resolver.query(base, null, null, null, "total_clp DESC") }
        )
        for (consulta in rechazos) assertThrows(IllegalArgumentException::class.java) { consulta()?.close() }
        assertEquals(ContratoPedidos.TIPO_LISTADO, resolver.getType(base))
        assertEquals(ContratoPedidos.TIPO_PEDIDO, resolver.getType(ContratoPedidos.uriPedido("PED-001")))
        assertEquals(null, resolver.getType(base.buildUpon().path("clientes").build()))
    }

    /** C06: las operaciones de escritura se rechazan y no modifican datos. */
    @Test fun rechazaLasOperacionesDeEscritura() {
        grafo.sembrarPedidos()
        val antes = grafo.repositorio.estadoComercial()
        val valores = ContentValues().apply { put(ContratoPedidos.ESTADO, "ENTREGADO") }
        assertThrows(UnsupportedOperationException::class.java) { resolver.insert(ContratoPedidos.URI_PEDIDOS, valores) }
        assertThrows(UnsupportedOperationException::class.java) { resolver.update(ContratoPedidos.uriPedido("PED-001"), valores, null, null) }
        assertThrows(UnsupportedOperationException::class.java) { resolver.delete(ContratoPedidos.uriPedido("PED-001"), null, null) }
        assertEquals(antes, grafo.repositorio.estadoComercial())
    }

    /** C07: una consulta en el hilo principal del propio proceso se rechaza en lugar de bloquearlo. */
    @Test fun rechazaLaConsultaEnElHiloPrincipal() {
        var error: Throwable? = null
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            error = runCatching { resolver.query(ContratoPedidos.URI_PEDIDOS, null, null, null, null)?.close() }.exceptionOrNull()
        }
        assertEquals(IllegalStateException::class.java, error?.javaClass)
    }
}
