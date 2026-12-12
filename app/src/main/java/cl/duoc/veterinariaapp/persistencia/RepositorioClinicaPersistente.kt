package cl.duoc.veterinariaapp.persistencia

import cl.duoc.veterinariaapp.datos.CambioEstadoPedido
import cl.duoc.veterinariaapp.datos.Cita
import cl.duoc.veterinariaapp.datos.Cliente
import cl.duoc.veterinariaapp.datos.DuracionCita
import cl.duoc.veterinariaapp.datos.EstadoCita
import cl.duoc.veterinariaapp.datos.EstadoPedido
import cl.duoc.veterinariaapp.datos.TransicionPedidoNoPermitida
import cl.duoc.veterinariaapp.datos.Importes
import cl.duoc.veterinariaapp.datos.LineaPedido
import cl.duoc.veterinariaapp.datos.MotivoRechazoCita
import cl.duoc.veterinariaapp.datos.Pedido
import cl.duoc.veterinariaapp.datos.Producto
import cl.duoc.veterinariaapp.datos.Promocion
import cl.duoc.veterinariaapp.datos.RechazoCita
import cl.duoc.veterinariaapp.datos.ResumenClinica
import cl.duoc.veterinariaapp.datos.SolicitudCita
import cl.duoc.veterinariaapp.datos.ZONA_CLINICA
import cl.duoc.veterinariaapp.datos.cantidadAgregada
import cl.duoc.veterinariaapp.datos.cotizarCarrito
import cl.duoc.veterinariaapp.datos.exigirCita
import cl.duoc.veterinariaapp.datos.exigirDisponibilidad
import cl.duoc.veterinariaapp.datos.exigirExistencias
import cl.duoc.veterinariaapp.datos.exigirTransicionPedido
import cl.duoc.veterinariaapp.datos.identificadorPedido
import cl.duoc.veterinariaapp.datos.numeroDePedido
import cl.duoc.veterinariaapp.datos.numeroSiguientePedido
import cl.duoc.veterinariaapp.datos.prepararAtencion
import cl.duoc.veterinariaapp.datos.prepararCancelacion
import cl.duoc.veterinariaapp.datos.prepararPedido
import cl.duoc.veterinariaapp.datos.prepararReprogramacion
import cl.duoc.veterinariaapp.datos.repositorio.CatalogoClinica
import cl.duoc.veterinariaapp.datos.repositorio.DatosRegistro
import cl.duoc.veterinariaapp.datos.repositorio.EstadoCarrito
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioAgenda
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioCatalogo
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioRegistro
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioResumen
import cl.duoc.veterinariaapp.datos.tasaIva
import cl.duoc.veterinariaapp.datos.unidadesPorProducto
import cl.duoc.veterinariaapp.datos.validarSolicitudCita
import cl.duoc.veterinariaapp.utilidades.claveIdentidad
import cl.duoc.veterinariaapp.utilidades.correoValido
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.util.concurrent.Callable

/**
 * Implementación persistente de los contratos de repositorio sobre Room y SQLite.
 *
 * Room es la única fuente de verdad: esta clase no conserva copias en memoria de los datos
 * comerciales. Las reglas de negocio proceden de `:datos` y son las mismas que usa
 * `ClinicaVeterinaria`.
 *
 * Concurrencia y transacciones:
 * - Cada operación compuesta se ejecuta en una única transacción de SQLite. Si una validación o una
 *   escritura falla, la transacción se revierte completa y la excepción se propaga al llamador.
 * - Las transacciones de escritura se serializan en la conexión principal de SQLite, por lo que las
 *   lecturas que fundamentan una escritura (existencias, carrito, número de pedido) no pueden quedar
 *   obsoletas antes de confirmarla.
 * - Los métodos son bloqueantes y Room los rechaza en el hilo principal.
 *
 * [revision] se incrementa solo después de confirmar una transacción con cambios efectivos; un
 * observador nunca recibe una revisión correspondiente a datos todavía no confirmados.
 *
 * Agenda (Fase 4): cada mutación lee la cita y las citas programadas que se solapan, aplica las
 * reglas de `ReglasAgenda` y escribe dentro de la misma transacción de escritura. Como SQLite
 * serializa esas transacciones, la comprobación de disponibilidad no puede quedar obsoleta antes de
 * la inserción o actualización: dos solicitudes concurrentes incompatibles no pueden confirmarse
 * ambas. El `UPDATE` exige además el estado leído, como segunda barrera ante una transición
 * concurrente. [reloj] determina "ahora" para las reglas temporales y es sustituible en las pruebas.
 */
