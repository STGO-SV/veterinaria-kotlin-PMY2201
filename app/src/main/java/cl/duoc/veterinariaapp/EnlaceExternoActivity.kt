package cl.duoc.veterinariaapp

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle

/**
 * Receptor del enlace `veterinariaapp://pedidos` (Fase 4, corrección de la limitación L1 de Fase 3).
 *
 * Problema: con el Intent Filter declarado en [MainActivity], si la tarea de la aplicación ya existía
 * y su Intent raíz coincidía con el enlace, el sistema solo traía la tarea al frente; con otra Activity
 * propia en la cima (detalle o agenda) el enlace no llegaba a [MainActivity] y seguía visible esa
 * Activity. Si el Intent raíz no coincidía, el sistema podía crear una segunda [MainActivity] encima.
 *
 * Esta Activity no tiene interfaz (`Theme.NoDisplay`), se ejecuta en una tarea propia
 * (`taskAffinity=""`), no figura en Recientes y finaliza en `onCreate`. Reenvía la solicitud a
 * [MainActivity] con un Intent explícito y los flags:
 * - `NEW_TASK`: la entrega en la tarea de la aplicación, no en la del llamador;
 * - `CLEAR_TOP` + `SINGLE_TOP`: si [MainActivity] ya existe, se finalizan las Activities propias que
 *   tenga encima y la misma instancia recibe el enlace en `onNewIntent`, sin duplicarse; si no existe,
 *   se crea.
 *
 * Solo se copian la acción y la URI. No se copian extras, `ClipData`, flags del llamador ni permisos
 * sobre URI. [MainActivity] valida la solicitud con [interpretarSolicitudExterna]; esta Activity no
 * accede a repositorios, por lo que no puede provocar escrituras.
 */
class EnlaceExternoActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        startActivity(reenvioAMainActivity(this, intent))
        finish()
    }
}

/** Intent explícito hacia [MainActivity] con solo la acción y la URI de [recibido]. */
internal fun reenvioAMainActivity(contexto: Context, recibido: Intent?): Intent =
    Intent(contexto, MainActivity::class.java)
        .setAction(recibido?.action)
        .setData(recibido?.data)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
