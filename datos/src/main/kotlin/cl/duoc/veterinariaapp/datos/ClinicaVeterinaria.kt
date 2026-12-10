package cl.duoc.veterinariaapp.datos

import cl.duoc.veterinariaapp.datos.repositorio.CatalogoClinica
import cl.duoc.veterinariaapp.datos.repositorio.DatosRegistro
import cl.duoc.veterinariaapp.datos.repositorio.EstadoCarrito
import cl.duoc.veterinariaapp.datos.repositorio.InstantaneaClinica
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioCatalogo
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioRegistro
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioResumen
import cl.duoc.veterinariaapp.utilidades.correoValido
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneId

data class ResumenClinica(val totalClientes: Int, val totalPedidos: Int, val ultimoCliente: Cliente?)

/**
 * Implementación en memoria de los contratos de repositorio. Mantiene un carrito, la selección
 * de cliente y los registros de una sesión; cada operación usa el mismo monitor.
 *
 * Desde la Fase 2 de Semana 8 la aplicación usa el almacenamiento persistente; esta clase se
 * conserva como implementación de referencia y doble determinista para las pruebas.
 */
class ClinicaVeterinaria(
    productosIniciales: Map<Producto, Long> = catalogoInicial(),
    private val promocion: Promocion? = null,
    private val reloj: Clock = Clock.system(ZoneId.of("America/Santiago"))
) : RepositorioResumen, RepositorioRegistro, RepositorioCatalogo {
    private val clientes = Registro<Cliente>()
    private val catalogo = Registro<Producto>().apply { productosIniciales.keys.forEach(::registrar) }
    private val inventario = Inventario(productosIniciales)
    private val carrito = Carrito(inventario)
    private val pedidos = mutableListOf<Pedido>()
    private var seleccionado: Cliente? = null
    private val revisionMutable = MutableStateFlow(0L)
    override val revision: StateFlow<Long> = revisionMutable.asStateFlow()

    @Synchronized
    override fun registrarCliente(nombre: String?, telefono: String?, correo: String?, direccion: String?): Boolean {
        val correoValidado = requireNotNull(correoValido(correo)) { "El registro requiere un correo válido." }
        if (!clientes.registrar(Cliente(nombre, telefono, correoValidado, direccion))) return false
        publicarCambio()
        return true
    }

    @Synchronized
    override fun registrarProducto(producto: Producto, existencias: Long): Boolean {
        require(existencias >= 0) { "Las existencias iniciales no pueden ser negativas." }
        if (!catalogo.registrar(producto)) return false
        if (existencias > 0) inventario.reabastecer(producto, existencias)
        publicarCambio()
        return true
    }

    @Synchronized
    fun reabastecer(producto: Producto, cantidad: Long) {
        inventario.reabastecer(productoRegistrado(producto), cantidad)
        publicarCambio()
    }

    @Synchronized
    override fun clientesRegistrados(): List<Cliente> = clientes.listar()

    @Synchronized
    override fun buscarCliente(cliente: Cliente): Cliente? = clientes.buscar(cliente)

    @Synchronized
    fun productosRegistrados(): List<Producto> = catalogo.listar()

    @Synchronized
    fun existencias(): Map<Producto, Long> = inventario.consultar()

    @Synchronized
    override fun catalogo(): CatalogoClinica = CatalogoClinica(catalogo.listar(), inventario.consultar())

    @Synchronized
    fun lineasCarrito(): List<LineaPedido> = carrito.listar()

    @Synchronized
    override fun pedidosConfirmados(): List<Pedido> = pedidos.toList()

    @Synchronized
    override fun pedido(idPedido: String): Pedido? = pedidos.firstOrNull { it.idPedido == idPedido }

    @Synchronized
    override fun resumen(): ResumenClinica = ResumenClinica(clientes.total(), pedidos.size, clientes.ultimo())

    @Synchronized
    override fun registro(): DatosRegistro =
        DatosRegistro(clientesRegistrados(), carritoActual(), pedidosConfirmados(), seleccionado)

    @Synchronized
    internal fun instantanea(): InstantaneaClinica =
        InstantaneaClinica(resumen(), clientesRegistrados(), catalogo(), carritoActual(), pedidosConfirmados())

    @Synchronized
    override fun agregarAlCarrito(producto: Producto, cantidad: Int) {
        carrito.agregar(productoRegistrado(producto), cantidad)
        publicarCambio()
    }

    @Synchronized
    override fun modificarCantidad(producto: Producto, cantidad: Int) {
        if (carrito.modificarCantidad(producto, cantidad)) publicarCambio()
    }

    @Synchronized
    override fun quitarDelCarrito(producto: Producto): Boolean {
        if (!carrito.quitar(producto)) return false
        publicarCambio()
        return true
    }

    @Synchronized
    override fun vaciarCarrito() {
        if (carrito.vaciar()) publicarCambio()
    }

    @Synchronized
    override fun carritoActual(): EstadoCarrito = cotizarCarrito(carrito.listar(), LocalDate.now(reloj), promocion)

    @Synchronized
    override fun cotizar(): Importes =
        calcularTotal(carritoValido(), fecha = LocalDate.now(reloj), promocion = promocion)

    @Synchronized
    override fun confirmarPedido(cliente: Cliente): Pedido {
        val registrado = requireNotNull(clientes.buscar(cliente)) { "El pedido requiere un cliente registrado." }
        val lineas = carritoValido()
        val fecha = LocalDate.now(reloj)
        val (detalle, importes) = prepararPedido(lineas, fecha, promocion)
        val pedido = Pedido(identificadorPedido(numeroSiguientePedido(pedidos.size)), registrado, detalle, fecha, importes, tasaIva)
        inventario.consumir(lineas)
        pedidos.add(pedido)
        carrito.vaciar()
        publicarCambio()
        return pedido
    }

    @Synchronized
    override fun seleccionarCliente(cliente: Cliente): Cliente {
        val registrado = requireNotNull(clientes.buscar(cliente)) { "El cliente seleccionado no está registrado." }
        if (registrado !== seleccionado) {
            seleccionado = registrado
            publicarCambio()
        }
        return registrado
    }

    @Synchronized
    override fun clienteSeleccionado(): Cliente? = seleccionado

    // Todas las escrituras y la publicación de su revisión usan el monitor de esta sesión.
    private fun publicarCambio() {
        revisionMutable.value += 1
    }

    private fun productoRegistrado(producto: Producto): Producto =
        requireNotNull(catalogo.buscar(producto)) { "El producto no está registrado." }

    private fun carritoValido(): List<LineaPedido> {
        val lineas = carrito.listar()
        require(lineas.isNotEmpty()) { "El carrito está vacío." }
        check(lineas.all { catalogo.buscar(it.producto) === it.producto }) { "El carrito contiene fichas no vigentes." }
        return lineas
    }
}
