package cl.duoc.veterinariaapp

import cl.duoc.veterinariaapp.datos.CategoriaProducto
import cl.duoc.veterinariaapp.datos.Cliente
import cl.duoc.veterinariaapp.datos.ClinicaVeterinaria
import cl.duoc.veterinariaapp.datos.Faltante
import cl.duoc.veterinariaapp.datos.Importes
import cl.duoc.veterinariaapp.datos.LineaPedido
import cl.duoc.veterinariaapp.datos.ResumenClinica
import cl.duoc.veterinariaapp.datos.repositorio.CatalogoClinica
import cl.duoc.veterinariaapp.datos.repositorio.DatosRegistro
import cl.duoc.veterinariaapp.datos.repositorio.EstadoCarrito
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioCatalogo
import cl.duoc.veterinariaapp.datos.repositorio.RepositorioRegistro
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import kotlin.coroutines.CoroutineContext

class PresentacionClinicaTest {
    private val cola = ColaPrincipal()
    private val scope = CoroutineScope(SupervisorJob() + cola)
    private val clinica = ClinicaVeterinaria()
    private lateinit var registro: RegistroViewModel
    private lateinit var inicio: MainViewModel
    private lateinit var consulta: ConsultaViewModel
    private val estado: EstadoRegistro get() = registro.estado.value

    @Before fun preparar() {
        registro = RegistroViewModel(clinica, scope, almacenamiento = cola)
        inicio = MainViewModel(clinica, scope, almacenamiento = cola)
        consulta = ConsultaViewModel(clinica, scope, almacenamiento = cola)
        cola.ejecutar()
    }

    @After fun cerrar() = scope.cancel()

    @Test fun resumenInicialVacio() {
        assertEquals(ResumenClinica(0, 0, null), inicio.estado.value.resumen)
        assertNull(estado.clienteSeleccionado)
        assertTrue(estado.datos.pedidos.isEmpty())
        assertTrue(estado.datos.carrito.lineas.isEmpty())
        assertNull(estado.datos.carrito.importes)
    }

    @Test fun usaElContratoInyectadoParaLeerYRegistrarClientes() {
        val prueba = object : RepositorioRegistro by ClinicaVeterinaria() {
            private var cliente: Cliente? = null

            override fun registro(): DatosRegistro = DatosRegistro(
                listOfNotNull(cliente), EstadoCarrito(emptyList(), null, emptyMap()), emptyList()
            )

            override fun registrarCliente(nombre: String?, telefono: String?, correo: String?, direccion: String?): Boolean {
                cliente = Cliente("Ficha del doble", telefono, correo, direccion)
                return true
            }
        }
        registro = RegistroViewModel(prueba, scope, almacenamiento = cola)
        cola.ejecutar()
        assertTrue(estado.datos.clientes.isEmpty())
        registrarAna()
        assertEquals("Ficha del doble", estado.datos.clientes.single().nombre)
        assertTrue(clinica.clientesRegistrados().isEmpty())
        assertEquals(R.string.cliente_registrado, estado.aviso?.recurso)
    }

    @Test fun registraYSeleccionaLaFichaDelDominio() {
        registrarAna()
        val cliente = clinica.clientesRegistrados().single()
        registro.seleccionarCliente(cliente)
        cola.ejecutar()
        assertEquals(1, inicio.estado.value.resumen.totalClientes)
        assertSame(cliente, inicio.estado.value.resumen.ultimoCliente)
        assertSame(cliente, estado.clienteSeleccionado)
        assertEquals("No informado", cliente.telefono)
        assertEquals("Retiro en clínica", cliente.direccion)
    }

    @Test fun duplicadoNoIncrementaNiCambiaAlUltimoCliente() {
        registrarAna()
        enviarCliente("Bruno", "bruno@example.cl", "", "")
        cola.ejecutar()
        val ultimo = inicio.estado.value.resumen.ultimoCliente
        enviarCliente(" ANA ", "ANA@example.cl", "987654321", "Otra calle")
        cola.ejecutar()
        assertEquals(R.string.cliente_duplicado, estado.errorPendiente?.recurso)
        assertEquals(2, inicio.estado.value.resumen.totalClientes)
        assertSame(ultimo, inicio.estado.value.resumen.ultimoCliente)
    }

