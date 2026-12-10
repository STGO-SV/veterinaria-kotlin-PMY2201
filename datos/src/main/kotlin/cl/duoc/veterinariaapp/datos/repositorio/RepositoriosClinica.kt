package cl.duoc.veterinariaapp.datos.repositorio

import cl.duoc.veterinariaapp.datos.Cliente
import cl.duoc.veterinariaapp.datos.Importes
import cl.duoc.veterinariaapp.datos.ImportesLinea
import cl.duoc.veterinariaapp.datos.LineaPedido
import cl.duoc.veterinariaapp.datos.Pedido
import cl.duoc.veterinariaapp.datos.Producto
import cl.duoc.veterinariaapp.datos.ResumenClinica
import kotlinx.coroutines.flow.StateFlow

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

interface RepositorioRegistro : RepositorioPedidos {
    /** Consulta conjunta de clientes, carrito, cotización, historial y selección en una revisión coherente. */
    fun registro(): DatosRegistro
    fun registrarCliente(nombre: String?, telefono: String?, correo: String?, direccion: String?): Boolean
    fun clientesRegistrados(): List<Cliente>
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
    fun clienteSeleccionado(): Cliente?
}

internal data class InstantaneaClinica(
    val resumen: ResumenClinica,
    val clientes: List<Cliente>,
    val catalogo: CatalogoClinica,
    val carrito: EstadoCarrito,
    val pedidos: List<Pedido>
)
