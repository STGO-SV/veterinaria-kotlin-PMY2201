package cl.duoc.veterinariaapp.datos

import cl.duoc.veterinariaapp.datos.repositorio.CatalogoClinica
import cl.duoc.veterinariaapp.datos.repositorio.DatosRegistro
import cl.duoc.veterinariaapp.datos.repositorio.EstadoCarrito
import cl.duoc.veterinariaapp.datos.repositorio.InstantaneaClinica
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioAgenda
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioCatalogo
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioRegistro
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioResumen
import cl.duoc.veterinariaapp.utilidades.correoValido
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

data class ResumenClinica(val totalClientes: Int, val totalPedidos: Int, val ultimoCliente: Cliente?)

/**
 * Implementación en memoria de los contratos de repositorio. Mantiene un carrito, la selección
 * de cliente y los registros de una sesión; cada operación usa el mismo monitor.
 *
 * Desde la Fase 2 de Semana 8 la aplicación usa el almacenamiento persistente; esta clase se
 * conserva como implementación de referencia y doble determinista para las pruebas. Desde la Fase 4
 * implementa también la agenda con las mismas reglas (`ReglasAgenda`) que la versión persistente.
 */
class ClinicaVeterinaria(
    productosIniciales: Map<Producto, Long> = catalogoInicial(),
    private val promocion: Promocion? = null,
    private val reloj: Clock = Clock.system(ZONA_CLINICA)
) : RepositorioResumen, RepositorioRegistro, RepositorioCatalogo, RepositorioAgenda {
    private val clientes = Registro<Cliente>()
    private val catalogo = Registro<Producto>().apply { productosIniciales.keys.forEach(::registrar) }
    private val inventario = Inventario(productosIniciales)
    private val carrito = Carrito(inventario)
    private val pedidos = mutableListOf<Pedido>()
    private var seleccionado: Cliente? = null
    private val citas = linkedMapOf<Long, Cita>()
    private var ultimaCita = 0L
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
    override fun cambiarEstadoPedido(idPedido: String, nuevo: EstadoPedido): CambioEstadoPedido {
        val indice = pedidos.indexOfFirst { it.idPedido == idPedido }
        require(indice >= 0) { "El pedido no existe." }
        val actual = pedidos[indice]
        exigirTransicionPedido(actual.estado, nuevo)
        if (nuevo == EstadoPedido.CANCELADO) {
            for ((producto, unidades) in unidadesPorProducto(actual.productos)) inventario.reabastecer(producto, unidades)
        }
        val pedido = actual.conEstado(nuevo)
        pedidos[indice] = pedido
        publicarCambio()
        return CambioEstadoPedido(pedido, actual.estado)
    }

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

    @Synchronized
    override fun citas(): List<Cita> = citas.values.sortedWith(compareBy({ it.inicio }, { it.id }))

    @Synchronized
    override fun cita(id: Long): Cita? = citas[id]

    @Synchronized
    override fun programadasDesde(desde: Instant): List<Cita> = programadasFuturas(citas.values, desde)

    @Synchronized
    override fun disponible(inicio: Instant, duracion: DuracionCita, excluir: Long?): Boolean =
        runCatching { exigirDisponibilidad(inicio, duracion, citas.values, excluir) }.isSuccess

    @Synchronized
    override fun registrarCita(solicitud: SolicitudCita): Cita {
        val valida = validarSolicitudCita(solicitud, reloj.instant())
        val cliente = clientes.buscar(valida.cliente) ?: throw RechazoCita(MotivoRechazoCita.CLIENTE_INEXISTENTE)
        exigirDisponibilidad(valida.inicio, valida.duracion, citas.values)
        val cita = Cita(
            ultimaCita + 1, cliente, valida.mascota, valida.motivo, valida.inicio, valida.duracion,
            EstadoCita.PROGRAMADA, valida.observaciones
        )
        ultimaCita = cita.id
        citas[cita.id] = cita
        publicarCambio()
        return cita
    }

    @Synchronized
    override fun reprogramarCita(id: Long, inicio: Instant, duracion: DuracionCita): Cita {
        val cita = prepararReprogramacion(exigirCita(citas[id]), inicio, duracion, reloj.instant())
        exigirDisponibilidad(cita.inicio, cita.duracion, citas.values, excluir = id)
        return guardarCita(cita)
    }

    @Synchronized
    override fun atenderCita(id: Long): Cita = guardarCita(prepararAtencion(exigirCita(citas[id]), reloj.instant()))

    @Synchronized
    override fun cancelarCita(id: Long): Cita = guardarCita(prepararCancelacion(exigirCita(citas[id])))

    private fun guardarCita(cita: Cita): Cita {
        if (citas.put(cita.id, cita) != cita) publicarCambio()
        return cita
    }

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
