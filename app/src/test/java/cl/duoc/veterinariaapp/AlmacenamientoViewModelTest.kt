package cl.duoc.veterinariaapp

import cl.duoc.veterinariaapp.datos.Cliente
import cl.duoc.veterinariaapp.datos.ClinicaVeterinaria
import cl.duoc.veterinariaapp.datos.Producto
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioCatalogo
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioRegistro
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.CoroutineContext

/**
 * Comportamiento de los ViewModels ante un almacenamiento asíncrono (hallazgos H2 y H3).
 * El hilo principal y el dispatcher de almacenamiento se simulan con colas independientes.
 */
class AlmacenamientoViewModelTest {
    private val principal = Cola("principal")
    private val almacenamiento = Cola("almacenamiento")
    private val scope = CoroutineScope(SupervisorJob() + principal)
    private val clinica = ClinicaVeterinaria()

    @After fun cerrar() = scope.cancel()

    @Test fun lasOperacionesDelRepositorioSeEjecutanEnElDispatcherDeAlmacenamiento() {
        val llamadas = mutableListOf<String>()
        val repositorio = object : RepositorioRegistro by clinica {
            override fun registro() = clinica.registro().also { llamadas += "registro@${Cola.actual}" }
            override fun registrarCliente(nombre: String?, telefono: String?, correo: String?, direccion: String?) =
                clinica.registrarCliente(nombre, telefono, correo, direccion).also { llamadas += "registrar@${Cola.actual}" }
        }
        val registro = RegistroViewModel(repositorio, scope, almacenamiento, almacenamiento)
        principal.ejecutar()
        assertTrue("Ninguna lectura en el hilo principal", llamadas.isEmpty())
        almacenamiento.ejecutar()
        principal.ejecutar()
        assertEquals(listOf("registro@almacenamiento"), llamadas)

        registro.editarCliente { FormularioCliente("Ana", "ana@example.cl") }
        registro.registrarCliente()
        principal.ejecutar()
        assertEquals(1, llamadas.size)
        assertTrue(registro.estado.value.datos.clientes.isEmpty())
        ejecutarTodo()
        assertTrue(llamadas.all { it.endsWith("@almacenamiento") })
        assertTrue(llamadas.contains("registrar@almacenamiento"))
        assertEquals("Ana", registro.estado.value.datos.clientes.single().nombre)
        assertEquals(R.string.cliente_registrado, registro.estado.value.aviso?.recurso)
    }

    @Test fun laSeleccionEsCompartidaEntreInstanciasYSobreviveAlViewModel() {
        clinica.registrarCliente("Ana", null, "ana@example.cl", null)
        clinica.registrarCliente("Bruno", null, "bruno@example.cl", null)
        val primero = RegistroViewModel(clinica, scope, almacenamiento, almacenamiento)
        val segundo = RegistroViewModel(clinica, scope, almacenamiento, almacenamiento)
        ejecutarTodo()
        assertNull(segundo.estado.value.clienteSeleccionado)

        primero.seleccionarCliente(Cliente(" BRUNO ", null, "BRUNO@example.cl", null))
        ejecutarTodo()
        val bruno = clinica.clientesRegistrados().last()
        assertSame(bruno, clinica.clienteSeleccionado())
        assertSame(bruno, primero.estado.value.clienteSeleccionado)
        assertSame(bruno, segundo.estado.value.clienteSeleccionado)

        val nuevo = RegistroViewModel(clinica, scope, almacenamiento, almacenamiento)
        ejecutarTodo()
        assertSame(bruno, nuevo.estado.value.clienteSeleccionado)

        nuevo.seleccionarCliente(Cliente("Otro", null, "otro@example.cl", null))
        ejecutarTodo()
        assertEquals(R.string.error_cliente, nuevo.estado.value.errorPendiente?.recurso)
        assertSame(bruno, primero.estado.value.clienteSeleccionado)
    }

