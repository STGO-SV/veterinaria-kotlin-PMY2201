package cl.duoc.veterinariaapp.datos.repositorio

import cl.duoc.veterinariaapp.datos.CambioEstadoPedido
import cl.duoc.veterinariaapp.datos.Cita
import cl.duoc.veterinariaapp.datos.Cliente
import cl.duoc.veterinariaapp.datos.DuracionCita
import cl.duoc.veterinariaapp.datos.EstadoPedido
import cl.duoc.veterinariaapp.datos.Importes
import cl.duoc.veterinariaapp.datos.ImportesLinea
import cl.duoc.veterinariaapp.datos.LineaPedido
import cl.duoc.veterinariaapp.datos.Pedido
import cl.duoc.veterinariaapp.datos.Producto
import cl.duoc.veterinariaapp.datos.ResumenClinica
import cl.duoc.veterinariaapp.datos.SolicitudCita
import kotlinx.coroutines.flow.StateFlow
import java.time.Instant

/**
 * Base de los contratos de la clínica.
 *
 * Las operaciones son síncronas y una implementación persistente puede bloquear el hilo que las
 * invoca mientras accede al almacenamiento: los llamadores deben ejecutarlas fuera del hilo principal.
 */
interface RepositorioSesion {
    /**
     * Revisión compartida de la sesión. Cambia después de cada mutación efectiva y, en una
     * implementación transaccional, solo después de confirmar la transacción correspondiente.
     */
    val revision: StateFlow<Long>
}

interface RepositorioResumen : RepositorioSesion {
    fun resumen(): ResumenClinica
}

data class CatalogoClinica(val productos: List<Producto>, val existencias: Map<Producto, Long>)

interface RepositorioCatalogo : RepositorioSesion {
    fun catalogo(): CatalogoClinica
    fun registrarProducto(producto: Producto, existencias: Long = 0): Boolean
}

data class EstadoCarrito(
    val lineas: List<LineaPedido>,
    val importes: Importes?,
    val importesPorProducto: Map<Producto, ImportesLinea?>
)

data class DatosRegistro(
    val clientes: List<Cliente>,
    val carrito: EstadoCarrito,
    val pedidos: List<Pedido>,
    val clienteSeleccionado: Cliente? = null
)

/**
 * Consulta de pedidos confirmados. Es el contrato mínimo que necesita un componente que solo
 * muestra pedidos: no ofrece operaciones de escritura.
 */
interface RepositorioPedidos : RepositorioSesion {
    /**
     * Pedido confirmado cuyo identificador visible es [idPedido] (por ejemplo, `PED-001`), con el
     * detalle, los importes y la tasa registrados al confirmarlo, o `null` si no existe.
     */
    fun pedido(idPedido: String): Pedido?
}

/**
 * Cambio de estado de pedidos confirmados (Fase 5).
 */
interface RepositorioEstadoPedidos : RepositorioPedidos {
    /**
     * Cambia el estado del pedido [idPedido] a [nuevo] en una única transacción (o sección crítica):
     * valida la transición con las reglas de `EstadoPedido`, exige que el estado leído no haya cambiado
     * y, si [nuevo] es [EstadoPedido.CANCELADO], repone las existencias de sus líneas. Como el estado
     * cancelado es terminal, la reposición no puede repetirse. No modifica el detalle ni los importes.
     *
     * @throws IllegalArgumentException si el pedido no existe.
     * @throws cl.duoc.veterinariaapp.datos.TransicionPedidoNoPermitida si la transición no está permitida;
     *   en ese caso no se modifica ningún dato.
     */
    fun cambiarEstadoPedido(idPedido: String, nuevo: EstadoPedido): CambioEstadoPedido
}

/**
 * Consulta de clientes registrados y de la selección compartida, sin operaciones de escritura.
 * La comparten el registro comercial y la agenda (Fase 4).
 */
interface ConsultaClientes : RepositorioSesion {
    fun clientesRegistrados(): List<Cliente>

