package cl.duoc.veterinariaapp

import cl.duoc.veterinariaapp.datos.CategoriaProducto
import cl.duoc.veterinariaapp.datos.Cliente
import cl.duoc.veterinariaapp.datos.ClinicaVeterinaria
import cl.duoc.veterinariaapp.datos.DetalleLineaPedido
import cl.duoc.veterinariaapp.datos.Importes
import cl.duoc.veterinariaapp.datos.ImportesLinea
import cl.duoc.veterinariaapp.datos.LineaPedido
import cl.duoc.veterinariaapp.datos.Pedido
import cl.duoc.veterinariaapp.datos.Producto
import java.math.BigDecimal
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** Contenido compartido mediante el Intent implícito (U04 a U08). */
class ResumenCompartidoTest {
    private val cliente = Cliente("Ana Ficticia Pérez", "912345678", "ana.ficticia@example.cl", "Calle Ficticia 123")
    private val alimento = Producto("Alimento gato senior", 8_000, CategoriaProducto.ALIMENTOS)
    private val pelota = Producto("Pelota con cascabel para perros", 2_000, CategoriaProducto.JUGUETES)

    private fun pedidoConDescuentoPorCantidad() = Pedido.restaurar(
        "PED-003",
        cliente,
        listOf(
            DetalleLineaPedido(LineaPedido(alimento, 4), ImportesLinea(32_000, true, 3_200)),
            DetalleLineaPedido(LineaPedido(pelota, 1), ImportesLinea(2_000, false, 0))
        ),
        LocalDate.of(2026, 12, 10),
        Importes(34_000, 3_200, 5_852, 36_652)
    )

    @Test fun elResumenTieneElFormatoAcordado() {
        val esperado = """
            VeterinariaApp - Pedido PED-003
            Fecha de confirmación: 10/12/2026

            Productos:
            1. Alimento gato senior
               Cantidad: 4 x ${'$'}8.000 CLP
               Subtotal neto: ${'$'}32.000 CLP
               Descuento por cantidad: ${'$'}3.200 CLP
            2. Pelota con cascabel para perros
               Cantidad: 1 x ${'$'}2.000 CLP
               Subtotal neto: ${'$'}2.000 CLP

            Subtotal neto: ${'$'}34.000 CLP
            Descuento aplicado: ${'$'}3.200 CLP
            IVA (19%): ${'$'}5.852 CLP
            Total: ${'$'}36.652 CLP

            Compra académica simulada, sin cobro real.
        """.trimIndent()
        assertEquals(esperado, resumenCompartidoPedido(pedidoConDescuentoPorCantidad()))
    }

    @Test fun excluyeLosDatosPersonalesDelCliente() {
        val texto = resumenCompartidoPedido(pedidoConDescuentoPorCantidad())
        for (dato in listOf("Ana", "Ficticia", "Pérez", "912345678", "ana.ficticia@example.cl", "example.cl", "Calle Ficticia", "@")) {
            assertFalse("No debe incluir «$dato»", texto.contains(dato))
        }
        assertFalse("No incluye la categoría ni identificadores internos", texto.contains("ALIMENTOS") || texto.contains("id="))
    }

    @Test fun conservaLosImportesHistoricosAunqueElCatalogoCambie() {
        val clinica = ClinicaVeterinaria(mapOf(alimento to 10L))
        clinica.registrarCliente("Ana", null, "ana@example.cl", null)
        clinica.agregarAlCarrito(alimento, 1)
        val pedido = clinica.confirmarPedido(clinica.clientesRegistrados().single())
        // Un producto equivalente con otro precio no altera el pedido ya confirmado.
        val vigente = Producto("Alimento gato senior", 9_990, CategoriaProducto.ALIMENTOS)
        assertFalse(clinica.registrarProducto(vigente, 5))
        val texto = resumenCompartidoPedido(checkNotNull(clinica.pedido(pedido.idPedido)))
        assertTrue(texto.contains("Cantidad: 1 x \$8.000 CLP"))
        assertTrue(texto.contains("IVA (19%): \$1.520 CLP"))
        assertTrue(texto.contains("Total: \$9.520 CLP"))
        assertFalse(texto.contains("9.990"))
        assertFalse("Sin descuento no se agrega la línea", texto.contains("Descuento"))
    }

    @Test fun conPromocionSoloInformaElDescuentoPromocionalYLaTasaRegistrada() {
        val pedido = Pedido.restaurar(
            "PED-010",
            cliente,
            listOf(DetalleLineaPedido(LineaPedido(alimento, 4), ImportesLinea(32_000, true, 3_200))),
            LocalDate.of(2026, 3, 1),
            Importes(32_000, 4_800, 2_720, 29_920, descuentoPromocional = 4_800),
            BigDecimal("0.10")
        )
        val texto = resumenCompartidoPedido(pedido)
        assertTrue(texto.contains("Descuento promocional: \$4.800 CLP"))
        assertFalse(texto.contains("Descuento por cantidad"))
        assertTrue(texto.contains("IVA (10%): \$2.720 CLP"))
        assertTrue(texto.contains("Total: \$29.920 CLP"))
    }

    @Test fun elFormatoMonetarioYElPorcentajeSonExactos() {
        assertEquals("19", porcentaje(BigDecimal("0.19")))
        assertEquals("19", porcentaje(BigDecimal("0.1900")))
        assertEquals("10.5", porcentaje(BigDecimal("0.105")))
        assertEquals("0", porcentaje(BigDecimal.ZERO))
        val grande = Pedido.restaurar(
            "PED-1000",
            cliente,
            listOf(DetalleLineaPedido(LineaPedido(Producto("Equipo", 1_234_567, CategoriaProducto.OTROS), 1), ImportesLinea(1_234_567, false, 0))),
            LocalDate.of(2026, 12, 31),
            Importes(1_234_567, 0, 234_568, 1_469_135)
        )
        val texto = resumenCompartidoPedido(grande)
        assertTrue(texto.startsWith("VeterinariaApp - Pedido PED-1000\n"))
        assertTrue(texto.contains("Total: \$1.469.135 CLP"))
        assertEquals("Determinista", texto, resumenCompartidoPedido(grande))
    }
}
