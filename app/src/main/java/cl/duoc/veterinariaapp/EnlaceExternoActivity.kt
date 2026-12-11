package cl.duoc.veterinariaapp

import android.app.Activity
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle

/**
 * Receptor del enlace `veterinariaapp://pedidos` (Fase 4, corrección de la limitación L1 de Fase 3;
 * Fase 4B, corrección de la limitación L8).
 *
 * Problema L1: con el Intent Filter declarado en [MainActivity], si la tarea de la aplicación ya
 * existía y su Intent raíz coincidía con el enlace, el sistema solo traía la tarea al frente; con otra
 * Activity propia en la cima (detalle o agenda) el enlace no llegaba a [MainActivity].
 *
 * Problema L8: cuando el sistema recibe un Intent dirigido a la Activity raíz de una tarea existente,
 * compara ese Intent con el Intent raíz de la tarea (`Intent.filterEquals`: acción, URI, tipo,
 * categorías y componente). Si no coinciden y la Activity raíz no está en la cima, inicia otra
 * instancia encima. Si la tarea se creaba con el enlace (`VIEW` + URI), el Intent del ícono
 * (`MAIN`/`LAUNCHER`) nunca coincidía: con la agenda o el detalle abiertos, pulsar el ícono agregaba
 * una segunda [MainActivity], con el proceso vivo o tras su finalización.
 *
 * Esta Activity no tiene interfaz (`Theme.NoDisplay`), se ejecuta en una tarea propia
 * (`taskAffinity=""`), no figura en Recientes y finaliza en `onCreate`. Envía dos Intents explícitos:
 * 1. [inicioDeTareaPrincipal]: el mismo Intent que emite el ícono. Si la tarea no existe, la crea con
 *    esa raíz, de modo que el ícono la recupera después sin duplicar [MainActivity]; si existe, solo la
 *    trae al frente (o se entrega a [MainActivity] en la cima, que lo trata como arranque ordinario).
 * 2. [reenvioAMainActivity]: la acción y la URI recibidas con `NEW_TASK`, `CLEAR_TOP` y `SINGLE_TOP`.
 *    Se finalizan las Activities propias que haya encima de [MainActivity] y la misma instancia recibe
 *    el enlace en `onNewIntent`, sin duplicarse.
 *
 * Solo se copian la acción y la URI. No se copian extras, `ClipData`, flags del llamador ni permisos
 * sobre URI. [MainActivity] valida la solicitud con [interpretarSolicitudExterna]; esta Activity no
 * accede a repositorios, por lo que no puede provocar escrituras.
 */
class EnlaceExternoActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // El orden es significativo: la tarea debe existir con la raíz del ícono antes del reenvío.
        startActivity(inicioDeTareaPrincipal(this))
        startActivity(reenvioAMainActivity(this, intent))
        finish()
    }
}

/**
 * Intent con el que el ícono del lanzador inicia la aplicación (`MAIN`/`LAUNCHER` hacia [MainActivity],
 * sin URI), con `NEW_TASK`. No incluye ningún dato del emisor del enlace.
 */
internal fun inicioDeTareaPrincipal(contexto: Context): Intent =
    Intent.makeMainActivity(ComponentName(contexto, MainActivity::class.java))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

/** Intent explícito hacia [MainActivity] con solo la acción y la URI de [recibido]. */
internal fun reenvioAMainActivity(contexto: Context, recibido: Intent?): Intent =
    Intent(contexto, MainActivity::class.java)
        .setAction(recibido?.action)
        .setData(recibido?.data)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