    /** Cliente seleccionado vigente, o `null` si no hay selección o el cliente ya no existe. */
    fun clienteSeleccionado(): Cliente?
}

interface RepositorioRegistro : RepositorioEstadoPedidos, ConsultaClientes {
    /** Consulta conjunta de clientes, carrito, cotización, historial y selección en una revisión coherente. */
    fun registro(): DatosRegistro
    fun registrarCliente(nombre: String?, telefono: String?, correo: String?, direccion: String?): Boolean
    override fun clientesRegistrados(): List<Cliente>
    fun buscarCliente(cliente: Cliente): Cliente?
    fun carritoActual(): EstadoCarrito
    fun agregarAlCarrito(producto: Producto, cantidad: Int)
    fun modificarCantidad(producto: Producto, cantidad: Int)
    fun quitarDelCarrito(producto: Producto): Boolean
    fun vaciarCarrito()
    fun cotizar(): Importes
    fun confirmarPedido(cliente: Cliente): Pedido
    fun pedidosConfirmados(): List<Pedido>

    /**
     * Establece la selección de cliente compartida por todos los componentes de la aplicación.
     * Existe una única selección efectiva; devuelve la ficha registrada equivalente a [cliente].
     * @throws IllegalArgumentException si el cliente no está registrado.
     */
    fun seleccionarCliente(cliente: Cliente): Cliente

    /** Cliente seleccionado vigente, o `null` si no hay selección o el cliente ya no existe. */
    override fun clienteSeleccionado(): Cliente?
}

/**
 * Consulta de la agenda veterinaria (Fase 4), sin operaciones de escritura.
 *
 * Los cambios se observan mediante [revision], compartida con el resto de la sesión: cambia solo
 * después de confirmar una mutación efectiva. Las consultas son también los puntos de integración
 * previstos para una fase posterior de recordatorios: [cita] por identificador,
 * [programadasDesde] para las citas futuras y [citas] para detectar reprogramaciones y cancelaciones.
 */
interface ConsultaAgenda : ConsultaClientes {
    /** Todas las citas, en orden cronológico de inicio y luego por identificador. */
    fun citas(): List<Cita>

    fun cita(id: Long): Cita?

    /** Citas programadas cuyo inicio es posterior a [desde], en orden cronológico. */
    fun programadasDesde(desde: Instant): List<Cita>

    /**
     * Indica si `[inicio, inicio + duracion)` está libre de citas programadas, ignorando la cita
     * [excluir]. Es informativa: el registro y la reprogramación vuelven a comprobarlo en su transacción.
     */
    fun disponible(inicio: Instant, duracion: DuracionCita, excluir: Long? = null): Boolean
}

/**
 * Mutaciones de la agenda. Cada operación valida las reglas de `ReglasAgenda` y comprueba la
 * disponibilidad en la misma transacción (o sección crítica) en que escribe, de modo que dos
 * solicitudes concurrentes no pueden producir citas solapadas. Ante un rechazo lanzan
 * [cl.duoc.veterinariaapp.datos.RechazoCita] y no modifican datos.
 */
interface RepositorioAgenda : ConsultaAgenda {
    /** Registra una cita [cl.duoc.veterinariaapp.datos.EstadoCita.PROGRAMADA] y la devuelve con su identificador. */
    fun registrarCita(solicitud: SolicitudCita): Cita

    /** Cambia el inicio y la duración de una cita programada; conserva su identificador y sus demás datos. */
    fun reprogramarCita(id: Long, inicio: Instant, duracion: DuracionCita): Cita

    /** Marca como atendida una cita programada cuya hora de inicio ya llegó. */
    fun atenderCita(id: Long): Cita

    /** Cancela una cita programada; la cita se conserva y libera su intervalo. */
    fun cancelarCita(id: Long): Cita
}

internal data class InstantaneaClinica(
    val resumen: ResumenClinica,
    val clientes: List<Cliente>,
    val catalogo: CatalogoClinica,
    val carrito: EstadoCarrito,
    val pedidos: List<Pedido>
)
