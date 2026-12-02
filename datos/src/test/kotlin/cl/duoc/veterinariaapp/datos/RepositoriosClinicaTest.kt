package cl.duoc.veterinariaapp.datos

import cl.duoc.veterinariaapp.datos.repositorio.RepositorioCatalogo
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioRegistro
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioResumen
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

class RepositoriosClinicaTest {
    private val alimento = Producto("Alimento", 5_000, CategoriaProducto.ALIMENTOS)

    @Test fun publicaLaCompraUnaVezYLosContratosVenElMismoEstado() = runBlocking {
        val sesion = ClinicaVeterinaria(emptyMap())
        val catalogo: RepositorioCatalogo = sesion
        val registro: RepositorioRegistro = sesion
        val inicio: RepositorioResumen = sesion
        assertSame(catalogo.revision, registro.revision)
        assertSame(registro.revision, inicio.revision)
        assertEquals(0L, inicio.revision.value)

        assertTrue(catalogo.registrarProducto(alimento, 8))
        assertTrue(registro.registrarCliente("Ana", null, "ana@example.cl", null))
        val ficha = inicio.resumen().ultimoCliente!!
        assertSame(ficha, registro.buscarCliente(Cliente(" ANA ", null, "ANA@example.cl", "Otra dirección")))
        registro.agregarAlCarrito(catalogo.catalogo().productos.single(), 4)
        assertEquals(3L, inicio.revision.value)
        assertEquals(8L, catalogo.catalogo().existencias[alimento])
        val cotizacion = registro.cotizar()
        assertEquals(Importes(20_000, 2_000, 3_420, 21_420), cotizacion)

        val cambio = async(start = CoroutineStart.UNDISPATCHED) {
            withTimeout(2_000) { inicio.revision.first { it > 3 } }
            sesion.instantanea()
        }
        val pedido = registro.confirmarPedido(ficha)
        val despues = cambio.await()
        assertEquals(4L, inicio.revision.value)
        assertEquals(4L, despues.catalogo.existencias[alimento])
        assertTrue(despues.carrito.lineas.isEmpty())
        assertEquals(1, despues.resumen.totalPedidos)
        assertSame(pedido, despues.pedidos.single())
        assertSame(pedido, registro.pedidosConfirmados().single())
        assertEquals(cotizacion, pedido.importes)
    }

    @Test fun operacionesRechazadasOSinCambioConservanLaRevisionYLaInstantanea() {
        val sesion = ClinicaVeterinaria(mapOf(alimento to 4L))
        val registro: RepositorioRegistro = sesion
        val catalogo: RepositorioCatalogo = sesion
        val cliente = Cliente("Ana", null, "ana@example.cl", null)
        registro.registrarCliente("Ana", null, "ana@example.cl", null)
        registro.agregarAlCarrito(alimento, 4)
        val antes = sesion.instantanea()
        val revision = registro.revision.value

        assertFalse(catalogo.registrarProducto(Producto(" ALIMENTO ", 1, CategoriaProducto.ALIMENTOS), 99))
        assertFalse(registro.registrarCliente(" ANA ", null, "ANA@example.cl", "Otra dirección"))
        assertFalse(registro.quitarDelCarrito(Producto("Otro", 5, CategoriaProducto.OTROS)))
        registro.modificarCantidad(alimento, 4)
        assertThrows(StockInsuficiente::class.java) { registro.agregarAlCarrito(alimento, 1) }
        assertThrows(StockInsuficiente::class.java) { registro.modificarCantidad(alimento, 5) }
        assertThrows(IllegalArgumentException::class.java) { registro.registrarCliente("B", null, "inválido", null) }
        assertThrows(IllegalArgumentException::class.java) { registro.confirmarPedido(Cliente("Otro", null, "otro@example.cl", null)) }
        assertEquals(antes, sesion.instantanea())
        assertEquals(revision, registro.revision.value)

        assertSame(antes.clientes.single(), registro.buscarCliente(cliente))
        registro.vaciarCarrito()
        assertEquals(revision + 1, registro.revision.value)
        registro.vaciarCarrito()
        assertEquals(revision + 1, registro.revision.value)
        assertEquals(antes.catalogo, catalogo.catalogo())
        assertTrue(registro.pedidosConfirmados().isEmpty())
    }

