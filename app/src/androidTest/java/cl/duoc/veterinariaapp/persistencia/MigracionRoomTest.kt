package cl.duoc.veterinariaapp.persistencia

import android.content.ContentValues
import android.database.sqlite.SQLiteDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import androidx.sqlite.db.SupportSQLiteOpenHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import cl.duoc.veterinariaapp.RelojAjustable
import cl.duoc.veterinariaapp.contextoAplicacion
import cl.duoc.veterinariaapp.datos.Cliente
import cl.duoc.veterinariaapp.datos.DuracionCita
import cl.duoc.veterinariaapp.datos.EstadoCita
import cl.duoc.veterinariaapp.datos.EstadoPedido
import cl.duoc.veterinariaapp.datos.LineaPedido
import cl.duoc.veterinariaapp.datos.Pedido
import cl.duoc.veterinariaapp.datos.SolicitudCita
import cl.duoc.veterinariaapp.datos.catalogoInicial
import cl.duoc.veterinariaapp.datos.identificadorPedido
import cl.duoc.veterinariaapp.datos.prepararPedido
import cl.duoc.veterinariaapp.datos.tasaIva
import cl.duoc.veterinariaapp.eliminarBase
import cl.duoc.veterinariaapp.nombreBaseDePrueba
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.json.JSONObject
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.time.LocalDate

/**
 * G25: migración real del esquema 1 (Fase 2) al vigente. Desde la Fase 5 Room encadena
 * [MIGRACION_1_2] y [MIGRACION_2_3]; la estructura se contrasta con el esquema vigente (`3.json`) y la
 * comparación fila a fila excluye solo la columna `pedidos.estado` agregada en la versión 3, que se
 * verifica aparte (`CONFIRMADO` en todos los pedidos). G26 cubre la migración desde la versión 2.
 *
 * 1. Crea una base de la versión 1 ejecutando las sentencias del esquema exportado `1.json` (tablas,
 *    índices y tabla maestra de Room con su identity hash), no las del esquema actual.
 * 2. La puebla como lo hacía la versión anterior: catálogo inicial, sesión, un cliente, un pedido
 *    con descuento por cantidad y un carrito pendiente con cliente seleccionado.
 * 3. La abre con [BaseDatosClinica.crear]: Room detecta la versión 1, ejecuta [MIGRACION_1_2] y valida
 *    el resultado contra el esquema compilado (RoomOpenHelper falla si la estructura no coincide).
 *    Además se contrastan columnas, índices, claves foráneas e identity hash con `2.json`.
 * 4. Compara fila a fila las tablas comerciales antes y después.
 * 5. Verifica los datos de dominio, registra una cita y la recupera tras reabrir; comprueba que la
 *    inicialización del catálogo no se repitió.
 *
 * No se usa `MigrationTestHelper` (room-testing): room-migration 2.8.5 requiere kotlinx-serialization
 * 1.8 o superior, mientras que la aplicación resuelve 1.7.3 por medio de androidx.savedstate y el APK
 * de pruebas se alinea con las versiones de la aplicación; la combinación falla en tiempo de ejecución
 * con AbstractMethodError. Actualizar una dependencia de producción no estaba justificado.
 */
@RunWith(AndroidJUnit4::class)
class MigracionRoomTest {
    private val nombre = nombreBaseDePrueba()

    @After fun eliminar() = eliminarBase(nombre)

    private val tablasComerciales = listOf("productos", "clientes", "carrito", "pedidos", "lineas_pedido", "sesion")

