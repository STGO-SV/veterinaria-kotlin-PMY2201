package cl.duoc.veterinariaapp.datos

import cl.duoc.veterinariaapp.datos.repositorio.EstadoCarrito
import java.time.LocalDate

/*
 * Reglas comerciales independientes del almacenamiento. La sesión en memoria y el repositorio
 * persistente las invocan para no mantener dos implementaciones de los mismos cálculos.
 */

/** Detalle por línea e importes que se registrarán al confirmar un pedido. */
data class PedidoPreparado(val detalle: List<DetalleLineaPedido>, val importes: Importes)

/**
 * Cotiza el carrito. Una línea cuyo importe se desborda queda sin detalle y el carrito sin total;
 * la interfaz informa ese estado sin modificar las líneas.
 */
fun cotizarCarrito(lineas: List<LineaPedido>, fecha: LocalDate, promocion: Promocion?): EstadoCarrito {
    val detalle = lineas.associate { linea ->
        linea.producto to try {
            detallarLinea(linea)
        } catch (_: ArithmeticException) {
            null
        }
    }
    val calculables = detalle.values.filterNotNull()
    val importes = if (lineas.isNotEmpty() && calculables.size == lineas.size) {
        try {
            calcularTotalDetallado(calculables, fecha = fecha, promocion = promocion)
        } catch (_: ArithmeticException) {
            null
        }
    } else {
        null
    }
    return EstadoCarrito(lineas, importes, detalle.mapValues { it.value?.importes })
}

/**
 * Calcula el detalle y los importes de un pedido con las condiciones vigentes en [fecha].
 * @throws IllegalArgumentException si no hay líneas.
 * @throws ArithmeticException si algún importe se desborda.
 */
fun prepararPedido(lineas: List<LineaPedido>, fecha: LocalDate, promocion: Promocion?): PedidoPreparado {
    require(lineas.isNotEmpty()) { "El carrito está vacío." }
    val detalle = lineas.map(::detallarLinea)
    return PedidoPreparado(detalle, calcularTotalDetallado(detalle, fecha = fecha, promocion = promocion))
}

/** Número del siguiente pedido a partir de la cantidad de pedidos ya confirmados. */
fun numeroSiguientePedido(confirmados: Int): Int = Math.incrementExact(confirmados)

/** Identificador visible de un pedido: `PED-` seguido del número con al menos tres dígitos. */
fun identificadorPedido(numero: Int): String = "PED-${numero.toString().padStart(3, '0')}"

private val formatoIdentificadorPedido = Regex("PED-([0-9]{3,10})")

/**
 * Operación inversa de [identificadorPedido]. Devuelve el número de pedido solo si [identificador]
 * tiene exactamente la forma canónica que produce [identificadorPedido] para un número positivo;
 * en cualquier otro caso (espacios, minúsculas, ceros adicionales, número nulo o fuera del rango de
 * `Int`) devuelve `null`. Se usa para validar identificadores recibidos desde fuera del componente.
 */
fun numeroDePedido(identificador: String): Int? {
    val digitos = formatoIdentificadorPedido.matchEntire(identificador)?.groupValues?.get(1) ?: return null
    val numero = digitos.toIntOrNull()?.takeIf { it > 0 } ?: return null
    return numero.takeIf { identificadorPedido(it) == identificador }
}
