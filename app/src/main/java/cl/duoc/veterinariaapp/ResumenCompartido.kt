package cl.duoc.veterinariaapp

import cl.duoc.veterinariaapp.datos.Pedido
import cl.duoc.veterinariaapp.utilidades.pesos
import java.math.BigDecimal
import java.time.format.DateTimeFormatter

private val formatoFecha = DateTimeFormatter.ofPattern("dd/MM/uuuu")

/** Porcentaje legible de una tasa decimal exacta; por ejemplo, `0.19` se presenta como `19`. */
internal fun porcentaje(tasa: BigDecimal): String = tasa.movePointRight(2).stripTrailingZeros().toPlainString()

/**
 * Resumen comercial de [pedido] para compartir con otras aplicaciones.
 *
 * Contrato del contenido:
 * - Se construye solo con los datos históricos del pedido (líneas, importes y tasa registrados al
 *   confirmarlo); no consulta el catálogo vigente ni recalcula importes.
 * - Excluye los datos personales del cliente (nombre, correo, teléfono y dirección) y los
 *   identificadores internos de la base de datos. El pedido se identifica por su número visible.
 * - Los descuentos por cantidad de cada línea solo se muestran si fueron los aplicados al pedido;
 *   cuando prevaleció una promoción, se informa únicamente el descuento promocional total.
 *
 * Es una función pura y determinista para poder verificarla con pruebas unitarias.
 */
internal fun resumenCompartidoPedido(pedido: Pedido): String {
    val importes = pedido.importes
    val promocional = importes.descuentoPromocional > 0
    return buildString {
        appendLine("VeterinariaApp - Pedido ${pedido.idPedido}")
        appendLine("Fecha de confirmación: ${pedido.fecha.format(formatoFecha)}")
        appendLine()
        appendLine("Productos:")
        pedido.detalle.forEachIndexed { indice, (linea, importesLinea) ->
            appendLine("${indice + 1}. ${linea.producto.nombre}")
            appendLine("   Cantidad: ${linea.cantidad} x ${pesos(linea.producto.precio)}")
            appendLine("   Subtotal neto: ${pesos(importesLinea.subtotal)}")
            if (!promocional && importesLinea.descuento > 0) {
                appendLine("   Descuento por cantidad: ${pesos(importesLinea.descuento)}")
            }
        }
        appendLine()
        appendLine("Subtotal neto: ${pesos(importes.subtotal)}")
        if (importes.descuento > 0) {
            val tipo = if (promocional) "Descuento promocional" else "Descuento aplicado"
            appendLine("$tipo: ${pesos(importes.descuento)}")
        }
        appendLine("IVA (${porcentaje(pedido.tasaImpuesto)}%): ${pesos(importes.impuesto)}")
        appendLine("Total: ${pesos(importes.total)}")
        appendLine()
        append("Compra académica simulada, sin cobro real.")
    }
}
