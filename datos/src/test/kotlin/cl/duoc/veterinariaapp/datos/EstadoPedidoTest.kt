package cl.duoc.veterinariaapp.datos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.fail
import org.junit.Test

/** Fase 5: estados de pedidos y transiciones (P01 a P05) sobre la implementación en memoria. */
class EstadoPedidoTest {
    private val alimento = Producto("Alimento ficticio", 8_000, CategoriaProducto.ALIMENTOS)
    private val juguete = Producto("Juguete ficticio", 3_000, CategoriaProducto.JUGUETES)

    private fun clinicaConPedido(): Pair<ClinicaVeterinaria, Pedido> {
        val clinica = ClinicaVeterinaria(mapOf(alimento to 20L, juguete to 5L))
        clinica.registrarCliente("Cliente Ficticio", null, "cliente@example.cl", null)
        clinica.agregarAlCarrito(alimento, 4)
        clinica.agregarAlCarrito(juguete, 1)
        return clinica to clinica.confirmarPedido(clinica.clientesRegistrados().single())
    }

    /** P01: tabla completa de transiciones permitidas. */
    @Test fun soloSeAdmitenElAvanceSecuencialYLaCancelacionDePedidosNoEntregados() {
        val permitidas = setOf(
            EstadoPedido.CONFIRMADO to EstadoPedido.EN_PREPARACION,
            EstadoPedido.EN_PREPARACION to EstadoPedido.LISTO_PARA_RETIRO,
            EstadoPedido.LISTO_PARA_RETIRO to EstadoPedido.ENTREGADO,
            EstadoPedido.CONFIRMADO to EstadoPedido.CANCELADO,
            EstadoPedido.EN_PREPARACION to EstadoPedido.CANCELADO,
            EstadoPedido.LISTO_PARA_RETIRO to EstadoPedido.CANCELADO
        )
        for (actual in EstadoPedido.entries) for (nuevo in EstadoPedido.entries) {
            assertEquals("$actual -> $nuevo", (actual to nuevo) in permitidas, actual.admite(nuevo))
        }
        assertEquals(setOf(EstadoPedido.ENTREGADO, EstadoPedido.CANCELADO), EstadoPedido.entries.filter { it.terminal }.toSet())
    }

    /** P02: el avance se registra hasta la entrega sin alterar detalle ni importes. */
    @Test fun elAvanceConservaDetalleEImportes() {
        val (clinica, pedido) = clinicaConPedido()
        assertEquals(EstadoPedido.CONFIRMADO, pedido.estado)
        var anterior = EstadoPedido.CONFIRMADO
        for (nuevo in listOf(EstadoPedido.EN_PREPARACION, EstadoPedido.LISTO_PARA_RETIRO, EstadoPedido.ENTREGADO)) {
            val cambio = clinica.cambiarEstadoPedido(pedido.idPedido, nuevo)
            assertEquals(anterior, cambio.anterior)
            assertEquals(nuevo, clinica.pedido(pedido.idPedido)?.estado)
            anterior = nuevo
        }
        val final = checkNotNull(clinica.pedido(pedido.idPedido))
        assertEquals(pedido.importes, final.importes)
        assertEquals(pedido.detalle, final.detalle)
        assertEquals(pedido.tasaImpuesto, final.tasaImpuesto)
    }

    /** P03: los estados terminales y las transiciones no permitidas se rechazan sin cambios. */
    @Test fun lasTransicionesNoPermitidasSeRechazanSinCambios() {
        val (clinica, pedido) = clinicaConPedido()
        rechazada(clinica, pedido.idPedido, EstadoPedido.ENTREGADO)
        rechazada(clinica, pedido.idPedido, EstadoPedido.CONFIRMADO)
        clinica.cambiarEstadoPedido(pedido.idPedido, EstadoPedido.EN_PREPARACION)
        rechazada(clinica, pedido.idPedido, EstadoPedido.EN_PREPARACION)
        clinica.cambiarEstadoPedido(pedido.idPedido, EstadoPedido.LISTO_PARA_RETIRO)
        clinica.cambiarEstadoPedido(pedido.idPedido, EstadoPedido.ENTREGADO)
        for (nuevo in EstadoPedido.entries) rechazada(clinica, pedido.idPedido, nuevo)
        try {
            clinica.cambiarEstadoPedido("PED-999", EstadoPedido.EN_PREPARACION)
            fail("Pedido inexistente")
        } catch (_: IllegalArgumentException) {
        }
    }

    /** P04: la cancelación repone las existencias una sola vez. */
    @Test fun laCancelacionReponeExistenciasUnaSolaVez() {
        val (clinica, pedido) = clinicaConPedido()
        assertEquals(mapOf(alimento to 16L, juguete to 4L), clinica.existencias())
        clinica.cambiarEstadoPedido(pedido.idPedido, EstadoPedido.EN_PREPARACION)
        clinica.cambiarEstadoPedido(pedido.idPedido, EstadoPedido.CANCELADO)
        assertEquals(mapOf(alimento to 20L, juguete to 5L), clinica.existencias())
        rechazada(clinica, pedido.idPedido, EstadoPedido.CANCELADO)
        assertEquals("Sin devoluciones duplicadas", mapOf(alimento to 20L, juguete to 5L), clinica.existencias())
        assertEquals(pedido.importes, clinica.pedido(pedido.idPedido)?.importes)
    }

    /** P05: un pedido entregado no puede cancelarse ni reponer existencias. */
    @Test fun unPedidoEntregadoNoSeCancela() {
        val (clinica, pedido) = clinicaConPedido()
        for (nuevo in listOf(EstadoPedido.EN_PREPARACION, EstadoPedido.LISTO_PARA_RETIRO, EstadoPedido.ENTREGADO)) {
            clinica.cambiarEstadoPedido(pedido.idPedido, nuevo)
        }
        rechazada(clinica, pedido.idPedido, EstadoPedido.CANCELADO)
        assertEquals(mapOf(alimento to 16L, juguete to 4L), clinica.existencias())
    }

    private fun rechazada(clinica: ClinicaVeterinaria, id: String, nuevo: EstadoPedido) {
        val antes = clinica.pedido(id)
        val revision = clinica.revision.value
        val existencias = clinica.existencias()
        try {
            clinica.cambiarEstadoPedido(id, nuevo)
            fail("Debe rechazarse ${antes?.estado} -> $nuevo")
        } catch (rechazo: TransicionPedidoNoPermitida) {
            assertEquals(nuevo, rechazo.solicitado)
        }
        assertSame(antes, clinica.pedido(id))
        assertEquals(revision, clinica.revision.value)
        assertEquals(existencias, clinica.existencias())
        assertFalse(antes?.estado?.admite(nuevo) ?: true)
    }
}
