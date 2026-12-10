package cl.duoc.veterinariaapp.persistencia

import android.database.sqlite.SQLiteConstraintException
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cl.duoc.veterinariaapp.ConsultaViewModel
import cl.duoc.veterinariaapp.DependenciasClinica
import cl.duoc.veterinariaapp.FormularioCliente
import cl.duoc.veterinariaapp.MainViewModel
import cl.duoc.veterinariaapp.RegistroViewModel
import cl.duoc.veterinariaapp.abrirRepositorio
import cl.duoc.veterinariaapp.contextoAplicacion
import cl.duoc.veterinariaapp.datos.CategoriaProducto
import cl.duoc.veterinariaapp.datos.Cliente
import cl.duoc.veterinariaapp.datos.Importes
import cl.duoc.veterinariaapp.datos.Producto
import cl.duoc.veterinariaapp.datos.StockInsuficiente
import cl.duoc.veterinariaapp.datos.catalogoInicial
import cl.duoc.veterinariaapp.eliminarBase
import cl.duoc.veterinariaapp.huella
import cl.duoc.veterinariaapp.nombreBaseDePrueba
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.GlobalScope
import kotlinx.coroutines.launch
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

/**
 * Pruebas de integración P01 a P18 sobre Room real. Cada caso usa un archivo SQLite propio en
 * disco, con datos ficticios, y lo elimina al terminar.
 */
@RunWith(AndroidJUnit4::class)
class PersistenciaRoomTest {
    private val nombre = nombreBaseDePrueba()
    private val abiertas = mutableListOf<BaseDatosClinica>()
    private val antiparasitario = catalogoInicial().keys.first()

    @After fun limpiar() {
        abiertas.forEach { it.close() }
        eliminarBase(nombre)
    }

    private fun abrir(): RepositorioClinicaPersistente {
        val (baseDatos, repositorio) = abrirRepositorio(nombre)
        abiertas += baseDatos
        return repositorio
    }

    private fun reabrir(): RepositorioClinicaPersistente {
        abiertas.forEach { it.close() }
        abiertas.clear()
        return abrir()
    }

    private fun sql(): androidx.sqlite.db.SupportSQLiteDatabase = abiertas.last().openHelper.writableDatabase

    private fun contar(tabla: String): Long = sql().query("SELECT COUNT(*) FROM $tabla").use {
        it.moveToFirst()
        it.getLong(0)
    }

    private fun prepararCompra(repositorio: RepositorioClinicaPersistente, cantidad: Int = 4): Cliente {
        assertTrue(repositorio.registrarCliente("Ana de prueba", "912345678", "ana@example.cl", "Calle Ficticia 1"))
        val cliente = repositorio.seleccionarCliente(Cliente("Ana de prueba", null, "ana@example.cl", null))
        repositorio.agregarAlCarrito(antiparasitario, cantidad)
        return cliente
    }

    @Test fun p01InicializaLaBaseConElCatalogoInicial() {
        val repositorio = abrir()
        val catalogo = repositorio.catalogo()
        val esperado = catalogoInicial()
        assertEquals(esperado.keys.toList(), catalogo.productos)
        assertEquals(esperado.keys.map { it.precio }, catalogo.productos.map { it.precio })
        assertEquals(esperado.keys.map { it.nombre }, catalogo.productos.map { it.nombre })
        assertEquals(esperado, catalogo.existencias)
        assertTrue(repositorio.clientesRegistrados().isEmpty())
        assertTrue(repositorio.pedidosConfirmados().isEmpty())
        assertTrue(repositorio.carritoActual().lineas.isEmpty())
        assertNull(repositorio.clienteSeleccionado())
        assertEquals(1L, contar("sesion"))
        assertEquals(0L, repositorio.revision.value)
    }

