package cl.duoc.veterinariaapp.persistencia

import androidx.test.ext.junit.runners.AndroidJUnit4
import cl.duoc.veterinariaapp.abrirRepositorio
import cl.duoc.veterinariaapp.datos.EstadoPedido
import cl.duoc.veterinariaapp.datos.TransicionPedidoNoPermitida
import cl.duoc.veterinariaapp.eliminarBase
import cl.duoc.veterinariaapp.estadoComercial
import cl.duoc.veterinariaapp.nombreBaseDePrueba
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.fail
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Fase 5: transiciones de estado de pedidos sobre Room (G27 a G29). Base aislada en disco con datos
 * ficticios; cada comprobación de persistencia reabre la base.
 */
@RunWith(AndroidJUnit4::class)
class EstadoPedidoRoomTest {
    private val nombre = nombreBaseDePrueba()

    @After fun eliminar() = eliminarBase(nombre)

    private fun <T> conRepositorio(bloque: (RepositorioClinicaPersistente) -> T): T {
        val (base, repositorio) = abrirRepositorio(nombre)
        return try {
            bloque(repositorio)
        } finally {
            base.close()
        }
    }

    /** Registra un cliente y confirma PED-001 con 3 unidades del primer producto y 1 del segundo. */
    private fun sembrar(): Map<String, Long> = conRepositorio { repo ->
        check(repo.registrarCliente("Cliente Ficticio Fase5", null, "fase5@example.cl", null))
        val productos = repo.catalogo().productos
        repo.agregarAlCarrito(productos[0], 3)
        repo.agregarAlCarrito(productos[1], 1)
        repo.confirmarPedido(repo.clientesRegistrados().single())
        repo.catalogo().existencias.mapKeys { it.key.nombre }
    }

    /** G27: el avance se persiste en cada paso y conserva los importes históricos. */
    @Test fun elAvanceSePersisteYConservaLosImportes() {
        sembrar()
        val importes = conRepositorio { checkNotNull(it.pedido("PED-001")).importes }
        for (nuevo in listOf(EstadoPedido.EN_PREPARACION, EstadoPedido.LISTO_PARA_RETIRO, EstadoPedido.ENTREGADO)) {
            conRepositorio { assertEquals(nuevo, it.cambiarEstadoPedido("PED-001", nuevo).pedido.estado) }
            conRepositorio { repo ->
                val pedido = checkNotNull(repo.pedido("PED-001"))
                assertEquals(nuevo, pedido.estado)
                assertEquals(importes, pedido.importes)
                assertEquals(nuevo, repo.pedidosConfirmados().single().estado)
            }
        }
    }

    /** G28: los estados terminales y las transiciones no permitidas no modifican la base ni la revisión. */
    @Test fun lasTransicionesRechazadasNoModificanDatos() {
        sembrar()
        conRepositorio { repo ->
            rechazada(repo, EstadoPedido.LISTO_PARA_RETIRO)
            for (nuevo in listOf(EstadoPedido.EN_PREPARACION, EstadoPedido.LISTO_PARA_RETIRO, EstadoPedido.ENTREGADO)) {
                repo.cambiarEstadoPedido("PED-001", nuevo)
            }
            for (nuevo in EstadoPedido.entries) rechazada(repo, nuevo)
        }
        conRepositorio { assertEquals(EstadoPedido.ENTREGADO, it.pedido("PED-001")?.estado) }
    }

    /** G29: la cancelación repone las existencias en la misma transacción y una sola vez. */
    @Test fun laCancelacionReponeExistenciasUnaSolaVez() {
        val tras = sembrar()
        conRepositorio { repo ->
            repo.cambiarEstadoPedido("PED-001", EstadoPedido.EN_PREPARACION)
            repo.cambiarEstadoPedido("PED-001", EstadoPedido.CANCELADO)
        }
        val repuestas = conRepositorio { it.catalogo().existencias.mapKeys { e -> e.key.nombre } }
        val nombres = tras.keys.toList()
        assertEquals(tras.getValue(nombres[0]) + 3, repuestas.getValue(nombres[0]))
        assertEquals(tras.getValue(nombres[1]) + 1, repuestas.getValue(nombres[1]))
        assertEquals(tras.filterKeys { it !in nombres.take(2) }, repuestas.filterKeys { it !in nombres.take(2) })
        conRepositorio { repo ->
            rechazada(repo, EstadoPedido.CANCELADO)
            assertEquals("Sin devoluciones duplicadas", repuestas, repo.catalogo().existencias.mapKeys { it.key.nombre })
            assertEquals(EstadoPedido.CANCELADO, repo.pedido("PED-001")?.estado)
        }
    }

    private fun rechazada(repo: RepositorioClinicaPersistente, nuevo: EstadoPedido) {
        val antes = repo.estadoComercial()
        val estado = repo.pedido("PED-001")?.estado
        val revision = repo.revision.value
        try {
            repo.cambiarEstadoPedido("PED-001", nuevo)
            fail("Debe rechazarse $estado -> $nuevo")
        } catch (_: TransicionPedidoNoPermitida) {
        }
        assertEquals(antes, repo.estadoComercial())
        assertEquals(estado, repo.pedido("PED-001")?.estado)
        assertEquals(revision, repo.revision.value)
    }
}