    @Test fun migraDeLaVersion1ALaVigenteConservandoLosDatosComerciales() {
        val cliente = Cliente("Cliente Migración", "912345678", "migracion@example.cl", "Calle Ficticia 45")
        val fecha = LocalDate.of(2026, 11, 30)
        val catalogo = catalogoInicial().keys.toList()
        val lineas = listOf(LineaPedido(catalogo[1], 4), LineaPedido(catalogo[3], 1))
        val (detalle, importes) = prepararPedido(lineas, fecha, null)

        // 1 y 2: base de la versión 1 poblada con datos comerciales representativos.
        val antes = crearVersion(1).use { v1 ->
            InicializacionCatalogo.onCreate(v1)
            val clienteId = v1.insert("clientes", SQLiteDatabase.CONFLICT_ABORT, cliente.aEntidad().valores())
            val pedidoId = v1.insert(
                "pedidos", SQLiteDatabase.CONFLICT_ABORT, entidadPedido(1, clienteId, fecha, tasaIva, importes).valores()
            )
            detalle.forEachIndexed { posicion, linea ->
                val productoId = idProducto(v1, linea.linea.producto.nombre)
                v1.insert("lineas_pedido", SQLiteDatabase.CONFLICT_ABORT, linea.aEntidad(pedidoId, posicion, productoId).valores())
            }
            v1.execSQL("UPDATE productos SET existencias = existencias - 4 WHERE nombre = ?", arrayOf(catalogo[1].nombre))
            v1.execSQL("UPDATE productos SET existencias = existencias - 1 WHERE nombre = ?", arrayOf(catalogo[3].nombre))
            v1.insert("carrito", SQLiteDatabase.CONFLICT_ABORT, ContentValues().apply {
                put("producto_id", idProducto(v1, catalogo[0].nombre)); put("cantidad", 2); put("orden", 1)
            })
            v1.execSQL("UPDATE sesion SET cliente_seleccionado_id = ? WHERE id = 1", arrayOf(clienteId))
            assertEquals(1, v1.version)
            volcado(v1)
        }

        // 3: migración ejecutada por Room al abrir la base y validación de la estructura resultante.
        val despues = BaseDatosClinica.crear(contextoAplicacion, nombre).let { base ->
            try {
                val v3 = base.openHelper.writableDatabase
                assertEquals(3, v3.version)
                assertEquals(0, v3.query("SELECT COUNT(*) FROM citas").use { it.moveToFirst(); it.getInt(0) })
                verificarEsquema(v3, 3)
                assertEquals(listOf("CONFIRMADO"), estadosPedidos(v3))
                volcado(v3, sinEstadoDePedidos = true)
            } finally {
                base.close()
            }
        }

        // 4: las tablas comerciales son idénticas fila a fila.
        assertEquals(antes, despues)

        // 5: lectura con Room, registro de una cita y recuperación tras reabrir.
        val reloj = RelojAjustable()
        val base = BaseDatosClinica.crear(contextoAplicacion, nombre)
        try {
            val repositorio = RepositorioClinicaPersistente(base, reloj = reloj)
            assertEquals(listOf(cliente), repositorio.clientesRegistrados())
            assertEquals(cliente, repositorio.clienteSeleccionado())
            val pedido = checkNotNull(repositorio.pedido("PED-001"))
            // Pedido no define igualdad estructural: se comparan sus componentes.
            val esperado = Pedido.restaurar(identificadorPedido(1), cliente, detalle, fecha, importes, tasaIva)
            assertEquals(
                listOf(esperado.idPedido, esperado.cliente, esperado.detalle, esperado.fecha, esperado.importes, esperado.tasaImpuesto),
                listOf(pedido.idPedido, pedido.cliente, pedido.detalle, pedido.fecha, pedido.importes, pedido.tasaImpuesto)
            )
            assertEquals(importes, pedido.importes)
            assertEquals(listOf(catalogo[0].nombre to 2), repositorio.carritoActual().lineas.map { it.producto.nombre to it.cantidad })
            val existencias = repositorio.catalogo().existencias.mapKeys { it.key.nombre }
            assertEquals("Sin duplicados del catálogo inicial", catalogo.map { it.nombre }, repositorio.catalogo().productos.map { it.nombre })
            assertEquals(catalogoInicial().values.toList().mapIndexed { i, n -> n - mapOf(1 to 4L, 3 to 1L).getOrDefault(i, 0L) },
                catalogo.map { existencias.getValue(it.nombre) })

            val cita = repositorio.registrarCita(
                SolicitudCita(cliente, "Mascota Migrada", "Primera cita tras migrar", reloj.instante.plus(Duration.ofHours(3)), DuracionCita.MIN_45)
            )
            assertEquals(listOf(cita), repositorio.citas())
        } finally {
            base.close()
        }
        val reabierta = BaseDatosClinica.crear(contextoAplicacion, nombre)
        try {
            val repositorio = RepositorioClinicaPersistente(reabierta, reloj = reloj)
            val cita = repositorio.citas().single()
            assertEquals(EstadoCita.PROGRAMADA, cita.estado)
            assertEquals("Mascota Migrada", cita.mascota)
            assertEquals(5, repositorio.catalogo().productos.size)
            assertEquals(1, repositorio.pedidosConfirmados().size)
            val tablas = reabierta.openHelper.readableDatabase.query("SELECT name FROM sqlite_master WHERE type = 'table'")
                .use { cursor -> buildSet { while (cursor.moveToNext()) add(cursor.getString(0)) } }
            assertTrue(tablas.containsAll(tablasComerciales + "citas"))
        } finally {
            reabierta.close()
        }
    }

    private fun esquema(version: Int): JSONObject {
        val ruta = "${BaseDatosClinica::class.java.name}/$version.json"
        val texto = InstrumentationRegistry.getInstrumentation().context.assets.open(ruta).bufferedReader().use { it.readText() }
        return JSONObject(texto).getJSONObject("database")
    }