    @Test fun rechazaTelefonosInvalidosYPermiteAceptarElRegistroValido() {
        for (telefono in listOf("inválido", "12345678", "9123456780", "91234567a")) {
            enviarCliente("Ana", "ana@example.cl", telefono, "")
            cola.ejecutar()
            assertEquals(R.string.error_telefono_cliente, estado.errorPendiente?.recurso)
            assertTrue(estado.datos.clientes.isEmpty())
            registro.reconocerError()
        }

        enviarCliente("Ana", "ana@example.cl", "912345678", "")
        cola.ejecutar()
        assertEquals("(+56) 9 1234 5678", estado.datos.clientes.single().telefono)
        assertEquals(R.string.cliente_registrado, estado.aviso?.recurso)
        registro.aceptarRegistroCliente()
        assertNull(estado.aviso)
        assertEquals(1, inicio.estado.value.resumen.totalClientes)
    }

    @Test fun catalogoEInventarioProcedenDelDominio() {
        assertEquals(clinica.productosRegistrados(), consulta.estado.value.catalogo.productos)
        assertEquals(clinica.existencias(), consulta.estado.value.catalogo.existencias)
        consulta.registrarProducto("Correa", CategoriaProducto.OTROS, "2500", "3")
        cola.ejecutar()
        val producto = clinica.productosRegistrados().last()
        assertEquals(R.string.producto_registrado, consulta.estado.value.aviso?.recurso)
        assertNull(consulta.estado.value.errorPendiente)
        assertSame(producto, consulta.estado.value.catalogo.productos.last())
        assertEquals(3L, consulta.estado.value.catalogo.existencias[producto])
        consulta.registrarProducto(" CORREA ", CategoriaProducto.OTROS, "1", "50")
        cola.ejecutar()
        assertEquals(R.string.producto_duplicado, consulta.estado.value.errorPendiente?.recurso)
        assertEquals(2_500L, consulta.estado.value.catalogo.productos.last().precio)
        assertEquals(3L, consulta.estado.value.catalogo.existencias[producto])
    }

    @Test fun rechazaEntradasInvalidasYConservaLosRegistros() {
        enviarCliente("Ana", "sin-arroba", "", "")
        cola.ejecutar()
        assertEquals(R.string.error_correo, estado.errorPendiente?.recurso)
        assertEquals(0, inicio.estado.value.resumen.totalClientes)
        assertNull(estado.aviso)
        val clienteRechazado = estado
        registro.reconocerError()
        assertEquals(clienteRechazado.copy(errorPendiente = null), estado)

        val productos = consulta.estado.value.catalogo.productos
        val existencias = consulta.estado.value.catalogo.existencias
        consulta.registrarProducto("Correa", CategoriaProducto.OTROS, "1.25", "3")
        cola.ejecutar()
        assertEquals(R.string.error_numeros_producto, consulta.estado.value.errorPendiente?.recurso)
        consulta.registrarProducto("Correa", CategoriaProducto.OTROS, "0", "-1")
        cola.ejecutar()
        assertEquals(R.string.error_producto, consulta.estado.value.errorPendiente?.recurso)
        assertEquals(productos, consulta.estado.value.catalogo.productos)
        assertEquals(existencias, consulta.estado.value.catalogo.existencias)
        assertEquals(0, inicio.estado.value.resumen.totalPedidos)
        assertNull(consulta.estado.value.aviso)
        val productoRechazado = consulta.estado.value
        consulta.reconocerError()
        assertEquals(productoRechazado.copy(errorPendiente = null), consulta.estado.value)
    }

