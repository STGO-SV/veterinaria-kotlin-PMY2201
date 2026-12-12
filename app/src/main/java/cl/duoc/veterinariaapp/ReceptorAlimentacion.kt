package cl.duoc.veterinariaapp

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.core.content.ContextCompat

/**
 * Receptor del evento del sistema `ACTION_POWER_CONNECTED` (Fase 5): publica un aviso local breve
 * cuando el dispositivo se conecta a una fuente de alimentación.
 *
 * Desde Android 8.0 este broadcast implícito no se entrega a receptores declarados en el manifiesto,
 * por lo que se registra dinámicamente con [registrar] desde [VeterinariaApplication]: está activo
 * mientras exista el proceso de la aplicación, en primer o segundo plano, y deja de estarlo cuando el
 * sistema finaliza el proceso. Se registra como no exportado (`RECEIVER_NOT_EXPORTED`): recibe el
 * broadcast del sistema, pero no los que envíen otras aplicaciones.
 *
 * Solo valida la acción y publica el aviso; no accede a repositorios ni modifica datos comerciales.
 */
class ReceptorAlimentacion : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent?) {
        if (intent?.action != Intent.ACTION_POWER_CONNECTED) return
        AvisosLocales.notificarAlimentacion(context)
    }

    companion object {
        fun registrar(contexto: Context): ReceptorAlimentacion = ReceptorAlimentacion().also {
            ContextCompat.registerReceiver(
                contexto, it, IntentFilter(Intent.ACTION_POWER_CONNECTED), ContextCompat.RECEIVER_NOT_EXPORTED
            )
        }
    }
}