    @Test fun p02InicializacionRepetidaYConcurrenteNoDuplicaNiRestablece() {
        // Primer acceso simultáneo desde varios hilos y varias instancias sobre un archivo nuevo.
        val inicio = CountDownLatch(1)
        val ejecutor = Executors.newFixedThreadPool(6)
        val instancias = List(3) { abrir() }
        val tareas = List(6) { indice ->
            ejecutor.submit<Int> {
                inicio.await()
                instancias[indice % instancias.size].catalogo().productos.size
            }
        }
        inicio.countDown()
        assertTrue(tareas.all { it.get(30, TimeUnit.SECONDS) == 5 })
        ejecutor.shutdown()
        assertEquals(5L, contar("productos"))
        assertEquals(1L, contar("sesion"))

        var repositorio = reabrir()
        prepararCompra(repositorio)
        repositorio.confirmarPedido(repositorio.clientesRegistrados().single())
        assertTrue(repositorio.registrarProducto(Producto("Correa de prueba", 2_500, CategoriaProducto.OTROS), 3))
        val antes = repositorio.catalogo()
        repeat(3) { repositorio = reabrir() }
        assertEquals(antes, repositorio.catalogo())
        assertEquals(6, repositorio.catalogo().productos.size)
        assertEquals(6L, repositorio.catalogo().existencias[antiparasitario])
        assertEquals(1, repositorio.clientesRegistrados().size)
        assertEquals(1, repositorio.pedidosConfirmados().size)
    }

    @Test fun p02BaseExistenteConCatalogoVacioNoSeReinicializa() {
        abrir().catalogo()
        sql().execSQL("DELETE FROM productos")
        assertTrue(reabrir().catalogo().productos.isEmpty())
        assertTrue(reabrir().catalogo().productos.isEmpty())
    }

    @Test fun p03RegistraYRecuperaProductosConIdentificadorEstable() {
        val repositorio = abrir()
        val correa = Producto("Correa de prueba", 2_500, CategoriaProducto.OTROS)
        assertTrue(repositorio.registrarProducto(correa, 3))
        assertTrue(repositorio.registrarProducto(Producto("Sin existencias", 900, CategoriaProducto.JUGUETES), 0))
        val id = abiertas.last().clinica().producto("correa de prueba", CategoriaProducto.OTROS)!!.id

        val reabierto = reabrir()
        val catalogo = reabierto.catalogo()
        assertEquals(7, catalogo.productos.size)
        assertEquals(correa, catalogo.productos[5])
        assertEquals(2_500L, catalogo.productos[5].precio)
        assertEquals(3L, catalogo.existencias[correa])
        assertEquals(0L, catalogo.existencias[Producto("Sin existencias", 1, CategoriaProducto.JUGUETES)])
        assertEquals(id, abiertas.last().clinica().producto("correa de prueba", CategoriaProducto.OTROS)!!.id)
        assertThrows(IllegalArgumentException::class.java) { reabierto.registrarProducto(Producto("Negativo", 1, CategoriaProducto.OTROS), -1) }
    }

    @Test fun p04RegistraYRecuperaClientesNormalizados() {
        val repositorio = abrir()
        assertTrue(repositorio.registrarCliente(" Ana de prueba ", "912345678", " ana@example.cl ", null))
        assertTrue(repositorio.registrarCliente("Bruno de prueba", null, "bruno@example.cl", "Pasaje Ficticio 2"))
        assertThrows(IllegalArgumentException::class.java) { repositorio.registrarCliente("Sin correo", null, "inválido", null) }
        val ids = abiertas.last().clinica().clientes().map { it.id }

        val reabierto = reabrir()
        val (ana, bruno) = reabierto.clientesRegistrados()
        assertEquals(listOf("Ana de prueba", "(+56) 9 1234 5678", "ana@example.cl", "Retiro en clínica"),
            listOf(ana.nombre, ana.telefono, ana.correo, ana.direccion))
        assertEquals(listOf("Bruno de prueba", "No informado", "bruno@example.cl", "Pasaje Ficticio 2"),
            listOf(bruno.nombre, bruno.telefono, bruno.correo, bruno.direccion))
        assertEquals(bruno, reabierto.resumen().ultimoCliente)
        assertEquals(2, reabierto.resumen().totalClientes)
        assertEquals(ids, abiertas.last().clinica().clientes().map { it.id })
        assertEquals(ana, reabierto.buscarCliente(Cliente("ANA DE PRUEBA", null, "ANA@example.cl", null)))
    }

