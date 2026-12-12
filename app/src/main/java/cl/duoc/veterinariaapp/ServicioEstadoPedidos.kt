package cl.duoc.veterinariaapp

import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.IBinder
import cl.duoc.veterinariaapp.datos.EstadoPedido
import cl.duoc.veterinariaapp.datos.numeroDePedido
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Started Service de corta duración que aplica un cambio de estado de pedido y publica su aviso
 * local (Fase 5). No está exportado: solo lo inicia la propia aplicación con un Intent explícito.
 *
 * Flujo: la interfaz solicita la transición con [solicitud]; el Service la ejecuta con el repositorio
 * del grafo vigente en el dispatcher de almacenamiento (fuera del hilo principal) y, solo si la
 * transición se confirmó, publica el aviso con [AvisosLocales.notificarEstado]. Una transición
 * rechazada (estado terminal, pedido inexistente o solicitud repetida cuyo estado ya cambió) no
 * modifica datos ni genera avisos. Como la escritura exige el estado leído, una solicitud duplicada no
 * puede aplicarse dos veces ni producir dos avisos.
 *
 * Ejecución: se inicia desde la interfaz visible, por lo que `startService` está permitido en todas
 * las versiones. Mientras tiene trabajo pendiente el proceso conserva la prioridad de un Service
 * iniciado y la tarea se completa aunque la aplicación pase a segundo plano. El trabajo dura
 * milisegundos (una transacción de SQLite), muy por debajo del margen que Android concede a los
 * Services en segundo plano, de modo que no se requiere un Foreground Service. Al terminar la última
 * solicitud pendiente se detiene con `stopSelf(startId)`. `START_NOT_STICKY`: si el sistema finaliza
 * el proceso antes de confirmar, la transacción no se aplica y el Service no se reinicia.
 */
class ServicioEstadoPedidos : Service() {
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var pendientes = 0
    private var ultimoInicio = 0

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        ultimoInicio = startId
        val solicitud = interpretarSolicitudEstado(intent)
        if (solicitud == null) {
            if (pendientes == 0) stopSelf(startId)
            return START_NOT_STICKY
        }
        pendientes++
        alcance.launch {
            try {
                aplicar(solicitud.first, solicitud.second)
            } finally {
                pendientes--
                if (pendientes == 0) stopSelf(ultimoInicio)
            }
        }
        return START_NOT_STICKY
    }

    private suspend fun aplicar(idPedido: String, nuevo: EstadoPedido) {
        val dependencias = (application as VeterinariaApplication).dependencias
        val cambio = try {
            esperarLatenciaDeDemostracion()
            withContext(dependencias.almacenamiento) { dependencias.estadoPedidos.cambiarEstadoPedido(idPedido, nuevo) }
        } catch (cancelacion: CancellationException) {
            throw cancelacion
        } catch (_: Exception) {
            // Transición rechazada o error de almacenamiento: sin cambios y sin aviso.
            return
        }
        AvisosLocales.notificarEstado(this, cambio.pedido.idPedido, cambio.pedido.estado)
    }

    override fun onDestroy() {
        alcance.cancel()
        super.onDestroy()
    }

    companion object {
        internal const val ACCION_CAMBIAR_ESTADO = "cl.duoc.veterinariaapp.action.CAMBIAR_ESTADO_PEDIDO"
        internal const val EXTRA_ID_PEDIDO = "cl.duoc.veterinariaapp.extra.ID_PEDIDO"
        internal const val EXTRA_ESTADO = "cl.duoc.veterinariaapp.extra.ESTADO"

        /** Intent explícito que solicita pasar el pedido [idPedido] al estado [nuevo]. */
        internal fun solicitud(contexto: Context, idPedido: String, nuevo: EstadoPedido): Intent =
            Intent(contexto, ServicioEstadoPedidos::class.java)
                .setAction(ACCION_CAMBIAR_ESTADO)
                .putExtra(EXTRA_ID_PEDIDO, idPedido)
                .putExtra(EXTRA_ESTADO, nuevo.name)
    }
}

/**
 * Valida la solicitud recibida por [ServicioEstadoPedidos]: acción propia, identificador canónico
 * `PED-NNN` y nombre de estado existente. Cualquier otra entrada se ignora.
 */
internal fun interpretarSolicitudEstado(intent: Intent?): Pair<String, EstadoPedido>? {
    if (intent?.action != ServicioEstadoPedidos.ACCION_CAMBIAR_ESTADO) return null
    val id = intent.getStringExtra(ServicioEstadoPedidos.EXTRA_ID_PEDIDO)?.takeIf { numeroDePedido(it) != null } ?: return null
    val estado = intent.getStringExtra(ServicioEstadoPedidos.EXTRA_ESTADO)
        ?.let { nombre -> EstadoPedido.entries.firstOrNull { it.name == nombre } } ?: return null
    return id to estado
}