    /**
     * G26 (Fase 5): migración real del esquema 2 (Fase 4) al 3. Una base de la versión 2 con datos
     * comerciales y una cita se abre con [BaseDatosClinica.crear]; Room ejecuta [MIGRACION_2_3] y valida
     * la estructura. Todas las tablas coinciden fila a fila salvo la columna nueva, los pedidos quedan
     * `CONFIRMADO` y una transición posterior se persiste.
     */
    @Test fun migraDeLaVersion2ALa3ConservandoLosDatosYAsignandoConfirmado() {
        val cliente = Cliente("Cliente Migración", "912345678", "migracion@example.cl", "Calle Ficticia 45")
        val fecha = LocalDate.of(2026, 12, 5)
        val catalogo = catalogoInicial().keys.toList()
        val (detalle, importes) = prepararPedido(listOf(LineaPedido(catalogo[0], 2)), fecha, null)
        val tablas = tablasComerciales + "citas"
        val antes = crearVersion(2).use { v2 ->
            InicializacionCatalogo.onCreate(v2)
            val clienteId = v2.insert("clientes", SQLiteDatabase.CONFLICT_ABORT, cliente.aEntidad().valores())
            for (numero in 1..2) {
                val pedidoId = v2.insert(
                    "pedidos", SQLiteDatabase.CONFLICT_ABORT, entidadPedido(numero, clienteId, fecha, tasaIva, importes).valores()
                )
                detalle.forEachIndexed { posicion, linea ->
                    v2.insert("lineas_pedido", SQLiteDatabase.CONFLICT_ABORT,
                        linea.aEntidad(pedidoId, posicion, idProducto(v2, linea.linea.producto.nombre)).valores())
                }
            }
            v2.insert("citas", SQLiteDatabase.CONFLICT_ABORT, ContentValues().apply {
                put("cliente_id", clienteId); put("mascota", "Mascota Ficticia"); put("motivo", "Control")
                put("inicio", 1_800_000_000_000L); put("duracion_minutos", 30); put("estado", "PROGRAMADA")
            })
            assertEquals(2, v2.version)
            volcado(v2, tablas)
        }
        val despues = BaseDatosClinica.crear(contextoAplicacion, nombre).let { base ->
            try {
                val v3 = base.openHelper.writableDatabase
                assertEquals(3, v3.version)
                verificarEsquema(v3, 3)
                assertEquals(listOf("CONFIRMADO", "CONFIRMADO"), estadosPedidos(v3))
                volcado(v3, tablas, sinEstadoDePedidos = true)
            } finally {
                base.close()
            }
        }
        assertEquals(antes, despues)

        val base = BaseDatosClinica.crear(contextoAplicacion, nombre)
        try {
            val repositorio = RepositorioClinicaPersistente(base)
            assertEquals(importes, repositorio.pedido("PED-002")?.importes)
            repositorio.cambiarEstadoPedido("PED-002", EstadoPedido.EN_PREPARACION)
        } finally {
            base.close()
        }
        val reabierta = BaseDatosClinica.crear(contextoAplicacion, nombre)
        try {
            val repositorio = RepositorioClinicaPersistente(reabierta)
            assertEquals(listOf(EstadoPedido.CONFIRMADO, EstadoPedido.EN_PREPARACION), repositorio.pedidosConfirmados().map { it.estado })
            assertEquals(1, repositorio.citas().size)
        } finally {
            reabierta.close()
        }
    }

    private fun estadosPedidos(db: SupportSQLiteDatabase): List<String> =
        db.query("SELECT estado FROM pedidos ORDER BY numero").use { c -> buildList { while (c.moveToNext()) add(c.getString(0)) } }

    /** Base de la [version] indicada creada con las sentencias exportadas por Room en `<version>.json`. */
    private fun crearVersion(version: Int): SupportSQLiteDatabase {
        val esquema = esquema(version)
        val configuracion = SupportSQLiteOpenHelper.Configuration.builder(contextoAplicacion).name(nombre)
            .callback(object : SupportSQLiteOpenHelper.Callback(version) {
                override fun onConfigure(db: SupportSQLiteDatabase) = db.setForeignKeyConstraintsEnabled(true)
                override fun onCreate(db: SupportSQLiteDatabase) {
                    val entidades = esquema.getJSONArray("entities")
                    for (i in 0 until entidades.length()) {
                        val entidad = entidades.getJSONObject(i)
                        val tabla = entidad.getString("tableName")
                        db.execSQL(entidad.getString("createSql").replace("\${TABLE_NAME}", tabla))
                        val indices = entidad.optJSONArray("indices") ?: continue
                        for (k in 0 until indices.length()) {
                            db.execSQL(indices.getJSONObject(k).getString("createSql").replace("\${TABLE_NAME}", tabla))
                        }
                    }
                    val preparacion = esquema.getJSONArray("setupQueries")
                    for (i in 0 until preparacion.length()) db.execSQL(preparacion.getString(i))
                }
                override fun onUpgrade(db: SupportSQLiteDatabase, oldVersion: Int, newVersion: Int) = error("No aplica")
            }).build()
        return FrameworkSQLiteOpenHelperFactory().create(configuracion).writableDatabase
    }

