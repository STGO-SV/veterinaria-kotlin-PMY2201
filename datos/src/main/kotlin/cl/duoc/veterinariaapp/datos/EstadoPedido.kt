package cl.duoc.veterinariaapp.datos

/**
 * Estado de un pedido confirmado (Fase 5).
 *
 * El avance es secuencial: [CONFIRMADO], [EN_PREPARACION], [LISTO_PARA_RETIRO] y [ENTREGADO]. Un
 * pedido no entregado puede pasar a [CANCELADO]. [ENTREGADO] y [CANCELADO] son terminales. Los
 * pedidos registrados antes de la Fase 5 se conservan como [CONFIRMADO].
 */
enum class EstadoPedido {
    CONFIRMADO,
    EN_PREPARACION,
    LISTO_PARA_RETIRO,
    ENTREGADO,
    CANCELADO;

    val terminal: Boolean get() = this == ENTREGADO || this == CANCELADO

    /** Estado siguiente en el avance secuencial, o `null` si el estado es terminal. */
    val siguiente: EstadoPedido?
        get() = when (this) {
            CONFIRMADO -> EN_PREPARACION
            EN_PREPARACION -> LISTO_PARA_RETIRO
            LISTO_PARA_RETIRO -> ENTREGADO
            ENTREGADO, CANCELADO -> null
        }

    /** Indica si la transición desde este estado hacia [nuevo] está permitida. */
    fun admite(nuevo: EstadoPedido): Boolean = nuevo == siguiente || (nuevo == CANCELADO && !terminal)
}

/** Rechazo de una transición de estado no permitida. No se modificó ningún dato. */
class TransicionPedidoNoPermitida(val actual: EstadoPedido, val solicitado: EstadoPedido) :
    IllegalStateException("No se permite pasar de $actual a $solicitado.")

/** @throws TransicionPedidoNoPermitida si [actual] no admite [nuevo]. */
fun exigirTransicionPedido(actual: EstadoPedido, nuevo: EstadoPedido) {
    if (!actual.admite(nuevo)) throw TransicionPedidoNoPermitida(actual, nuevo)
}

/** Resultado de una transición confirmada: el pedido con su nuevo estado y el estado anterior. */
data class CambioEstadoPedido(val pedido: Pedido, val anterior: EstadoPedido)
