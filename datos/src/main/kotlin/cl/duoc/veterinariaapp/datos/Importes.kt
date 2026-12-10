package cl.duoc.veterinariaapp.datos

import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate

/** Tasa de IVA vigente para los pedidos nuevos, como fracción decimal exacta. */
val tasaIva = BigDecimal("0.19")

/**
 * Importes de un pedido o de una cotización.
 *
 * Unidad monetaria: todos los campos se expresan en pesos chilenos (CLP) enteros. El peso chileno
 * no utiliza subdivisiones en la práctica comercial, por lo que el valor `5900` representa
 * `$5.900 CLP` y no céntimos. Los importes se almacenan con la misma unidad en columnas `INTEGER`.
 */
data class Importes(
    val subtotal: Long,
    val descuento: Long,
    val impuesto: Long,
    val total: Long,
    val descuentoPromocional: Long = 0
)

/** Importes de una línea de pedido, en pesos chilenos (CLP) enteros, con la misma unidad que [Importes]. */
data class ImportesLinea(
    val subtotal: Long,
    val aplicaDescuento: Boolean,
    val descuento: Long
) {
    val neto: Long get() = subtotal - descuento
}

private const val minimoDescuentoPorMayor = 4

fun calcularImportesLinea(linea: LineaPedido): ImportesLinea {
    val subtotal = linea.subtotal()
    return ImportesLinea(subtotal, linea.cantidad >= minimoDescuentoPorMayor, calcularDescuento(subtotal, linea.cantidad))
}

fun calcularDescuento(subtotal: Long, cantidad: Int): Long {
    require(subtotal >= 0 && cantidad > 0)
    return if (cantidad >= minimoDescuentoPorMayor) subtotal / 10 else 0L
}

fun calcularImpuesto(base: Long, tasa: BigDecimal): Long {
    require(base >= 0 && tasa >= BigDecimal.ZERO && tasa <= BigDecimal.ONE)
    return base.toBigDecimal().multiply(tasa).setScale(0, RoundingMode.HALF_UP).longValueExact()
}

internal fun sumarCantidades(productos: List<LineaPedido>): Int =
    productos.fold(0) { total, linea -> Math.addExact(total, linea.cantidad) }

fun calcularTotal(
    productos: List<LineaPedido>,
    tasa: BigDecimal = tasaIva,
    fecha: LocalDate = LocalDate.now(),
    promocion: Promocion? = null
): Importes = calcularTotalDetallado(productos.map(::detallarLinea), tasa, fecha, promocion)

internal fun detallarLinea(linea: LineaPedido): DetalleLineaPedido =
    DetalleLineaPedido(linea, calcularImportesLinea(linea))

internal fun calcularTotalDetallado(
    detalle: List<DetalleLineaPedido>,
    tasa: BigDecimal = tasaIva,
    fecha: LocalDate,
    promocion: Promocion?
): Importes {
    require(detalle.isNotEmpty())
    var subtotal = 0L
    var porCantidad = 0L
    for ((_, importes) in detalle) {
        subtotal = Math.addExact(subtotal, importes.subtotal)
        porCantidad = Math.addExact(porCantidad, importes.descuento)
    }
    val porFecha = promocion?.descuento(detalle.map { it.linea }, fecha) ?: 0L
    val descuento = maxOf(porCantidad, porFecha)
    val base = subtotal - descuento
    val impuesto = calcularImpuesto(base, tasa)
    return Importes(
        subtotal, descuento, impuesto, Math.addExact(base, impuesto),
        if (porFecha > porCantidad) porFecha else 0L
    )
}