    @Test fun modificarCantidadesActualizaCotizacionSinConsumirStock() {
        val producto = consulta.estado.value.catalogo.productos.first()
        val stock = consulta.estado.value.catalogo.existencias
        registro.agregarProducto(producto)
        cola.ejecutar()
        registro.modificarCantidad(producto, "4")
        cola.ejecutar()
        assertEquals(4, estado.datos.carrito.lineas.single().cantidad)
        assertEquals(clinica.cotizar(), estado.datos.carrito.importes)
        assertTrue(checkNotNull(estado.datos.carrito.importes).descuento > 0)
        registro.modificarCantidad(producto, "101")
        cola.ejecutar()
        assertEquals(R.string.error_cantidad, estado.errorPendiente?.recurso)
        assertEquals(4, estado.datos.carrito.lineas.single().cantidad)
        assertEquals(stock, consulta.estado.value.catalogo.existencias)
        assertEquals(0, inicio.estado.value.resumen.totalPedidos)
    }

    @Test fun confirmaYActualizaResumenCarritoYExistencias() {
        prepararCompra()
        val producto = estado.datos.carrito.lineas.single().producto
        val antes = consulta.estado.value.catalogo.existencias.getValue(producto)
        registro.confirmarPedido()
        assertTrue(estado.confirmando)
        cola.ejecutar()
        assertFalse(estado.confirmando)
        assertEquals(1, inicio.estado.value.resumen.totalPedidos)
        assertEquals(1, inicio.estado.value.resumen.totalClientes)
        assertEquals(R.string.pedido_confirmado, estado.aviso?.recurso)
        assertEquals(antes - 1, consulta.estado.value.catalogo.existencias[producto])
        assertTrue(estado.datos.carrito.lineas.isEmpty())
    }

    @Test fun cantidadEditadaSobreStockConservaCarritoCotizacionExistenciasYResumen() {
        prepararCompra()
        val producto = estado.datos.carrito.lineas.single().producto
        val stock = consulta.estado.value.catalogo.existencias
        val carrito = estado.datos.carrito.lineas
        val importes = estado.datos.carrito.importes
        val desglose = estado.datos.carrito.importesPorProducto
        val disponible = stock.getValue(producto)
        registro.modificarCantidad(producto, (disponible + 1).toString())
        cola.ejecutar()
        assertEquals(R.string.error_stock, estado.errorPendiente?.recurso)
        assertEquals(listOf(Faltante(producto, disponible, disponible + 1)), estado.errorPendiente?.faltantes)
        assertSame(producto, estado.errorPendiente?.faltantes?.single()?.producto)
        assertEquals(carrito, estado.datos.carrito.lineas)
        assertEquals(importes, estado.datos.carrito.importes)
        assertEquals(desglose, estado.datos.carrito.importesPorProducto)
        assertEquals(stock, consulta.estado.value.catalogo.existencias)
        assertEquals(0, inicio.estado.value.resumen.totalPedidos)

        val conError = estado
        registro.reconocerError()
        cola.ejecutar()
        assertEquals(conError.copy(errorPendiente = null), estado)
    }

    @Test fun desbordamientoSeInformaYPermiteRecuperarLaCotizacion() {
        consulta.registrarProducto("Precio extremo", CategoriaProducto.OTROS, Long.MAX_VALUE.toString(), "2")
        cola.ejecutar()
        val producto = consulta.estado.value.catalogo.productos.last()
        registro.agregarProducto(producto)
        cola.ejecutar()
        assertEquals(R.string.error_importes, estado.errorPendiente?.recurso)
        assertNull(estado.datos.carrito.importes)
        assertEquals(Long.MAX_VALUE, estado.datos.carrito.importesPorProducto[producto]?.subtotal)

        registro.reconocerError()
        registro.modificarCantidad(producto, "2")
        cola.ejecutar()
        assertEquals(R.string.error_importes, estado.errorPendiente?.recurso)
        assertNull(estado.datos.carrito.importesPorProducto[producto])
        assertEquals(2L, consulta.estado.value.catalogo.existencias[producto])
        assertEquals(0, inicio.estado.value.resumen.totalPedidos)

        registro.reconocerError()
        registro.quitarProducto(producto)
        cola.ejecutar()
        assertTrue(estado.datos.carrito.lineas.isEmpty())
        assertNull(estado.errorPendiente)
    }

