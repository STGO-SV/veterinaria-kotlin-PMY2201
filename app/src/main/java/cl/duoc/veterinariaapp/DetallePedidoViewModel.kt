package cl.duoc.veterinariaapp

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.duoc.veterinariaapp.datos.Pedido
import cl.duoc.veterinariaapp.datos.numeroDePedido
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioPedidos
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Resultado de validar el identificador recibido por [DetallePedidoActivity]. */
internal sealed interface SolicitudDetalle {
    data object Ausente : SolicitudDetalle
    data object Invalida : SolicitudDetalle
    data class Valida(val idPedido: String) : SolicitudDetalle
}

/**
 * Valida el valor del extra [DetallePedidoActivity.EXTRA_ID_PEDIDO]. Solo se acepta un `String` con la
 * forma canónica `PED-NNN`; cualquier otro tipo o formato se rechaza sin consultar el almacenamiento.
 */
internal fun interpretarSolicitudDetalle(valor: Any?): SolicitudDetalle = when {
    valor == null -> SolicitudDetalle.Ausente
    valor is String && numeroDePedido(valor) != null -> SolicitudDetalle.Valida(valor)
    else -> SolicitudDetalle.Invalida
}

/** Estado de la pantalla de detalle. Cada variante corresponde a una presentación distinta. */
internal sealed interface EstadoDetallePedido {
    data object Cargando : EstadoDetallePedido
    data class Cargado(val pedido: Pedido) : EstadoDetallePedido
    data object IdentificadorAusente : EstadoDetallePedido
    data object IdentificadorInvalido : EstadoDetallePedido
    data class Inexistente(val idPedido: String) : EstadoDetallePedido
    data class Error(val idPedido: String) : EstadoDetallePedido
}

/**
 * Recupera un pedido confirmado mediante su identificador para [DetallePedidoActivity].
 *
 * - El identificador procede de [estadoGuardado], que la Activity inicializa con los extras de su
 *   Intent y que el sistema restaura tras la recreación de la Activity o la finalización del proceso.
 * - Solo depende de [RepositorioPedidos], que no ofrece operaciones de escritura.
 * - La lectura se ejecuta en [almacenamiento]; el ViewModel no conserva referencias a la Activity.
 */
internal class DetallePedidoViewModel(
    private val repositorio: RepositorioPedidos,
    estadoGuardado: SavedStateHandle,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    private val almacenamiento: CoroutineDispatcher = Dispatchers.IO,
    private val preparar: suspend () -> Unit = ::esperarLatenciaDeDemostracion
) : ViewModel(scope) {
    private val solicitud = interpretarSolicitudDetalle(estadoGuardado.get<Any?>(DetallePedidoActivity.EXTRA_ID_PEDIDO))
    private val mutableEstado = MutableStateFlow(
        when (solicitud) {
            SolicitudDetalle.Ausente -> EstadoDetallePedido.IdentificadorAusente
            SolicitudDetalle.Invalida -> EstadoDetallePedido.IdentificadorInvalido
            is SolicitudDetalle.Valida -> EstadoDetallePedido.Cargando
        }
    )
    val estado = mutableEstado.asStateFlow()
    private var lectura: Job? = null

    init {
        if (solicitud is SolicitudDetalle.Valida) cargar(solicitud.idPedido)
    }

    /** Repite la lectura después de un error de almacenamiento. En los demás estados no tiene efecto. */
    fun reintentar() {
        val actual = mutableEstado.value
        if (actual is EstadoDetallePedido.Error) cargar(actual.idPedido)
    }

    private fun cargar(idPedido: String) {
        if (lectura?.isActive == true) return
        mutableEstado.value = EstadoDetallePedido.Cargando
        lectura = viewModelScope.launch {
            mutableEstado.value = try {
                preparar()
                val pedido = withContext(almacenamiento) { repositorio.pedido(idPedido) }
                if (pedido == null) EstadoDetallePedido.Inexistente(idPedido) else EstadoDetallePedido.Cargado(pedido)
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (_: Exception) {
                EstadoDetallePedido.Error(idPedido)
            }
        }
    }
}