    /** Contrasta la base migrada con `<version>.json`: columnas, índices, claves foráneas e identity hash. */
    private fun verificarEsquema(db: SupportSQLiteDatabase, version: Int) {
        val esquema = esquema(version)
        val entidades = esquema.getJSONArray("entities")
        for (i in 0 until entidades.length()) {
            val entidad = entidades.getJSONObject(i)
            val tabla = entidad.getString("tableName")
            val campos = entidad.getJSONArray("fields")
            val esperadas = (0 until campos.length()).map { campos.getJSONObject(it) }
                .map { Triple(it.getString("columnName"), it.getString("affinity"), it.optBoolean("notNull")) }
            val reales = db.query("PRAGMA table_info(`$tabla`)").use { c ->
                buildList { while (c.moveToNext()) add(Triple(c.getString(1), c.getString(2), c.getInt(3) == 1)) }
            }
            assertEquals("Columnas de $tabla", esperadas, reales)
            val indices = entidad.optJSONArray("indices")
            val indicesEsperados = (0 until (indices?.length() ?: 0)).map { indices!!.getJSONObject(it).getString("name") }.toSet()
            val indicesReales = db.query("PRAGMA index_list(`$tabla`)").use { c ->
                buildSet { while (c.moveToNext()) c.getString(1).takeUnless { it.startsWith("sqlite_autoindex") }?.let(::add) }
            }
            assertEquals("Índices de $tabla", indicesEsperados, indicesReales)
            val foraneas = entidad.optJSONArray("foreignKeys")
            val foraneasEsperadas = (0 until (foraneas?.length() ?: 0)).map { foraneas!!.getJSONObject(it) }
                .map { listOf(it.getString("table"), it.getString("onDelete"), it.getJSONArray("columns").getString(0)) }.toSet()
            val foraneasReales = db.query("PRAGMA foreign_key_list(`$tabla`)").use { c ->
                buildSet { while (c.moveToNext()) add(listOf(c.getString(2), c.getString(6), c.getString(3))) }
            }
            assertEquals("Claves foráneas de $tabla", foraneasEsperadas, foraneasReales)
        }
        val hash = db.query("SELECT identity_hash FROM room_master_table WHERE id = 42").use { it.moveToFirst(); it.getString(0) }
        assertEquals(esquema.getString("identityHash"), hash)
    }

    private fun idProducto(db: SupportSQLiteDatabase, nombre: String): Long =
        db.query("SELECT id FROM productos WHERE nombre = ?", arrayOf(nombre)).use { it.moveToFirst(); it.getLong(0) }

    /**
     * Contenido completo de [tablas], con todas sus columnas y en orden de `rowid`. Con
     * [sinEstadoDePedidos] se omite la columna `pedidos.estado` (versión 3), verificada aparte.
     */
    private fun volcado(
        db: SupportSQLiteDatabase,
        tablas: List<String> = tablasComerciales,
        sinEstadoDePedidos: Boolean = false
    ): Map<String, List<List<String?>>> = tablas.associateWith { tabla ->
        db.query("SELECT * FROM $tabla ORDER BY rowid").use { cursor ->
            buildList {
                while (cursor.moveToNext()) {
                    add((0 until cursor.columnCount)
                        .filterNot { sinEstadoDePedidos && tabla == "pedidos" && cursor.getColumnName(it) == "estado" }
                        .map { "${cursor.getColumnName(it)}=${cursor.getString(it)}" })
                }
            }
        }
    }
}

private fun ClienteEntidad.valores() = ContentValues().apply {
    put("nombre", nombre); put("telefono", telefono); put("correo", correo); put("direccion", direccion)
    put("clave_nombre", claveNombre); put("clave_correo", claveCorreo)
}

private fun PedidoEntidad.valores() = ContentValues().apply {
    put("numero", numero); put("cliente_id", clienteId); put("fecha", fecha); put("tasa_iva", tasaIva)
    put("subtotal", subtotal); put("descuento", descuento); put("impuesto", impuesto); put("total", total)
    put("descuento_promocional", descuentoPromocional)
}

private fun LineaPedidoEntidad.valores() = ContentValues().apply {
    put("pedido_id", pedidoId); put("posicion", posicion); put("producto_id", productoId); put("nombre_producto", nombreProducto)
    put("categoria", categoria.name); put("precio_unitario", precioUnitario); put("cantidad", cantidad); put("subtotal", subtotal)
    put("aplica_descuento", if (aplicaDescuento) 1 else 0); put("descuento", descuento)
}
