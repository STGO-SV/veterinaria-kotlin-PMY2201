package cl.duoc.veterinariaapp

import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import cl.duoc.veterinariaapp.datos.Cliente
import cl.duoc.veterinariaapp.datos.Producto
import cl.duoc.veterinariaapp.datos.StockInsuficiente
import cl.duoc.veterinariaapp.datos.repositorio.DatosRegistro
import cl.duoc.veterinariaapp.datos.repositorio.EstadoCarrito
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioRegistro
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext

private const val DIGITOS_TELEFONO_CLIENTE = 9

internal data class FormularioCliente(
    val nombre: String = "",
    val correo: String = "",
    val telefono: String = "",
    val direccion: String = ""
)

/**
 * Estado de presentación del registro. Distingue:
 * - datos comerciales y selección compartida de cliente ([datos]), leídos del repositorio;
 * - estado de formulario ([formulario]), propio de esta pantalla;
 * - estado de operación, carga y errores ([confirmando], [aviso], [errorPendiente], [faseHistorial]).
 */
internal data class EstadoRegistro(
    val datos: DatosRegistro = DatosRegistro(emptyList(), EstadoCarrito(emptyList(), null, emptyMap()), emptyList()),
    val formulario: FormularioCliente = FormularioCliente(),
    val confirmando: Boolean = false,
    val aviso: Aviso? = null,
    val errorPendiente: Aviso? = null,
    val faseHistorial: FaseConsulta? = null
) {
    /** Selección compartida vigente. Pertenece al repositorio, no a esta instancia del ViewModel. */
    val clienteSeleccionado: Cliente? get() = datos.clienteSeleccionado
}

