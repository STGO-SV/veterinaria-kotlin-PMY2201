package cl.duoc.veterinariaapp.datos

import java.math.BigDecimal
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

/** Fase 3: identificadores de pedido y consulta de un pedido confirmado (U01 a U03). */
class ConsultaPedidoTest {
    @Test fun numeroDePedidoSoloAceptaLaFormaCanonica() {
        assertEquals(1, numeroDePedido("PED-001"))
        assertEquals(42, numeroDePedido("PED-042"))
        assertEquals(1234, numeroDePedido("PED-1234"))
        for (numero in listOf(1, 99, 999, 1000, Int.MAX_VALUE)) {
            assertEquals(numero, numeroDePedido(identificadorPedido(numero)))
        }
        val invalidos = listOf(
            "", "PED-", "PED-1", "PED-01", "PED-000", "PED-0001", "ped-001", "PED001", " PED-001", "PED-001 ",
            "PED-00A", "PED--01", "PED-+01", "PED-2147483648", "PED-99999999999", "XPED-001", "PED-001/1",
            "PED-١٢٣"
        )
        for (valor in invalidos) assertNull("Debe rechazarse «$valor»", numeroDePedido(valor))
    }

    @Test fun laConsultaDevuelveElPedidoConfirmadoConSusImportesYTasaHistoricos() {
        val producto = Producto("Artículo A", 8_000, CategoriaProducto.ALIMENTOS)
        val reloj = Clock.fixed(Instant.parse("2026-12-10T15:00:00Z"), ZoneId.of("America/Santiago"))
        val clinica = ClinicaVeterinaria(mapOf(producto to 20L), reloj = reloj)
        clinica.registrarCliente("Ana", null, "ana@example.cl", null)
        val cliente = clinica.clientesRegistrados().single()
        clinica.agregarAlCarrito(producto, 4)
        val primero = clinica.confirmarPedido(cliente)
        clinica.agregarAlCarrito(producto, 1)
        val segundo = clinica.confirmarPedido(cliente)
        val revision = clinica.revision.value

        val consultado = clinica.pedido("PED-001")
        assertSame(primero, consultado)
        assertEquals(Importes(32_000, 3_200, 5_472, 34_272), consultado?.importes)
        assertEquals(BigDecimal("0.19"), consultado?.tasaImpuesto)
        assertEquals(LocalDate.of(2026, 12, 10), consultado?.fecha)
        assertSame(segundo, clinica.pedido("PED-002"))
        assertEquals("La consulta no publica revisiones", revision, clinica.revision.value)
    }

    @Test fun laConsultaDeUnPedidoInexistenteDevuelveNull() {
        val clinica = ClinicaVeterinaria()
        assertNull(clinica.pedido("PED-001"))
        assertNull(clinica.pedido("no-es-un-pedido"))
        assertEquals(0L, clinica.revision.value)
    }

    @Test fun restaurarConservaLaTasaRegistrada() {
        val linea = LineaPedido(Producto("Artículo A", 1_000, CategoriaProducto.OTROS), 1)
        val detalle = listOf(DetalleLineaPedido(linea, ImportesLinea(1_000, false, 0)))
        val cliente = Cliente("Ana", null, "ana@example.cl", null)
        val tasa = BigDecimal("0.10")
        val pedido = Pedido.restaurar("PED-007", cliente, detalle, LocalDate.of(2026, 1, 2), Importes(1_000, 0, 100, 1_100), tasa)
        assertEquals(tasa, pedido.tasaImpuesto)
        assertEquals(tasaIva, Pedido.restaurar("PED-008", cliente, detalle, LocalDate.of(2026, 1, 2), Importes(1_000, 0, 190, 1_190)).tasaImpuesto)
    }
}
