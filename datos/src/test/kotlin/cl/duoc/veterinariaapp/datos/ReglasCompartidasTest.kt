package cl.duoc.veterinariaapp.datos

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** Reglas extraídas en Fase 2 para que la sesión en memoria y el repositorio persistente las compartan. */
class ReglasCompartidasTest {
    private val alimento = Producto("Alimento", 5_000, CategoriaProducto.ALIMENTOS)
    private val juguete = Producto("Juguete", 2_000, CategoriaProducto.JUGUETES)
    private val fecha = LocalDate.of(2026, 12, 10)

    @Test fun cantidadAgregadaRespetaElRangoPorIncorporacionYDetectaDesbordamientos() {
        assertEquals(4, cantidadAgregada(3, 1))
        assertEquals(100, cantidadAgregada(0, 100))
        for (cantidad in listOf(0, -1, 101)) {
            assertThrows(IllegalArgumentException::class.java) { cantidadAgregada(0, cantidad) }
        }
        assertThrows(ArithmeticException::class.java) { cantidadAgregada(Int.MAX_VALUE, 1) }
    }

    @Test fun existenciasAgrupanLineasEquivalentesEInformanTodosLosFaltantes() {
        val equivalente = Producto(" ALIMENTO ", 1, CategoriaProducto.ALIMENTOS)
        val requeridos = unidadesPorProducto(
            listOf(LineaPedido(alimento, 3), LineaPedido(juguete, 2), LineaPedido(equivalente, 2))
        )
        assertEquals(listOf(alimento, juguete), requeridos.keys.toList())
        assertEquals(5L, requeridos[alimento])
        exigirExistencias(requeridos) { 5L }

        val error = assertThrows(StockInsuficiente::class.java) {
            exigirExistencias(requeridos) { producto -> if (producto == alimento) 4L else 1L }
        }
        assertEquals(listOf(Faltante(alimento, 4, 5), Faltante(juguete, 1, 2)), error.faltantes)
    }

    @Test fun cotizacionYPreparacionCoincidenConLaSesionEnMemoria() {
        val sesion = ClinicaVeterinaria(mapOf(alimento to 10L, juguete to 10L))
        sesion.agregarAlCarrito(alimento, 4)
        sesion.agregarAlCarrito(juguete, 1)
        val lineas = sesion.lineasCarrito()

        val cotizacion = cotizarCarrito(lineas, LocalDate.now(), null)
        assertEquals(sesion.carritoActual(), cotizacion)
        val preparado = prepararPedido(lineas, fecha, null)
        assertEquals(Importes(22_000, 2_000, 3_800, 23_800), preparado.importes)
        assertEquals(listOf(ImportesLinea(20_000, true, 2_000), ImportesLinea(2_000, false, 0)), preparado.detalle.map { it.importes })
        assertEquals(sesion.cotizar(), preparado.importes)
        assertThrows(IllegalArgumentException::class.java) { prepararPedido(emptyList(), fecha, null) }
    }

    @Test fun cotizacionSinTotalCuandoUnaLineaSeDesborda() {
        val caro = Producto("Caro", Long.MAX_VALUE, CategoriaProducto.OTROS)
        val cotizacion = cotizarCarrito(listOf(LineaPedido(alimento, 1), LineaPedido(caro, 2)), fecha, null)
        assertEquals(null, cotizacion.importes)
        assertEquals(null, cotizacion.importesPorProducto[caro])
        assertTrue(cotizacion.importesPorProducto.containsKey(caro))
        assertThrows(ArithmeticException::class.java) { prepararPedido(listOf(LineaPedido(caro, 2)), fecha, null) }
    }

    @Test fun numeracionDePedidosConservaElFormatoHistorico() {
        assertEquals(1, numeroSiguientePedido(0))
        assertEquals("PED-001", identificadorPedido(1))
        assertEquals("PED-042", identificadorPedido(42))
        assertEquals("PED-1000", identificadorPedido(1000))
        assertThrows(ArithmeticException::class.java) { numeroSiguientePedido(Int.MAX_VALUE) }
    }

    @Test fun restaurarUnPedidoConservaLosImportesAlmacenadosSinRecalcularlos() {
        val cliente = Cliente("Ana", null, "ana@example.cl", null)
        val detalle = listOf(DetalleLineaPedido(LineaPedido(alimento, 4), ImportesLinea(20_000, true, 2_000)))
        val importes = Importes(20_000, 2_000, 3_420, 21_420)
        val pedido = Pedido.restaurar("PED-007", cliente, detalle, fecha, importes)
        assertEquals("PED-007", pedido.idPedido)
        assertSame(cliente, pedido.cliente)
        assertEquals(detalle, pedido.detalle)
        assertEquals(importes, pedido.calcularImportes())
        assertEquals(fecha, pedido.fecha)
    }
}