    @Test fun p05RechazaIdentidadesDuplicadasConLasReglasExistentes() {
        val repositorio = abrir()
        assertTrue(repositorio.registrarCliente("Ana de prueba", null, "ana@example.cl", null))
        val revision = repositorio.revision.value
        assertFalse(repositorio.registrarCliente(" ANA   DE PRUEBA ", "912345678", "ANA@EXAMPLE.CL", "Otra"))
        assertTrue(repositorio.registrarCliente("Ana de prueba", null, "otra@example.cl", null))
        assertFalse(repositorio.registrarProducto(Producto(" antiparasitario (GATOS Y PERROS) ", 1, antiparasitario.categoria), 99))
        assertTrue(repositorio.registrarProducto(Producto(antiparasitario.nombre, 1, CategoriaProducto.OTROS), 1))
        assertEquals(revision + 2, repositorio.revision.value)
        assertEquals("No informado", repositorio.clientesRegistrados().first().telefono)
        assertEquals(10L, repositorio.catalogo().existencias[antiparasitario])
        assertEquals(5_900L, repositorio.catalogo().productos.first().precio)
        // La restricción de unicidad también protege la tabla frente a inserciones directas.
        val dao = abiertas.last().clinica()
        assertThrows(SQLiteConstraintException::class.java) {
            sql().execSQL(
                "INSERT INTO clientes(nombre, telefono, correo, direccion, clave_nombre, clave_correo) " +
                    "VALUES ('x', 'x', 'x', 'x', 'ana de prueba', 'ana@example.cl')"
            )
        }
        assertEquals(2, dao.clientes().size)
    }

    @Test fun p06ConservaElCarritoPendienteYSuCotizacion() {
        val repositorio = abrir()
        val (_, alimento, _, pelota) = catalogoInicial().keys.toList()
        repositorio.agregarAlCarrito(pelota, 2)
        repositorio.agregarAlCarrito(alimento, 1)
        repositorio.agregarAlCarrito(pelota, 3)
        repositorio.modificarCantidad(alimento, 4)
        val antes = repositorio.carritoActual()

        val reabierto = reabrir()
        val carrito = reabierto.carritoActual()
        assertEquals(listOf(pelota to 5, alimento to 4), carrito.lineas.map { it.producto to it.cantidad })
        assertEquals(antes, carrito)
        assertEquals(reabierto.cotizar(), carrito.importes)
        assertTrue(reabierto.quitarDelCarrito(pelota))
        reabierto.vaciarCarrito()
        assertTrue(reabrir().carritoActual().lineas.isEmpty())
    }

    @Test fun p07RecuperaYValidaLaSeleccionDeCliente() {
        val repositorio = abrir()
        repositorio.registrarCliente("Ana de prueba", null, "ana@example.cl", null)
        repositorio.registrarCliente("Bruno de prueba", null, "bruno@example.cl", null)
        val bruno = repositorio.seleccionarCliente(Cliente(" BRUNO DE PRUEBA ", null, "bruno@example.cl", null))
        assertThrows(IllegalArgumentException::class.java) {
            repositorio.seleccionarCliente(Cliente("No registrado", null, "nadie@example.cl", null))
        }

        val reabierto = reabrir()
        assertEquals(bruno, reabierto.clienteSeleccionado())
        assertEquals(bruno, reabierto.registro().clienteSeleccionado)
        assertEquals("Bruno de prueba", reabierto.clienteSeleccionado()?.nombre)
        // Si el cliente dejara de existir, la selección deja de ser válida.
        sql().execSQL("DELETE FROM clientes WHERE clave_correo = 'bruno@example.cl'")
        assertNull(reabierto.clienteSeleccionado())
        assertNull(reabierto.registro().clienteSeleccionado)
        sql().query("SELECT cliente_seleccionado_id FROM sesion").use {
            assertTrue(it.moveToFirst())
            assertTrue("La clave foránea anula la selección", it.isNull(0))
        }
    }

    @Test fun p08p09p10ConfirmaDeFormaTransaccionalYConservaElHistorico() {
        val repositorio = abrir()
        val cliente = prepararCompra(repositorio)
        val pelota = catalogoInicial().keys.toList()[3]
        repositorio.agregarAlCarrito(pelota, 2)
        val cotizacion = repositorio.cotizar()
        val revision = repositorio.revision.value

        val pedido = repositorio.confirmarPedido(cliente)
        assertEquals(revision + 1, repositorio.revision.value)
        assertEquals("PED-001", pedido.idPedido)
        assertEquals(cotizacion, pedido.importes)
        assertEquals(Importes(27_600, 2_360, 4_796, 30_036), pedido.importes)
        assertTrue(repositorio.carritoActual().lineas.isEmpty())
        // P09: existencias descontadas una sola vez y coherentes con las líneas registradas.
        val existencias = repositorio.catalogo().existencias
        assertEquals(6L, existencias[antiparasitario])
        assertEquals(13L, existencias[pelota])
        assertEquals(catalogoInicial().values.sum() - 6, existencias.values.sum())

        // P10: líneas, importes y condiciones recuperados tras reabrir.
        val reabierto = reabrir()
        val historico = reabierto.pedidosConfirmados().single()
        assertEquals(pedido.huella(), historico.huella())
        assertEquals(listOf(4, 2), historico.detalle.map { it.linea.cantidad })
        assertEquals(listOf(2_360L, 0L), historico.detalle.map { it.importes.descuento })
        assertEquals(cliente, historico.cliente)
        assertEquals(1, reabierto.resumen().totalPedidos)
        sql().query("SELECT tasa_iva, subtotal, descuento, impuesto, total FROM pedidos").use {
            it.moveToFirst()
            assertEquals("0.19", it.getString(0))
            assertEquals(listOf(27_600L, 2_360L, 4_796L, 30_036L), (1..4).map(it::getLong))
        }
        assertEquals(2L, contar("lineas_pedido"))
    }

