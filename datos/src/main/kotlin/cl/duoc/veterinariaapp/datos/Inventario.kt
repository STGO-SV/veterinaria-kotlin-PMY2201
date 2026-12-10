package cl.duoc.veterinariaapp.datos

data class Faltante(val producto: Producto, val disponible: Long, val requerido: Long)

class StockInsuficiente internal constructor(faltantes: List<Faltante>) :
    IllegalStateException("Existencias insuficientes para la cantidad solicitada.") {
    private val detalle = faltantes.toList()
    val faltantes: List<Faltante> get() = detalle.toList()
}

/**
 * Unidades requeridas por producto, en el orden de las líneas. Agrupa las líneas equivalentes.
 *
 * Regla compartida por la sesión en memoria y por el almacenamiento persistente.
 */
fun unidadesPorProducto(lineas: List<LineaPedido>): Map<Producto, Long> {
    val necesarios = linkedMapOf<Producto, Long>()
    for (linea in lineas) {
        val producto = linea.producto
        necesarios[producto] = Math.addExact(necesarios[producto] ?: 0L, linea.cantidad.toLong())
    }
    return necesarios
}

/**
 * Comprueba que [disponible] cubra cada cantidad de [requeridos].
 *
 * Regla compartida por todas las implementaciones de repositorio.
 * @throws StockInsuficiente con todos los faltantes detectados.
 */
fun exigirExistencias(requeridos: Map<Producto, Long>, disponible: (Producto) -> Long) {
    val faltantes = requeridos.mapNotNull { (producto, requerido) ->
        val existencias = disponible(producto)
        if (existencias < requerido) Faltante(producto, existencias, requerido) else null
    }
    if (faltantes.isNotEmpty()) throw StockInsuficiente(faltantes)
}

internal class Inventario(inicial: Map<Producto, Long>) {
    private val existencias = inicial.toMutableMap()

    init {
        require(existencias.values.all { it >= 0 }) { "Las existencias iniciales no pueden ser negativas." }
    }

    fun consultar(): Map<Producto, Long> = existencias.toMap()

    fun reabastecer(producto: Producto, cantidad: Long) {
        require(cantidad > 0) { "El reabastecimiento requiere una cantidad positiva." }
        existencias[producto] = Math.addExact(existencias[producto] ?: 0L, cantidad)
    }

    fun validarDisponibilidad(linea: LineaPedido) =
        exigirExistencias(mapOf(linea.producto to linea.cantidad.toLong()), ::disponible)

    fun consumir(lineas: List<LineaPedido>) {
        val necesarios = unidadesPorProducto(lineas)
        exigirExistencias(necesarios, ::disponible)
        for ((producto, requerido) in necesarios) {
            existencias[producto] = existencias.getValue(producto) - requerido
        }
    }

    private fun disponible(producto: Producto): Long = existencias[producto] ?: 0L
}