internal class RepositorioClinicaPersistente(
    private val baseDatos: BaseDatosClinica,
    private val promocion: Promocion? = null,
    private val reloj: Clock = Clock.system(ZONA_CLINICA)
) : RepositorioResumen, RepositorioRegistro, RepositorioCatalogo, RepositorioAgenda {
    private val dao = baseDatos.clinica()
    private val revisionMutable = MutableStateFlow(0L)
    override val revision: StateFlow<Long> = revisionMutable.asStateFlow()

    override fun resumen(): ResumenClinica = leer {
        ResumenClinica(dao.totalClientes(), dao.totalPedidos(), dao.ultimoCliente()?.aDominio())
    }

    override fun catalogo(): CatalogoClinica = leer {
        val filas = dao.productos()
        val productos = filas.map { it.aDominio() }
        CatalogoClinica(productos, productos.zip(filas) { producto, fila -> producto to fila.existencias }.toMap())
    }

    override fun registrarProducto(producto: Producto, existencias: Long): Boolean {
        require(existencias >= 0) { "Las existencias iniciales no pueden ser negativas." }
        return escribir {
            val registrado = dao.insertarProducto(producto.aEntidad(existencias)) != -1L
            Escritura(registrado, cambio = registrado)
        }
    }

    override fun registro(): DatosRegistro = leer {
        val clientes = dao.clientes().associate { it.id to it.aDominio() }
        DatosRegistro(
            clientes.values.toList(),
            leerCarrito(),
            leerPedidos(clientes),
            dao.clienteSeleccionadoId()?.let(clientes::get)
        )
    }

    override fun registrarCliente(nombre: String?, telefono: String?, correo: String?, direccion: String?): Boolean {
        val correoValidado = requireNotNull(correoValido(correo)) { "El registro requiere un correo válido." }
        val cliente = Cliente(nombre, telefono, correoValidado, direccion)
        return escribir {
            val registrado = dao.insertarCliente(cliente.aEntidad()) != -1L
            Escritura(registrado, cambio = registrado)
        }
    }

    override fun clientesRegistrados(): List<Cliente> = leer { dao.clientes().map { it.aDominio() } }

    override fun buscarCliente(cliente: Cliente): Cliente? = leer { filaCliente(cliente)?.aDominio() }

    override fun carritoActual(): EstadoCarrito = leer { leerCarrito() }

    override fun agregarAlCarrito(producto: Producto, cantidad: Int) = escribir {
        val fila = requireNotNull(filaProducto(producto)) { "El producto no está registrado." }
        val anterior = dao.lineaCarrito(fila.id)
        val linea = LineaPedido(fila.aDominio(), cantidadAgregada(anterior?.cantidad ?: 0, cantidad))
        exigirExistencias(mapOf(linea.producto to linea.cantidad.toLong())) { fila.existencias }
        dao.guardarLineaCarrito(LineaCarritoEntidad(fila.id, linea.cantidad, anterior?.orden ?: dao.siguienteOrdenCarrito()))
        Escritura(Unit, cambio = true)
    }

    override fun modificarCantidad(producto: Producto, cantidad: Int) = escribir {
        val fila = filaProducto(producto)
        val anterior = requireNotNull(fila?.let { dao.lineaCarrito(it.id) }) { "El producto no está en el carrito." }
        val linea = LineaPedido(checkNotNull(fila).aDominio(), cantidad)
        exigirExistencias(mapOf(linea.producto to linea.cantidad.toLong())) { fila.existencias }
        val cambio = anterior.cantidad != cantidad
        if (cambio) dao.guardarLineaCarrito(anterior.copy(cantidad = cantidad))
        Escritura(Unit, cambio)
    }

    override fun quitarDelCarrito(producto: Producto): Boolean = escribir {
        val quitado = filaProducto(producto)?.let { dao.quitarLineaCarrito(it.id) > 0 } ?: false
        Escritura(quitado, cambio = quitado)
    }

    override fun vaciarCarrito() = escribir { Escritura(Unit, cambio = dao.vaciarCarrito() > 0) }

    override fun cotizar(): Importes = leer {
        prepararPedido(dao.lineasCarrito().map { it.aDominio() }, LocalDate.now(reloj), promocion).importes
    }

    /**
     * Confirma el carrito en una única transacción: valida el cliente, el carrito y las existencias,
     * aplica las reglas comerciales, registra el pedido con su desglose histórico, descuenta las
     * existencias y vacía el carrito. Ante cualquier fallo no queda ninguna modificación parcial y el
     * carrito se conserva.
     */
    override fun confirmarPedido(cliente: Cliente): Pedido = escribir {
        val filaCliente = requireNotNull(filaCliente(cliente)) { "El pedido requiere un cliente registrado." }
        val filas = dao.lineasCarrito()
        val lineas = filas.map { it.aDominio() }
        val fecha = LocalDate.now(reloj)
        val (detalle, importes) = prepararPedido(lineas, fecha, promocion)
        val porProducto = lineas.zip(filas) { linea, fila -> linea.producto to fila }.toMap()
        val requeridos = unidadesPorProducto(lineas)
        exigirExistencias(requeridos) { porProducto.getValue(it).existencias }

        val numero = numeroSiguientePedido(dao.totalPedidos())
        val pedidoId = dao.insertarPedido(entidadPedido(numero, filaCliente.id, fecha, tasaIva, importes))
        dao.insertarLineasPedido(detalle.mapIndexed { posicion, linea ->
            linea.aEntidad(pedidoId, posicion, filas[posicion].productoId)
        })
        for ((producto, unidades) in requeridos) {
            // La condición del UPDATE protege el invariante aunque la validación anterior se omitiera.
            check(dao.descontarExistencias(porProducto.getValue(producto).productoId, unidades) == 1) {
                "Las existencias cambiaron durante la confirmación."
            }
        }
        dao.vaciarCarrito()
        Escritura(
            Pedido.restaurar(identificadorPedido(numero), filaCliente.aDominio(), detalle, fecha, importes, tasaIva),
            cambio = true
        )
    }

    override fun pedidosConfirmados(): List<Pedido> = leer {
        leerPedidos(dao.clientes().associate { it.id to it.aDominio() })
    }

    /**
     * Lectura de un único pedido. Un identificador sin la forma canónica `PED-NNN` no se consulta y
     * se trata como pedido inexistente; los importes se leen tal como se registraron.
     */
    override fun pedido(idPedido: String): Pedido? {
        val numero = numeroDePedido(idPedido) ?: return null
        return leer {
            dao.pedidoPorNumero(numero)?.let { fila ->
                val cliente = checkNotNull(dao.clientePorId(fila.clienteId)) { "El pedido no tiene cliente." }
                fila.aDominio(cliente.aDominio(), dao.lineasDePedido(fila.id))
            }
        }
    }

    /**
     * Cambio de estado en una única transacción (Fase 5): lee el pedido, valida la transición, la
     * escribe exigiendo el estado leído y, al cancelar, repone las existencias de cada producto. Si
     * algo falla, la transacción se revierte completa.
     */
    override fun cambiarEstadoPedido(idPedido: String, nuevo: EstadoPedido): CambioEstadoPedido = escribir {
        val numero = requireNotNull(numeroDePedido(idPedido)) { "El pedido no existe." }
        val fila = requireNotNull(dao.pedidoPorNumero(numero)) { "El pedido no existe." }
        exigirTransicionPedido(fila.estado, nuevo)
        if (dao.actualizarEstadoPedido(fila.id, nuevo, fila.estado) != 1) throw TransicionPedidoNoPermitida(fila.estado, nuevo)
        val lineas = dao.lineasDePedido(fila.id)
        if (nuevo == EstadoPedido.CANCELADO) {
            for ((productoId, unidades) in lineas.groupBy { it.productoId }.mapValues { (_, l) -> l.sumOf { it.cantidad.toLong() } }) {
                check(dao.reponerExistencias(productoId, unidades) == 1) { "El producto del pedido no existe." }
            }
        }
        val cliente = checkNotNull(dao.clientePorId(fila.clienteId)) { "El pedido no tiene cliente." }
        Escritura(CambioEstadoPedido(fila.copy(estado = nuevo).aDominio(cliente.aDominio(), lineas), fila.estado), cambio = true)
    }

    override fun seleccionarCliente(cliente: Cliente): Cliente = escribir {
        val fila = requireNotNull(filaCliente(cliente)) { "El cliente seleccionado no está registrado." }
        val cambio = dao.clienteSeleccionadoId() != fila.id
        if (cambio) check(dao.seleccionarCliente(fila.id) == 1) { "La sesión compartida no está inicializada." }
        Escritura(fila.aDominio(), cambio)
    }

    override fun clienteSeleccionado(): Cliente? = leer {
        dao.clienteSeleccionadoId()?.let(dao::clientePorId)?.aDominio()
    }

    override fun citas(): List<Cita> = leer {
        val clientes = dao.clientes().associate { it.id to it.aDominio() }
        dao.citas().map { it.aDominio(clientes.getValue(it.clienteId)) }
    }

    override fun cita(id: Long): Cita? = leer { leerCita(id) }

    override fun programadasDesde(desde: Instant): List<Cita> = leer {
        val clientes = dao.clientes().associate { it.id to it.aDominio() }
        dao.citasPorEstadoDesde(EstadoCita.PROGRAMADA, desde.toEpochMilli()).map { it.aDominio(clientes.getValue(it.clienteId)) }
    }

    override fun disponible(inicio: Instant, duracion: DuracionCita, excluir: Long?): Boolean = leer {
        val fin = inicio.plus(duracion.duracion)
        dao.citasSolapadas(inicio.toEpochMilli(), fin.toEpochMilli(), excluir ?: SIN_EXCLUSION).isEmpty()
    }

    /**
     * Registra una cita en una única transacción: valida los datos, resuelve el cliente registrado,
     * comprueba que el intervalo esté libre e inserta la cita. Si algo falla no se inserta nada.
     */
    override fun registrarCita(solicitud: SolicitudCita): Cita = escribir {
        val valida = validarSolicitudCita(solicitud, reloj.instant())
        val filaCliente = filaCliente(valida.cliente) ?: throw RechazoCita(MotivoRechazoCita.CLIENTE_INEXISTENTE)
        exigirLibre(valida.inicio, valida.duracion, excluir = null)
        val id = dao.insertarCita(
            CitaEntidad(
                clienteId = filaCliente.id,
                mascota = valida.mascota,
                motivo = valida.motivo,
                inicio = valida.inicio.toEpochMilli(),
                duracionMinutos = valida.duracion.minutos,
                estado = EstadoCita.PROGRAMADA,
                observaciones = valida.observaciones
            )
        )
        Escritura(checkNotNull(leerCita(id)), cambio = true)
    }

    override fun reprogramarCita(id: Long, inicio: Instant, duracion: DuracionCita): Cita = escribir {
        val actual = exigirCita(leerCita(id))
        val cita = prepararReprogramacion(actual, inicio, duracion, reloj.instant())
        exigirLibre(cita.inicio, cita.duracion, excluir = id)
        confirmarCambio(actual, cita)
    }

    override fun atenderCita(id: Long): Cita = escribir {
        val actual = exigirCita(leerCita(id))
        confirmarCambio(actual, prepararAtencion(actual, reloj.instant()))
    }

    override fun cancelarCita(id: Long): Cita = escribir {
        val actual = exigirCita(leerCita(id))
        confirmarCambio(actual, prepararCancelacion(actual))
    }

    private fun leerCita(id: Long): Cita? = dao.cita(id)?.let { fila ->
        val cliente = checkNotNull(dao.clientePorId(fila.clienteId)) { "La cita no tiene cliente." }
        fila.aDominio(cliente.aDominio())
    }

    /**
     * La consulta SQL preselecciona, con el índice (`estado`, `inicio`), las citas programadas que se
     * solapan; la decisión final la toma la regla de dominio [exigirDisponibilidad] sobre esas filas.
     */
    private fun exigirLibre(inicio: Instant, duracion: DuracionCita, excluir: Long?) {
        val fin = inicio.plus(duracion.duracion)
        val candidatas = dao.citasSolapadas(inicio.toEpochMilli(), fin.toEpochMilli(), excluir ?: SIN_EXCLUSION)
        exigirDisponibilidad(inicio, duracion, candidatas.mapNotNull { it.id.let(::leerCita) }, excluir)
    }

    /** Escribe [nueva] si difiere de [actual], exigiendo que el estado no haya cambiado entretanto. */
    private fun confirmarCambio(actual: Cita, nueva: Cita): Escritura<Cita> {
        if (actual == nueva) return Escritura(actual, cambio = false)
        val filas = dao.actualizarCita(nueva.id, nueva.inicio.toEpochMilli(), nueva.duracion.minutos, nueva.estado, actual.estado)
        if (filas != 1) throw RechazoCita(MotivoRechazoCita.ESTADO_NO_PERMITIDO)
        return Escritura(nueva, cambio = true)
    }

    private fun leerCarrito(): EstadoCarrito =
        cotizarCarrito(dao.lineasCarrito().map { it.aDominio() }, LocalDate.now(reloj), promocion)

    private fun leerPedidos(clientes: Map<Long, Cliente>): List<Pedido> {
        val lineas = dao.lineasPedidos().groupBy { it.pedidoId }
        return dao.pedidos().map { pedido ->
            pedido.aDominio(clientes.getValue(pedido.clienteId), lineas[pedido.id].orEmpty())
        }
    }

    private fun filaProducto(producto: Producto): ProductoEntidad? =
        dao.producto(claveIdentidad(producto.nombre), producto.categoria)

    private fun filaCliente(cliente: Cliente): ClienteEntidad? =
        dao.cliente(claveIdentidad(cliente.nombre), claveIdentidad(cliente.correo))

    /** Lectura coherente: todas las consultas del bloque observan el mismo estado confirmado. */
    private fun <T> leer(bloque: () -> T): T = baseDatos.runInTransaction(Callable(bloque))

    /** Ejecuta [bloque] en una transacción y publica una revisión nueva tras confirmarla, si hubo cambios. */
    private fun <T> escribir(bloque: () -> Escritura<T>): T {
        val escritura = baseDatos.runInTransaction(Callable(bloque))
        if (escritura.cambio) revisionMutable.update { it + 1 }
        return escritura.resultado
    }

    private class Escritura<T>(val resultado: T, val cambio: Boolean)

    private companion object {
        /** Identificador que no corresponde a ninguna cita (las claves autogeneradas empiezan en 1). */
        const val SIN_EXCLUSION = 0L
    }
}