    @Test fun unFalloDelAlmacenamientoSeInformaYConservaLosDatosPublicados() {
        var fallar = false
        val repositorio = object : RepositorioRegistro by clinica {
            override fun agregarAlCarrito(producto: Producto, cantidad: Int) {
                if (fallar) throw IllegalStateException("Fallo simulado del almacenamiento")
                clinica.agregarAlCarrito(producto, cantidad)
            }
            override fun registro() = if (fallar) throw RuntimeException("Lectura interrumpida") else clinica.registro()
        }
        val registro = RegistroViewModel(repositorio, scope, almacenamiento, almacenamiento)
        val producto = clinica.productosRegistrados().first()
        ejecutarTodo()
        registro.agregarProducto(producto)
        ejecutarTodo()
        val publicado = registro.estado.value.datos
        assertEquals(1, publicado.carrito.lineas.single().cantidad)

        fallar = true
        registro.agregarProducto(producto)
        ejecutarTodo()
        assertEquals(R.string.error_almacenamiento, registro.estado.value.errorPendiente?.recurso)
        assertSame(publicado, registro.estado.value.datos)
        assertEquals(1, clinica.lineasCarrito().single().cantidad)
        assertNull(registro.estado.value.aviso)
    }

    @Test fun unaConfirmacionFallidaConservaElCarritoYPermiteReintentar() {
        var fallos = 1
        val repositorio = object : RepositorioRegistro by clinica {
            override fun confirmarPedido(cliente: Cliente) =
                if (fallos-- > 0) throw IllegalStateException("Transacción revertida") else clinica.confirmarPedido(cliente)
        }
        val registro = RegistroViewModel(repositorio, scope, almacenamiento, almacenamiento)
        clinica.registrarCliente("Ana", null, "ana@example.cl", null)
        clinica.seleccionarCliente(clinica.clientesRegistrados().single())
        clinica.agregarAlCarrito(clinica.productosRegistrados().first(), 2)
        ejecutarTodo()

        registro.confirmarPedido()
        assertTrue(registro.estado.value.confirmando)
        ejecutarTodo()
        assertFalse(registro.estado.value.confirmando)
        assertEquals(R.string.error_almacenamiento, registro.estado.value.errorPendiente?.recurso)
        assertEquals(2, registro.estado.value.datos.carrito.lineas.single().cantidad)
        assertTrue(clinica.pedidosConfirmados().isEmpty())

        registro.reconocerError()
        registro.confirmarPedido()
        ejecutarTodo()
        assertEquals(R.string.pedido_confirmado, registro.estado.value.aviso?.recurso)
        assertEquals(1, clinica.pedidosConfirmados().size)
        assertTrue(registro.estado.value.datos.carrito.lineas.isEmpty())
    }

    @Test fun operacionesConsecutivasSePublicanEnOrdenSinPerderActualizaciones() {
        val registro = RegistroViewModel(clinica, scope, almacenamiento, almacenamiento)
        val consulta = ConsultaViewModel(clinica as RepositorioCatalogo, scope, almacenamiento, almacenamiento)
        ejecutarTodo()
        val producto = consulta.estado.value.catalogo.productos.first()
        repeat(3) { registro.agregarProducto(producto) }
        registro.modificarCantidad(producto, "5")
        registro.quitarProducto(producto)
        registro.agregarProducto(producto)
        principal.ejecutar()
        ejecutarTodo()
        assertEquals(1, registro.estado.value.datos.carrito.lineas.single().cantidad)
        assertEquals(clinica.registro(), registro.estado.value.datos.copy(pedidos = registro.estado.value.datos.pedidos.reversed()))
    }

    private fun ejecutarTodo() {
        while (principal.pendiente() || almacenamiento.pendiente()) {
            principal.ejecutar()
            almacenamiento.ejecutar()
        }
    }

    private class Cola(private val nombre: String) : CoroutineDispatcher() {
        private val pendientes = ArrayDeque<Runnable>()
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            pendientes.addLast(block)
        }
        fun pendiente() = pendientes.isNotEmpty()
        fun ejecutar() {
            while (pendientes.isNotEmpty()) {
                val anterior = actual
                actual = nombre
                try {
                    pendientes.removeFirst().run()
                } finally {
                    actual = anterior
                }
            }
        }

        companion object {
            var actual = "sin cola"
        }
    }
}