    @Test fun p11p12RechazaExistenciasInsuficientesYConservaElEstado() {
        val repositorio = abrir()
        val cliente = prepararCompra(repositorio, cantidad = 10)
        val revision = repositorio.revision.value
        val antes = repositorio.huella()
        val catalogo = repositorio.catalogo()

        val alAgregar = assertThrows(StockInsuficiente::class.java) { repositorio.agregarAlCarrito(antiparasitario, 1) }
        assertEquals(10L, alAgregar.faltantes.single().disponible)
        assertThrows(StockInsuficiente::class.java) { repositorio.modificarCantidad(antiparasitario, 11) }
        assertFalse(repositorio.registrarCliente("ana de prueba", null, "ANA@example.cl", null))
        assertThrows(IllegalArgumentException::class.java) { repositorio.confirmarPedido(Cliente("Otro", null, "otro@example.cl", null)) }
        // Otro escritor reduce las existencias después de armar el carrito.
        sql().execSQL("UPDATE productos SET existencias = 7 WHERE clave_nombre = 'antiparasitario (gatos y perros)'")
        val alConfirmar = assertThrows(StockInsuficiente::class.java) { repositorio.confirmarPedido(cliente) }
        assertEquals(listOf(7L to 10L), alConfirmar.faltantes.map { it.disponible to it.requerido })

        assertEquals(antes, repositorio.huella())
        assertEquals(revision, repositorio.revision.value)
        assertEquals(catalogo.productos, repositorio.catalogo().productos)
        assertEquals(7L, repositorio.catalogo().existencias[antiparasitario])
        assertEquals(0L, contar("pedidos"))
        assertEquals(0L, contar("lineas_pedido"))
        repositorio.vaciarCarrito()
        assertThrows(IllegalArgumentException::class.java) { repositorio.confirmarPedido(cliente) }
        assertEquals(0L, contar("pedidos"))
    }

    @Test fun p13ConfirmacionesYAgregadosConcurrentesNoExcedenLasExistencias() {
        val repositorio = abrir()
        val comedero = catalogoInicial().keys.last()
        assertTrue(repositorio.registrarCliente("Ana de prueba", null, "ana@example.cl", null))
        val cliente = repositorio.clientesRegistrados().single()

        val agregados = concurrente(10) { repositorio.agregarAlCarrito(comedero, 1) }
        assertEquals(6, agregados.count { it == null })
        assertTrue(agregados.filterNotNull().all { it is StockInsuficiente })
        assertEquals(6, repositorio.carritoActual().lineas.single().cantidad)

        val confirmaciones = concurrente(8) { repositorio.confirmarPedido(cliente) }
        assertEquals(1, confirmaciones.count { it == null })
        assertTrue(confirmaciones.filterNotNull().all { it is IllegalArgumentException })
        assertEquals(1, repositorio.pedidosConfirmados().size)
        assertEquals(0L, repositorio.catalogo().existencias[comedero])
        assertEquals(1L, contar("pedidos"))
        assertTrue(repositorio.carritoActual().lineas.isEmpty())
    }

    /** Ejecuta [hilos] llamadas simultáneas; devuelve `null` por cada éxito o la excepción producida. */
    private fun concurrente(hilos: Int, operacion: () -> Unit): List<Throwable?> {
        val inicio = CountDownLatch(1)
        val ejecutor = Executors.newFixedThreadPool(hilos)
        try {
            val tareas = List(hilos) {
                ejecutor.submit<Throwable?> {
                    inicio.await()
                    runCatching(operacion).exceptionOrNull()
                }
            }
            inicio.countDown()
            return tareas.map { it.get(30, TimeUnit.SECONDS) }
        } finally {
            ejecutor.shutdown()
        }
    }