    @Test fun confirmacionesRepetidasMientrasSeProcesaYTrasElExitoRegistranUnaVez() {
        prepararCompra()
        registro.confirmarPedido()
        registro.confirmarPedido()
        cola.ejecutar()
        registro.confirmarPedido()
        cola.ejecutar()
        assertEquals(1, clinica.pedidosConfirmados().size)
        assertEquals(1, inicio.estado.value.resumen.totalPedidos)
        assertEquals(R.string.pedido_confirmado, estado.aviso?.recurso)
    }

    @Test fun historialExponeLosPedidosRegistradosDelMasRecienteAlMasAntiguo() {
        prepararCompra()
        val cliente = checkNotNull(estado.clienteSeleccionado)
        val producto = estado.datos.carrito.lineas.single().producto
        registro.modificarCantidad(producto, "4")
        cola.ejecutar()
        registro.confirmarPedido()
        cola.ejecutar()

        val primero = estado.datos.pedidos.single()
        assertSame(clinica.pedidosConfirmados().single(), primero)
        assertEquals("PED-001", primero.idPedido)
        assertEquals(cliente.nombre, primero.cliente.nombre)
        assertEquals(cliente.correo, primero.cliente.correo)
        assertEquals(listOf(LineaPedido(producto, 4)), primero.productos)
        assertEquals(5_900L, primero.productos.single().producto.precio)
        assertEquals(Importes(23_600, 2_360, 4_036, 25_276), primero.importes)

        registro.agregarProducto(producto)
        cola.ejecutar()
        registro.modificarCantidad(producto, "2")
        cola.ejecutar()
        assertSame(primero, estado.datos.pedidos.single())
        registro.confirmarPedido()
        cola.ejecutar()

        assertEquals(listOf("PED-002", "PED-001"), estado.datos.pedidos.map { it.idPedido })
        assertSame(primero, estado.datos.pedidos.last())
        assertEquals(4, primero.productos.single().cantidad)
        assertEquals(Importes(23_600, 2_360, 4_036, 25_276), primero.importes)
        assertEquals(2, inicio.estado.value.resumen.totalPedidos)
    }

    @Test fun publicaEstadosContextualesYConservaLosDatosDuranteLaCarga() {
        val continuar = CompletableDeferred<Unit>()
        val consultas = mutableListOf<String>()
        inicio = MainViewModel(clinica, scope, cola, cola) {
            consultas += "resumen"
            continuar.await()
        }
        registro = RegistroViewModel(clinica, scope, cola, cola) {
            consultas += "historial"
            continuar.await()
        }
        registrarAna()
        assertNull(inicio.estado.value.fase)
        val resumen = inicio.estado.value.resumen
        inicio.mostrarResumen(true)
        inicio.mostrarResumen(true)
        inicio.actualizarResumen()
        cola.ejecutar()
        assertEquals(listOf("resumen"), consultas)
        assertEquals(FaseConsulta.CARGANDO, inicio.estado.value.fase)
        assertEquals(resumen, inicio.estado.value.resumen)

        inicio.mostrarResumen(false)
        registro.mostrarHistorial(true)
        cola.ejecutar()
        assertEquals(listOf("resumen", "historial"), consultas)
        assertNull(inicio.estado.value.fase)
        assertEquals(FaseConsulta.CARGANDO, estado.faseHistorial)
        assertTrue(estado.datos.pedidos.isEmpty())
        continuar.complete(Unit)
        cola.ejecutar()
        assertEquals(FaseConsulta.COMPLETADA, estado.faseHistorial)
        assertTrue(estado.datos.pedidos.isEmpty())
    }

