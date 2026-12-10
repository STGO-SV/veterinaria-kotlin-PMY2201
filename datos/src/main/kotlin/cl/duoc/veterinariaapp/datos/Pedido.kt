package cl.duoc.veterinariaapp.datos

import java.math.BigDecimal
import java.time.LocalDate

data class DetalleLineaPedido(val linea: LineaPedido, val importes: ImportesLinea)

class Pedido internal constructor(
    val idPedido: String,
    val cliente: Cliente,
    detalle: List<DetalleLineaPedido>,
    val fecha: LocalDate,
    val importes: Importes,
    /** Tasa de IVA aplicada al confirmar el pedido; se conserva aunque la tasa vigente cambie. */
    val tasaImpuesto: BigDecimal = tasaIva
) {
    private val detalleConfirmado = detalle.toList()
    val detalle: List<DetalleLineaPedido> get() = detalleConfirmado.toList()
    val productos: List<LineaPedido> get() = detalleConfirmado.map { it.linea }
    val cantidadArticulos: Int get() = sumarCantidades(productos)

    fun calcularImportes(): Importes = importes

    operator fun component1(): Cliente = cliente
    operator fun component2(): List<LineaPedido> = productos
    operator fun component3(): Long = importes.total

    companion object {
        /**
         * Reconstruye un pedido ya confirmado a partir de su registro histórico.
         *
         * No recalcula importes: conserva el detalle, los totales y la tasa almacenados al confirmar.
         */
        fun restaurar(
            idPedido: String,
            cliente: Cliente,
            detalle: List<DetalleLineaPedido>,
            fecha: LocalDate,
            importes: Importes,
            tasaImpuesto: BigDecimal = tasaIva
        ): Pedido = Pedido(idPedido, cliente, detalle, fecha, importes, tasaImpuesto)
    }
}
