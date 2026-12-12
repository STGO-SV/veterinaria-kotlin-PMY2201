package cl.duoc.veterinariaapp

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import cl.duoc.veterinariaapp.datos.EstadoPedido
import cl.duoc.veterinariaapp.datos.numeroDePedido

/**
 * Notificaciones locales del dispositivo (Fase 5). No se envían a los clientes ni a ningún servidor.
 *
 * - Canales: [CANAL_PEDIDOS] para los cambios de estado de pedidos y [CANAL_SISTEMA] para los
 *   eventos del sistema. Se crean desde Android 8.0 (API 26); en versiones anteriores no existen.
 * - Permiso: desde Android 13 (API 33) publicar requiere `POST_NOTIFICATIONS`. Si no está concedido,
 *   o el usuario desactivó las notificaciones, el aviso se omite sin error; la operación comercial
 *   que lo originó ya está confirmada y no se ve afectada.
 * - Privacidad: el contenido incluye solo el identificador del pedido y su estado, sin datos del
 *   cliente.
 * - Duplicados: cada pedido usa un identificador de notificación propio (su número), de modo que un
 *   aviso posterior del mismo pedido reemplaza al anterior en lugar de acumularse.
 */
internal object AvisosLocales {
    const val CANAL_PEDIDOS = "pedidos"
    const val CANAL_SISTEMA = "sistema"
    const val ETIQUETA_PEDIDO = "pedido"
    const val ETIQUETA_ALIMENTACION = "alimentacion"
    const val ID_ALIMENTACION = 1

    /** Indica si la aplicación puede publicar notificaciones en este momento. */
    fun permitidas(contexto: Context): Boolean {
        val permiso = Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU ||
            ContextCompat.checkSelfPermission(contexto, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
        return permiso && NotificationManagerCompat.from(contexto).areNotificationsEnabled()
    }

    /** Crea los canales si no existen. Es idempotente. */
    fun crearCanales(contexto: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val gestor = contexto.getSystemService(NotificationManager::class.java)
        gestor.createNotificationChannel(
            NotificationChannel(CANAL_PEDIDOS, contexto.getString(R.string.canal_pedidos), NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = contexto.getString(R.string.canal_pedidos_descripcion) }
        )
        gestor.createNotificationChannel(
            NotificationChannel(CANAL_SISTEMA, contexto.getString(R.string.canal_sistema), NotificationManager.IMPORTANCE_LOW)
                .apply { description = contexto.getString(R.string.canal_sistema_descripcion) }
        )
    }

    /** Publica el aviso del nuevo [estado] del pedido [idPedido]. Devuelve `false` si se omitió. */
    fun notificarEstado(contexto: Context, idPedido: String, estado: EstadoPedido): Boolean {
        val numero = numeroDePedido(idPedido) ?: return false
        if (!permitidas(contexto)) return false
        crearCanales(contexto)
        val aviso = NotificationCompat.Builder(contexto, CANAL_PEDIDOS)
            .setSmallIcon(R.drawable.ic_aviso)
            .setContentTitle(contexto.getString(R.string.aviso_pedido_titulo, idPedido, contexto.getString(estado.etiqueta())))
            .setContentText(contexto.getString(estado.descripcionAviso()))
            .setContentIntent(abrirHistorial(contexto))
            .setAutoCancel(true)
            .setOnlyAlertOnce(true)
            .build()
        return publicar(contexto, ETIQUETA_PEDIDO, numero, aviso)
    }

    /** Publica el aviso de conexión a una fuente de alimentación. Devuelve `false` si se omitió. */
    fun notificarAlimentacion(contexto: Context): Boolean {
        if (!permitidas(contexto)) return false
        crearCanales(contexto)
        val aviso = NotificationCompat.Builder(contexto, CANAL_SISTEMA)
            .setSmallIcon(R.drawable.ic_aviso)
            .setContentTitle(contexto.getString(R.string.aviso_alimentacion_titulo))
            .setContentText(contexto.getString(R.string.aviso_alimentacion_texto))
            .setAutoCancel(true)
            .build()
        return publicar(contexto, ETIQUETA_ALIMENTACION, ID_ALIMENTACION, aviso)
    }

    private fun publicar(contexto: Context, etiqueta: String, id: Int, aviso: android.app.Notification): Boolean = try {
        NotificationManagerCompat.from(contexto).notify(etiqueta, id, aviso)
        true
    } catch (_: SecurityException) {
        // El permiso puede revocarse entre la comprobación y la publicación.
        false
    }

    /**
     * Abre el historial de pedidos mediante el receptor del enlace validado en Fase 4B: Intent
     * explícito hacia [EnlaceExternoActivity] con la URI autorizada, sin extras. El `PendingIntent` es
     * inmutable, por lo que quien lo dispare no puede alterar su contenido.
     */
    private fun abrirHistorial(contexto: Context): PendingIntent {
        val intent = Intent(Intent.ACTION_VIEW, ENLACE_HISTORIAL.toUri(), contexto, EnlaceExternoActivity::class.java)
        return PendingIntent.getActivity(contexto, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    }
}

/** Nombre visible de un estado de pedido. */
internal fun EstadoPedido.etiqueta(): Int = when (this) {
    EstadoPedido.CONFIRMADO -> R.string.estado_confirmado
    EstadoPedido.EN_PREPARACION -> R.string.estado_en_preparacion
    EstadoPedido.LISTO_PARA_RETIRO -> R.string.estado_listo_para_retiro
    EstadoPedido.ENTREGADO -> R.string.estado_entregado
    EstadoPedido.CANCELADO -> R.string.estado_cancelado
}

private fun EstadoPedido.descripcionAviso(): Int = when (this) {
    EstadoPedido.CONFIRMADO -> R.string.aviso_confirmado
    EstadoPedido.EN_PREPARACION -> R.string.aviso_en_preparacion
    EstadoPedido.LISTO_PARA_RETIRO -> R.string.aviso_listo_para_retiro
    EstadoPedido.ENTREGADO -> R.string.aviso_entregado
    EstadoPedido.CANCELADO -> R.string.aviso_cancelado
}