    @Test fun informaUnErrorDeLecturaYRecuperaElResumenMedianteReintento() {
        var intentos = 0
        inicio = MainViewModel(clinica, scope, cola, cola) {
            if (++intentos == 1) error("Lectura interrumpida")
        }
        registrarAna()
        inicio.mostrarResumen(true)
        cola.ejecutar()
        assertEquals(FaseConsulta.ERROR, inicio.estado.value.fase)
        assertEquals("Ana", inicio.estado.value.resumen.ultimoCliente?.nombre)

        inicio.actualizarResumen()
        assertEquals(FaseConsulta.CARGANDO, inicio.estado.value.fase)
        cola.ejecutar()
        assertEquals(FaseConsulta.COMPLETADA, inicio.estado.value.fase)
        assertEquals(2, intentos)
        assertEquals("Ana", inicio.estado.value.resumen.ultimoCliente?.nombre)
    }

    @Test fun salirDeUnaSeccionCancelaLaLecturaYRetiraElIndicador() {
        val continuar = CompletableDeferred<Unit>()
        var cancelada = false
        inicio = MainViewModel(clinica, scope, cola, cola) {
            try {
                continuar.await()
            } finally {
                cancelada = !continuar.isCompleted
            }
        }
        inicio.mostrarResumen(true)
        cola.ejecutar()
        assertEquals(FaseConsulta.CARGANDO, inicio.estado.value.fase)
        inicio.mostrarResumen(false)
        cola.ejecutar()
        continuar.complete(Unit)
        assertTrue(cancelada)
        assertNull(inicio.estado.value.fase)
        assertEquals(0, inicio.estado.value.resumen.totalClientes)
    }

    @Test fun descartaHistorialAnteriorALaConfirmacionYRepiteLaLectura() {
        val colaLectura = ColaPrincipal()
        registro = RegistroViewModel(clinica, scope, colaLectura, cola) {}
        prepararCompra()
        val producto = estado.datos.carrito.lineas.single().producto
        val stock = consulta.estado.value.catalogo.existencias.getValue(producto)
        registro.mostrarHistorial(true)
        cola.ejecutar()
        registro.confirmarPedido()
        registro.confirmarPedido()
        colaLectura.ejecutar()
        cola.ejecutar()
        assertEquals(FaseConsulta.CARGANDO, estado.faseHistorial)
        assertEquals(1, inicio.estado.value.resumen.totalPedidos)
        assertEquals("PED-001", estado.datos.pedidos.single().idPedido)
        assertEquals(stock - 1, consulta.estado.value.catalogo.existencias[producto])
        assertTrue(estado.datos.carrito.lineas.isEmpty())

        colaLectura.ejecutar()
        cola.ejecutar()
        assertEquals(FaseConsulta.COMPLETADA, estado.faseHistorial)
        assertEquals("PED-001", estado.datos.pedidos.single().idPedido)
        assertEquals(stock - 1, consulta.estado.value.catalogo.existencias[producto])
    }