    @Test fun desbordamientoMantieneElDesgloseCalculableYSinConfirmarLaCompra() {
        val caro = Producto("Caro", Long.MAX_VALUE, CategoriaProducto.OTROS)
        val sesion = ClinicaVeterinaria(mapOf(alimento to 4L, caro to 2L))
        sesion.registrarCliente("Ana", null, "ana@example.cl", null)
        sesion.agregarAlCarrito(alimento, 4)
        sesion.agregarAlCarrito(caro, 2)
        val antes = sesion.instantanea()
        val revision = sesion.revision.value

        assertEquals(ImportesLinea(20_000, true, 2_000), antes.carrito.importesPorProducto[alimento])
        assertTrue(antes.carrito.importesPorProducto.containsKey(caro))
        assertNull(antes.carrito.importesPorProducto[caro])
        assertNull(antes.carrito.importes)
        assertThrows(ArithmeticException::class.java) { sesion.cotizar() }
        assertThrows(ArithmeticException::class.java) { sesion.confirmarPedido(antes.clientes.single()) }
        assertEquals(antes, sesion.instantanea())
        assertEquals(revision, sesion.revision.value)
    }

    @Test fun historialConservaElDesgloseYElTotalAlVencerLaPromocion() {
        val fecha = LocalDate.of(2026, 12, 2)
        val reloj = RelojAjustable(Instant.parse("2026-12-02T15:00:00Z"))
        val promocion = Promocion(fecha, fecha, BigDecimal("0.25"))
        val elegible = ProductoPromocional()
        val normal = Producto("Normal", 51, CategoriaProducto.OTROS)
        val sesion = ClinicaVeterinaria(mapOf(elegible to 10L, normal to 10L), promocion, reloj)
        sesion.registrarCliente("Ana", null, "ana@example.cl", null)
        sesion.agregarAlCarrito(elegible, 4)
        sesion.agregarAlCarrito(normal, 3)

        val carrito = sesion.carritoActual()
        val confirmado = sesion.confirmarPedido(sesion.clientesRegistrados().single())
        assertEquals(Importes(557, 101, 87, 543, 101), carrito.importes)
        assertEquals(carrito.importes, confirmado.importes)
        assertEquals(listOf(ImportesLinea(404, true, 40), ImportesLinea(153, false, 0)), confirmado.detalle.map { it.importes })
        assertEquals(carrito.importesPorProducto, confirmado.detalle.associate { it.linea.producto to it.importes })

        reloj.instante = Instant.parse("2026-12-03T15:00:00Z")
        sesion.agregarAlCarrito(elegible, 4)
        sesion.agregarAlCarrito(normal, 3)
        assertEquals(Importes(557, 40, 98, 615), sesion.cotizar())
        (confirmado.detalle as MutableList<DetalleLineaPedido>).clear()
        val historico = sesion.pedidosConfirmados().single()
        assertEquals(543L, historico.importes.total)
        assertEquals(101L, historico.importes.descuentoPromocional)
        assertEquals(40L, historico.detalle.first().importes.descuento)
        assertEquals(2, historico.detalle.size)
    }

    @Promocionable("Producto de prueba")
    private class ProductoPromocional : Producto("Promoción", 101, CategoriaProducto.ALIMENTOS)

    private class RelojAjustable(var instante: Instant) : Clock() {
        override fun getZone(): ZoneId = ZoneId.of("America/Santiago")
        override fun instant(): Instant = instante
        override fun withZone(zone: ZoneId): Clock = fixed(instante, zone)
    }
}
