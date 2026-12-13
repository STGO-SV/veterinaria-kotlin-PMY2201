package cl.duoc.veterinariaapp

import android.content.ContentResolver
import android.net.Uri

/**
 * Contrato público del Content Provider de pedidos (Fase 6). Las aplicaciones consumidoras copian
 * estos valores; no deben cambiar sin una versión nueva del contrato.
 *
 * - Listado: `content://cl.duoc.veterinariaapp.pedidos/pedidos`, ordenado por número de pedido.
 * - Pedido individual: `content://cl.duoc.veterinariaapp.pedidos/pedidos/PED-001` (identificador
 *   canónico `PED-NNN`). Un identificador bien formado que no existe devuelve un cursor vacío.
 * - Columnas: [ID_PEDIDO], [ESTADO], [TOTAL_CLP] y [FECHA]. No se exponen datos del cliente.
 * - Acceso: lectura con el permiso [PERMISO_LECTURA] (nivel `signature`); sin escritura.
 */
object ContratoPedidos {
    const val AUTORIDAD = "${BuildConfig.APPLICATION_ID}.pedidos"
    const val RUTA_PEDIDOS = "pedidos"
    val URI_PEDIDOS: Uri = Uri.Builder().scheme(ContentResolver.SCHEME_CONTENT).authority(AUTORIDAD).path(RUTA_PEDIDOS).build()

    /** Identificador visible del pedido (`PED-NNN`), texto. */
    const val ID_PEDIDO = "id_pedido"

    /** Estado vigente: nombre de `EstadoPedido` (`CONFIRMADO`, `EN_PREPARACION`, ...), texto. */
    const val ESTADO = "estado"

    /** Total histórico confirmado en pesos chilenos enteros, entero. */
    const val TOTAL_CLP = "total_clp"

    /** Fecha de confirmación ISO-8601 (`aaaa-mm-dd`) en la zona horaria de la clínica, texto. */
    const val FECHA = "fecha"

    val COLUMNAS: Array<String> = arrayOf(ID_PEDIDO, ESTADO, TOTAL_CLP, FECHA)

    const val TIPO_LISTADO = "${ContentResolver.CURSOR_DIR_BASE_TYPE}/vnd.${BuildConfig.APPLICATION_ID}.pedido"
    const val TIPO_PEDIDO = "${ContentResolver.CURSOR_ITEM_BASE_TYPE}/vnd.${BuildConfig.APPLICATION_ID}.pedido"

    const val PERMISO_LECTURA = "${BuildConfig.APPLICATION_ID}.permission.LEER_PEDIDOS"

    fun uriPedido(idPedido: String): Uri = URI_PEDIDOS.buildUpon().appendPath(idPedido).build()
}