    @Test fun consultaCatalogoConUnDobleYConservaDatosAnteUnError() {
        val inventario = ClinicaVeterinaria()
        var fallar = false
        var lecturas = 0
        val repositorio = object : RepositorioCatalogo by inventario {
            override fun catalogo(): CatalogoClinica {
                lecturas++
                if (fallar) error("Catálogo interrumpido")
                return inventario.catalogo()
            }
        }
        consulta = ConsultaViewModel(repositorio, scope, cola, cola)
        cola.ejecutar()
        val inicial = consulta.estado.value.catalogo
        assertEquals(inventario.catalogo(), inicial)
        assertEquals(1, lecturas)
        fallar = true
        consulta.mostrarCatalogo(true)
        consulta.mostrarCatalogo(true)
        consulta.actualizarCatalogo()
        assertEquals(FaseConsulta.CARGANDO, consulta.estado.value.fase)
        cola.ejecutar()
        assertEquals(2, lecturas)
        assertEquals(FaseConsulta.ERROR, consulta.estado.value.fase)
        assertEquals(inicial, consulta.estado.value.catalogo)
        fallar = false
        consulta.actualizarCatalogo()
        cola.ejecutar()
        assertEquals(3, lecturas)
        assertEquals(FaseConsulta.COMPLETADA, consulta.estado.value.fase)
        assertEquals(inicial, consulta.estado.value.catalogo)

        consulta.mostrarCatalogo(false)
        consulta.mostrarCatalogo(true)
        cola.ejecutar()
        consulta.mostrarCatalogo(false)
        assertEquals(4, lecturas)
        val producto = inicial.productos.first()
        inventario.reabastecer(producto, 1)
        cola.ejecutar()
        assertEquals(5, lecturas)
        assertEquals(inicial.existencias.getValue(producto) + 1, consulta.estado.value.catalogo.existencias[producto])
        assertNull(consulta.estado.value.fase)
    }

    @Test fun cambiosConsecutivosConvergenDespuesDeUnaCompraYUnRechazo() {
        val producto = consulta.estado.value.catalogo.productos.first()
        val existencias = consulta.estado.value.catalogo.existencias.getValue(producto)
        registro.editarCliente { FormularioCliente("Ana", "ana@example.cl") }
        registro.editarTelefono("(+56) 9 1234 5678")
        registro.registrarCliente()
        cola.ejecutar()
        val cliente = estado.datos.clientes.single()
        assertSame(cliente, inicio.estado.value.resumen.ultimoCliente)
        assertEquals("912345678", estado.formulario.telefono)
        assertEquals("(+56) 9 1234 5678", cliente.telefono)
        registro.seleccionarCliente(cliente)
        registro.agregarProducto(producto)
        registro.modificarCantidad(producto, "4")
        cola.ejecutar()
        val cotizacion = estado.datos.carrito.importes
        val revision = clinica.revision.value

        registro.modificarCantidad(producto, (existencias + 1).toString())
        cola.ejecutar()
        assertEquals(R.string.error_stock, estado.errorPendiente?.recurso)
        assertEquals(revision, clinica.revision.value)
        assertEquals(cotizacion, estado.datos.carrito.importes)
        assertEquals(existencias, consulta.estado.value.catalogo.existencias[producto])
        assertEquals(0, inicio.estado.value.resumen.totalPedidos)
        registro.reconocerError()
        registro.confirmarPedido()
        cola.ejecutar()

        assertEquals(revision + 1, clinica.revision.value)
        assertEquals(1, inicio.estado.value.resumen.totalPedidos)
        assertEquals(existencias - 4, consulta.estado.value.catalogo.existencias[producto])
        assertTrue(estado.datos.carrito.lineas.isEmpty())
        val pedido = estado.datos.pedidos.single()
        assertSame(cliente, pedido.cliente)
        assertEquals(cotizacion, pedido.importes)
        assertEquals(2_360L, pedido.detalle.single().importes.descuento)
    }

    private fun enviarCliente(nombre: String, correo: String, telefono: String, direccion: String) {
        registro.editarCliente { FormularioCliente(nombre, correo, telefono, direccion) }
        registro.registrarCliente()
    }

    private fun registrarAna() {
        enviarCliente("Ana", "ana@example.cl", "", "")
        cola.ejecutar()
    }

    private fun prepararCompra() {
        registrarAna()
        registro.seleccionarCliente(estado.datos.clientes.single())
        registro.agregarProducto(consulta.estado.value.catalogo.productos.first())
        cola.ejecutar()
    }

    private class ColaPrincipal : CoroutineDispatcher() {
        private val pendientes = ArrayDeque<Runnable>()
        override fun dispatch(context: CoroutineContext, block: Runnable) {
            pendientes.addLast(block)
        }
        fun ejecutar() {
            while (pendientes.isNotEmpty()) pendientes.removeFirst().run()
        }
    }
}
