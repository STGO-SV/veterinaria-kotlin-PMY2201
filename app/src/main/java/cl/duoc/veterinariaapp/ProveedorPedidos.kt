package cl.duoc.veterinariaapp

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.Looper
import cl.duoc.veterinariaapp.datos.Pedido
import cl.duoc.veterinariaapp.datos.numeroDePedido

/**
 * Content Provider de solo lectura de pedidos (Fase 6). Contrato en [ContratoPedidos].
 *
 * - Datos: consulta el repositorio del grafo vigente de [VeterinariaApplication] (Room en producción),
 *   por lo que refleja los pedidos persistidos y sus cambios de estado de la Fase 5. No mantiene copias
 *   ni abre una base propia.
 * - Proyección: solo identificador, estado, total histórico y fecha. Las columnas solicitadas deben
 *   pertenecer al contrato; cualquier otra se rechaza con `IllegalArgumentException`.
 * - Sin SQL externo: `selection`, `selectionArgs` y `sortOrder` no se admiten. El identificador de la URI
 *   se valida con [numeroDePedido] antes de consultar; la consulta usa los métodos tipados del
 *   repositorio, nunca texto SQL compuesto con parámetros recibidos.
 * - Escritura: `insert`, `update` y `delete` lanzan `UnsupportedOperationException`; además el
 *   manifiesto exige un permiso de escritura que ninguna aplicación solicita.
 * - Concurrencia: el sistema invoca `query` en hilos del pool de Binder para los llamadores externos.
 *   El repositorio es seguro para uso concurrente y Room rechaza el hilo principal; si un llamador del
 *   propio proceso usa el hilo principal, la consulta se rechaza en lugar de bloquear la interfaz.
 * - Recursos: devuelve un `MatrixCursor` en memoria, ya poblado; no retiene cursores de Room.
 */
class ProveedorPedidos : ContentProvider() {
    private val rutas = UriMatcher(UriMatcher.NO_MATCH).apply {
        addURI(ContratoPedidos.AUTORIDAD, ContratoPedidos.RUTA_PEDIDOS, LISTADO)
        addURI(ContratoPedidos.AUTORIDAD, "${ContratoPedidos.RUTA_PEDIDOS}/*", PEDIDO)
    }

    /** No abre la base de datos: el primer acceso ocurre en la primera consulta. */
    override fun onCreate(): Boolean = true

    override fun getType(uri: Uri): String? = when (rutas.match(uri)) {
        LISTADO -> ContratoPedidos.TIPO_LISTADO
        PEDIDO -> ContratoPedidos.TIPO_PEDIDO
        else -> null
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?
    ): Cursor {
        require(selection == null && selectionArgs == null) { "El proveedor no admite filtros (selection)." }
        require(sortOrder == null) { "El proveedor no admite ordenamiento (sortOrder)." }
        val columnas = projection?.toList()?.takeIf { it.isNotEmpty() } ?: ContratoPedidos.COLUMNAS.toList()
        val desconocidas = columnas.filterNot { it in ContratoPedidos.COLUMNAS }
        require(desconocidas.isEmpty()) { "Columnas no admitidas: $desconocidas" }
        val ruta = rutas.match(uri)
        require(ruta == LISTADO || ruta == PEDIDO) { "URI no admitida: $uri" }
        check(Looper.myLooper() != Looper.getMainLooper()) { "La consulta no puede ejecutarse en el hilo principal." }

        val repositorio = (requireNotNull(context).applicationContext as VeterinariaApplication).dependencias.registro
        val pedidos = if (ruta == LISTADO) {
            repositorio.pedidosConfirmados()
        } else {
            val id = uri.lastPathSegment.orEmpty()
            require(numeroDePedido(id) != null) { "Identificador de pedido no válido." }
            listOfNotNull(repositorio.pedido(id))
        }
        return MatrixCursor(columnas.toTypedArray(), pedidos.size).apply {
            for (pedido in pedidos) addRow(columnas.map { valor(pedido, it) })
        }
    }

    private fun valor(pedido: Pedido, columna: String): Any = when (columna) {
        ContratoPedidos.ID_PEDIDO -> pedido.idPedido
        ContratoPedidos.ESTADO -> pedido.estado.name
        ContratoPedidos.TOTAL_CLP -> pedido.importes.total
        ContratoPedidos.FECHA -> pedido.fecha.toString()
        else -> throw IllegalArgumentException("Columna no admitida: $columna")
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException(SOLO_LECTURA)

    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException(SOLO_LECTURA)

    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int =
        throw UnsupportedOperationException(SOLO_LECTURA)

    private companion object {
        const val LISTADO = 1
        const val PEDIDO = 2
        const val SOLO_LECTURA = "El proveedor de pedidos es de solo lectura."
    }
}