    @Test fun p14RecuperaTodosLosDatosAlCerrarYReabrirElArchivo() {
        val repositorio = abrir()
        val cliente = prepararCompra(repositorio, cantidad = 2)
        repositorio.confirmarPedido(cliente)
        repositorio.agregarAlCarrito(antiparasitario, 3)
        repositorio.registrarProducto(Producto("Correa de prueba", 2_500, CategoriaProducto.OTROS), 4)
        val antes = repositorio.huella()
        val catalogo = repositorio.catalogo()
        val ruta = contextoAplicacion.getDatabasePath(nombre)
        assertTrue(ruta.isFile && ruta.length() > 0)

        val reabierto = reabrir()
        assertEquals(antes, reabierto.huella())
        assertEquals(catalogo, reabierto.catalogo())
        assertEquals(0L, reabierto.revision.value)
    }

    @Test fun p15ConservaExistenciasYPedidosAlReinicializarElGrafo() {
        abrir().catalogo()
        reabrir()
        abiertas.forEach { it.close() }
        abiertas.clear()

        var grafo = DependenciasClinica.persistentes(contextoAplicacion, nombre)
        var modelos = Modelos(grafo)
        modelos.ejecutar {
            registro.editarCliente { FormularioCliente("Ana de prueba", "ana@example.cl") }
            registro.registrarCliente()
        }
        modelos.esperar { registro.estado.value.datos.clientes.size == 1 }
        modelos.ejecutar {
            registro.seleccionarCliente(registro.estado.value.datos.clientes.single())
            registro.agregarProducto(consulta.estado.value.catalogo.productos.first())
        }
        modelos.esperar { registro.estado.value.clienteSeleccionado != null && registro.estado.value.datos.carrito.lineas.isNotEmpty() }
        modelos.ejecutar { registro.confirmarPedido() }
        modelos.esperar { inicio.estado.value.resumen.totalPedidos == 1 && consulta.estado.value.catalogo.existencias[antiparasitario] == 9L }
        modelos.ejecutar { registro.agregarProducto(consulta.estado.value.catalogo.productos.first()) }
        modelos.esperar { registro.estado.value.datos.carrito.lineas.isNotEmpty() }
        modelos.cerrar()
        grafo.close()

        grafo = DependenciasClinica.persistentes(contextoAplicacion, nombre)
        modelos = Modelos(grafo)
        modelos.esperar {
            inicio.estado.value.resumen.totalPedidos == 1 && registro.estado.value.datos.pedidos.size == 1 &&
                consulta.estado.value.catalogo.productos.isNotEmpty()
        }
        modelos.ejecutar {
            assertEquals(9L, consulta.estado.value.catalogo.existencias[antiparasitario])
            assertEquals(5, consulta.estado.value.catalogo.productos.size)
            assertEquals("Ana de prueba", registro.estado.value.clienteSeleccionado?.nombre)
            assertEquals(1, registro.estado.value.datos.carrito.lineas.single().cantidad)
            assertEquals("PED-001", registro.estado.value.datos.pedidos.single().idPedido)
            assertEquals(1, inicio.estado.value.resumen.totalClientes)
        }
        modelos.cerrar()
        grafo.close()
    }

    private class Modelos(grafo: DependenciasClinica) {
        private val almacen = ViewModelStore()
        lateinit var inicio: MainViewModel
        lateinit var registro: RegistroViewModel
        lateinit var consulta: ConsultaViewModel

        init {
            ejecutar {
                val proveedor = ViewModelProvider.create(almacen, grafo.fabrica)
                inicio = proveedor[MainViewModel::class]
                registro = proveedor[RegistroViewModel::class]
                consulta = proveedor[ConsultaViewModel::class]
            }
        }

        fun ejecutar(accion: Modelos.() -> Unit) = InstrumentationRegistry.getInstrumentation().runOnMainSync { accion() }

        fun esperar(condicion: Modelos.() -> Boolean) {
            val limite = System.currentTimeMillis() + 10_000
            while (true) {
                var cumplida = false
                ejecutar { cumplida = condicion() }
                if (cumplida) return
                check(System.currentTimeMillis() < limite) { "La condición no se cumplió a tiempo." }
                Thread.sleep(20)
            }
        }