internal class RegistroViewModel(
    private val repositorio: RepositorioRegistro,
    scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate),
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val almacenamiento: CoroutineDispatcher = Dispatchers.IO,
    preparar: suspend () -> Unit = ::esperarLatenciaDeDemostracion
) : ViewModel(scope) {
    private val mutableEstado = MutableStateFlow(EstadoRegistro())
    val estado = mutableEstado.asStateFlow()

    /**
     * Serializa las operaciones y las lecturas por revisión de este ViewModel. Cada publicación
     * se basa en una lectura posterior a la anterior, por lo que un resultado antiguo no puede
     * reemplazar a uno más reciente.
     */
    private val publicacion = Mutex()

    private val historial = ConsultaVisible(viewModelScope, repositorio.revision, dispatcher, preparar, ::leerRegistro) {
        fase, datos -> mutableEstado.update { it.copy(faseHistorial = fase, datos = datos ?: it.datos) }
    }

    init {
        viewModelScope.launch {
            repositorio.revision.collect {
                try {
                    publicacion.withLock {
                        val datos = withContext(almacenamiento) { leerRegistro() }
                        mutableEstado.update { it.copy(datos = datos) }
                    }
                } catch (cancelacion: CancellationException) {
                    throw cancelacion
                } catch (_: Exception) {
                    mutableEstado.update { actual ->
                        if (actual.faseHistorial == FaseConsulta.CARGANDO) actual else actual.copy(faseHistorial = FaseConsulta.ERROR)
                    }
                }
            }
        }
    }

    fun mostrarHistorial(activo: Boolean) = historial.mostrar(activo)
    fun actualizarHistorial() = historial.actualizar()

    fun editarCliente(editar: (FormularioCliente) -> FormularioCliente) {
        mutableEstado.update { it.copy(formulario = editar(it.formulario)) }
    }

    fun editarTelefono(entrada: String) {
        val nacional = entrada.trimStart().removePrefix("(+56)").removePrefix("+56")
        val digitos = nacional.filter { it in '0'..'9' }
        if (digitos.length <= DIGITOS_TELEFONO_CLIENTE) editarCliente { it.copy(telefono = digitos) }
    }

    fun registrarCliente() {
        val (nombre, correo, telefono, direccion) = estado.value.formulario
        operar(R.string.error_correo) {
            if (telefono.isNotEmpty() && (telefono.length != DIGITOS_TELEFONO_CLIENTE || telefono.any { it !in '0'..'9' })) {
                Aviso(R.string.error_telefono_cliente, error = true)
            } else if (repositorio.registrarCliente(nombre, telefono, correo, direccion)) {
                Aviso(R.string.cliente_registrado)
            } else {
                Aviso(R.string.cliente_duplicado, error = true)
            }
        }
    }

    /** Actualiza la selección compartida; los demás componentes la reciben mediante la revisión del repositorio. */
    fun seleccionarCliente(cliente: Cliente) = operar(R.string.error_cliente) {
        repositorio.seleccionarCliente(cliente)
        null
    }

    fun agregarProducto(producto: Producto) = operar(R.string.error_cantidad, revisarCotizacion = true) {
        repositorio.agregarAlCarrito(producto, 1)
        Aviso(R.string.producto_agregado, argumento = producto.nombre)
    }

    fun modificarCantidad(producto: Producto, cantidad: String) = operar(R.string.error_cantidad, revisarCotizacion = true) {
        val unidades = requireNotNull(cantidad.trim().toIntOrNull())
        repositorio.modificarCantidad(producto, unidades)
        null
    }

    fun quitarProducto(producto: Producto) = operar(R.string.error_cantidad, revisarCotizacion = true) {
        repositorio.quitarDelCarrito(producto)
        null
    }

    fun vaciarCarrito() = operar(R.string.error_cantidad, revisarCotizacion = true) {
        repositorio.vaciarCarrito()
        null
    }

    fun confirmarPedido() {
        val actual = estado.value
        if (actual.confirmando || actual.datos.carrito.lineas.isEmpty()) return
        val cliente = actual.clienteSeleccionado
        if (cliente == null) {
            publicar(Aviso(R.string.error_cliente, error = true), actual.datos, revisarCotizacion = true)
            return
        }
        mutableEstado.update { it.copy(confirmando = true, aviso = null) }
        viewModelScope.launch {
            try {
                publicacion.withLock {
                    val (aviso, datos) = ejecutar(R.string.error_confirmacion) {
                        val pedido = repositorio.confirmarPedido(cliente)
                        Aviso(R.string.pedido_confirmado, argumento = pedido.idPedido)
                    }
                    publicar(aviso, datos, revisarCotizacion = true, finConfirmacion = true)
                }
            } finally {
                mutableEstado.update { it.copy(confirmando = false) }
            }
        }
    }

    fun reconocerError() = mutableEstado.update { it.copy(errorPendiente = null) }

    fun aceptarRegistroCliente() = mutableEstado.update {
        if (it.aviso?.recurso == R.string.cliente_registrado) it.copy(aviso = null) else it
    }

    fun limpiarAviso() = mutableEstado.update { it.copy(aviso = null) }

    private fun operar(@StringRes errorEntrada: Int, revisarCotizacion: Boolean = false, accion: () -> Aviso?) {
        if (estado.value.confirmando) return
        viewModelScope.launch {
            publicacion.withLock {
                val (aviso, datos) = ejecutar(errorEntrada, accion)
                publicar(aviso, datos, revisarCotizacion)
            }
        }
    }

    /**
     * Ejecuta la escritura y la lectura posterior en el dispatcher de almacenamiento. La lectura
     * ocurre después de que el repositorio confirma la escritura; si falla, se conservan los datos
     * publicados y se informa el error.
     */
    private suspend fun ejecutar(@StringRes errorEntrada: Int, accion: () -> Aviso?): Pair<Aviso?, DatosRegistro?> =
        withContext(almacenamiento) {
            val aviso = intentar(errorEntrada, accion)
            val datos = try {
                leerRegistro()
            } catch (cancelacion: CancellationException) {
                throw cancelacion
            } catch (_: Exception) {
                null
            }
            aviso to datos
        }

    private fun intentar(@StringRes errorEntrada: Int, accion: () -> Aviso?): Aviso? = try {
        accion()
    } catch (error: StockInsuficiente) {
        Aviso(R.string.error_stock, error = true, faltantes = error.faltantes)
    } catch (_: IllegalArgumentException) {
        Aviso(errorEntrada, error = true)
    } catch (_: ArithmeticException) {
        Aviso(R.string.error_importes, error = true)
    } catch (_: RuntimeException) {
        // Fallos del almacenamiento: la transacción se revirtió y no hubo cambios.
        Aviso(R.string.error_almacenamiento, error = true)
    }

    private fun publicar(aviso: Aviso?, leidos: DatosRegistro?, revisarCotizacion: Boolean, finConfirmacion: Boolean = false) {
        mutableEstado.update { previo ->
            val datos = leidos ?: previo.datos
            val error = when {
                aviso?.error == true -> aviso
                leidos == null -> Aviso(R.string.error_almacenamiento, error = true)
                revisarCotizacion && datos.carrito.lineas.isNotEmpty() && datos.carrito.importes == null ->
                    Aviso(R.string.error_importes, error = true)
                else -> previo.errorPendiente
            }
            previo.copy(
                datos = datos,
                aviso = aviso?.takeUnless { it.error },
                errorPendiente = error,
                confirmando = previo.confirmando && !finConfirmacion
            )
        }
    }

    private fun leerRegistro(): DatosRegistro {
        val datos = repositorio.registro()
        return datos.copy(pedidos = datos.pedidos.reversed())
    }
}
