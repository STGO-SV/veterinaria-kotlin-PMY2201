package cl.duoc.veterinariaapp

import java.net.URI
import java.net.URISyntaxException

/*
 * Validación de las solicitudes externas que recibe MainActivity.
 *
 * MainActivity está exportada (es el punto de entrada del launcher), por lo que cualquier
 * aplicación puede enviarle un Intent explícito con una acción, una URI y extras arbitrarios,
 * sin pasar por su Intent Filter. Por eso la validación no confía en el filtro: comprueba de nuevo
 * cada elemento y solo acepta destinos definidos de antemano. Los extras no se leen.
 */

/** Esquema propio de la aplicación. No es exclusivo: otra aplicación puede declarar el mismo esquema. */
internal const val ESQUEMA_ENLACE = "veterinariaapp"
internal const val HOST_PEDIDOS = "pedidos"

/** URI autorizada que abre el historial de pedidos. */
internal const val ENLACE_HISTORIAL = "$ESQUEMA_ENLACE://$HOST_PEDIDOS"

private const val ACCION_PRINCIPAL = "android.intent.action.MAIN"
private const val ACCION_VER = "android.intent.action.VIEW"
private const val LONGITUD_MAXIMA_ENLACE = 64

/** Destinos que una solicitud externa puede abrir. Todos son de solo consulta. */
internal enum class DestinoExterno { HISTORIAL_PEDIDOS }

internal sealed interface SolicitudExterna {
    /** Arranque ordinario, sin enlace: no hay navegación que aplicar. */
    data object Ninguna : SolicitudExterna
    data class Aceptada(val destino: DestinoExterno) : SolicitudExterna
    /** Solicitud no reconocida: se ignora y se informa al usuario. */
    data object Rechazada : SolicitudExterna
}

/**
 * Interpreta la acción y la URI ([datos], en su forma textual) de un Intent recibido.
 *
 * - `MAIN` sin URI, o un Intent sin acción ni URI, es un arranque ordinario.
 * - `VIEW` solo se acepta con exactamente `veterinariaapp://pedidos` (se tolera la barra final `/`):
 *   esquema y host en minúsculas, sin información de usuario, puerto, parámetros ni fragmento.
 * - Cualquier otra combinación se rechaza.
 *
 * La función es pura: no lee extras ni accede a repositorios, por lo que su resultado no puede
 * provocar escrituras. Las URI malformadas se rechazan sin propagar excepciones.
 */
internal fun interpretarSolicitudExterna(accion: String?, datos: String?): SolicitudExterna = when {
    datos == null && (accion == null || accion == ACCION_PRINCIPAL) -> SolicitudExterna.Ninguna
    accion == ACCION_VER && datos != null && esEnlaceHistorial(datos) ->
        SolicitudExterna.Aceptada(DestinoExterno.HISTORIAL_PEDIDOS)
    else -> SolicitudExterna.Rechazada
}

private fun esEnlaceHistorial(datos: String): Boolean {
    if (datos.length > LONGITUD_MAXIMA_ENLACE) return false
    val uri = try {
        URI(datos)
    } catch (_: URISyntaxException) {
        return false
    }
    return !uri.isOpaque &&
        uri.scheme == ESQUEMA_ENLACE &&
        uri.rawAuthority == HOST_PEDIDOS &&
        uri.host == HOST_PEDIDOS &&
        uri.rawUserInfo == null &&
        uri.port == -1 &&
        (uri.rawPath.isNullOrEmpty() || uri.rawPath == "/") &&
        uri.rawQuery == null &&
        uri.rawFragment == null
}