        fun cerrar() = ejecutar { almacen.clear() }
    }

    @OptIn(kotlinx.coroutines.DelicateCoroutinesApi::class)
    @Test fun p16PublicaLaRevisionSoloDespuesDeConfirmarLaTransaccion() {
        val repositorio = abrir()
        repositorio.catalogo()
        val observaciones = Collections.synchronizedList(mutableListOf<Pair<Long, Int>>())
        // El observador lee desde otro hilo, con otra conexión: si la revisión se publicara antes del
        // commit, esa lectura no vería los datos nuevos.
        val observador = GlobalScope.launch(Dispatchers.Unconfined, start = CoroutineStart.UNDISPATCHED) {
            repositorio.revision.collect { revision ->
                var clientes = -1
                val lector = Thread { clientes = repositorio.resumen().totalClientes }
                lector.start()
                lector.join()
                observaciones += revision to clientes
            }
        }
        try {
            assertTrue(repositorio.registrarCliente("Ana de prueba", null, "ana@example.cl", null))
            assertFalse(repositorio.registrarCliente("Ana de prueba", null, "ana@example.cl", null))
            assertTrue(repositorio.registrarCliente("Bruno de prueba", null, "bruno@example.cl", null))
            assertThrows(StockInsuficiente::class.java) { repositorio.agregarAlCarrito(antiparasitario, 11) }
            assertEquals(listOf(0L to 0, 1L to 1, 2L to 2), observaciones.toList())
        } finally {
            observador.cancel()
        }

        // Propagación hasta los ViewModels de un grafo que comparte el repositorio.
        val grafo = DependenciasClinica(repositorio, repositorio, repositorio)
        val modelos = Modelos(grafo)
        modelos.esperar { inicio.estado.value.resumen.totalClientes == 2 }
        repositorio.registrarCliente("Carla de prueba", null, "carla@example.cl", null)
        modelos.esperar {
            inicio.estado.value.resumen.totalClientes == 3 && registro.estado.value.datos.clientes.size == 3 &&
                inicio.estado.value.resumen.ultimoCliente?.nombre == "Carla de prueba"
        }
        modelos.cerrar()
    }

    @Test fun p17LosImportesHistoricosNoCambianAlModificarElCatalogo() {
        val repositorio = abrir()
        val pedido = repositorio.confirmarPedido(prepararCompra(repositorio))
        sql().execSQL(
            "UPDATE productos SET precio_neto = 99999, nombre = 'Antiparasitario renombrado' " +
                "WHERE clave_nombre = 'antiparasitario (gatos y perros)'"
        )
        val reabierto = reabrir()
        assertEquals(99_999L, reabierto.catalogo().productos.first().precio)
        val historico = reabierto.pedidosConfirmados().single()
        assertEquals(pedido.huella(), historico.huella())
        assertEquals("Antiparasitario (gatos y perros)", historico.detalle.single().linea.producto.nombre)
        assertEquals(5_900L, historico.detalle.single().linea.producto.precio)
        assertEquals(Importes(23_600, 2_360, 4_036, 25_276), historico.importes)
    }

    @Test fun p18UnFalloDuranteLaTransaccionRevierteTodasLasModificaciones() {
        val repositorio = abrir()
        val cliente = prepararCompra(repositorio)
        val antes = repositorio.huella()
        val catalogo = repositorio.catalogo()
        val revision = repositorio.revision.value
        // Fallo controlado en el paso de actualización de existencias, posterior al registro del
        // pedido y de sus líneas dentro de la misma transacción.
        sql().execSQL(
            "CREATE TRIGGER fallo_controlado BEFORE UPDATE OF existencias ON productos " +
                "BEGIN SELECT RAISE(ABORT, 'fallo controlado'); END"
        )
        assertThrows(SQLiteConstraintException::class.java) { repositorio.confirmarPedido(cliente) }
        assertEquals(antes, repositorio.huella())
        assertEquals(catalogo, repositorio.catalogo())
        assertEquals(revision, repositorio.revision.value)
        assertEquals(0L, contar("pedidos"))
        assertEquals(0L, contar("lineas_pedido"))
        assertEquals(4, repositorio.carritoActual().lineas.single().cantidad)

        sql().execSQL("DROP TRIGGER fallo_controlado")
        assertEquals("PED-001", repositorio.confirmarPedido(cliente).idPedido)
        assertEquals(6L, repositorio.catalogo().existencias[antiparasitario])
    }
}
