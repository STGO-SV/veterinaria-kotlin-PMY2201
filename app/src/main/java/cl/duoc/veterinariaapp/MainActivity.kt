package cl.duoc.veterinariaapp

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider

/**
 * Punto de entrada de la aplicación (launcher) y destino de la URI `veterinariaapp://pedidos`, que
 * recibe a través de [EnlaceExternoActivity].
 *
 * Usa el modo de lanzamiento `singleTop`: si la Activity ya está en la cima de su tarea, un Intent
 * nuevo se entrega a [onNewIntent] en lugar de crear otra instancia. [EnlaceExternoActivity] reenvía el
 * enlace con `CLEAR_TOP` + `SINGLE_TOP`, de modo que esta misma instancia lo recibe aunque
 * [DetallePedidoActivity] o [AgendaActivity] estuvieran encima (el sistema las finaliza).
 *
 * La raíz de la tarea es siempre el Intent del ícono (`MAIN`/`LAUNCHER`): el lanzador lo emite y
 * [EnlaceExternoActivity] lo envía antes del enlace. Así, pulsar el ícono con otra Activity propia
 * encima recupera la tarea tal como estaba, sin agregar otra instancia (corrección de L8, Fase 4B).
 * Si esta instancia está en la cima, ese Intent llega a [onNewIntent] y se trata como un arranque
 * ordinario.
 *
 * Cada Intent recibido se interpreta con [interpretarSolicitudExterna] una sola vez: al crear la
 * Activity sin estado guardado y en [onNewIntent]. Tras una recreación (configuración o finalización
 * del proceso) el Intent original no se vuelve a aplicar; la sección visible se restaura desde el
 * estado guardado de la interfaz. Si el proceso finalizó y el sistema recrea esta Activity para
 * entregarle un enlace, `onCreate` recibe el estado guardado y el enlace llega después a [onNewIntent].
 */
class MainActivity : ComponentActivity() {
    private var solicitudPendiente by mutableStateOf<SolicitudExterna>(SolicitudExterna.Ninguna)
    private var mostrarClientes by mutableStateOf(false)

    /** Abre la agenda; si esta devuelve [AgendaActivity.RESULTADO_IR_A_CLIENTES], se muestra Clientes. */
    private val agenda = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { resultado ->
        if (resultado.resultCode == AgendaActivity.RESULTADO_IR_A_CLIENTES) mostrarClientes = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) recibir(intent)
        val proveedor = ViewModelProvider(this, (application as VeterinariaApplication).dependencias.fabrica)
        val inicio = proveedor[MainViewModel::class.java]
        val registro = proveedor[RegistroViewModel::class.java]
        val consulta = proveedor[ConsultaViewModel::class.java]
        setContent {
            RutaClinica(
                inicio, registro, consulta,
                solicitudExterna = solicitudPendiente,
                solicitudAtendida = { solicitudPendiente = SolicitudExterna.Ninguna },
                abrirDetalle = { idPedido -> startActivity(DetallePedidoActivity.intencion(this, idPedido)) },
                abrirAgenda = { agenda.launch(AgendaActivity.intencion(this)) },
                solicitudClientes = mostrarClientes,
                clientesAtendida = { mostrarClientes = false }
            )
        }
    }

    /**
     * Se invoca cuando esta instancia está en la cima de la tarea y recibe un Intent nuevo
     * (`singleTop`, o `CLEAR_TOP` + `SINGLE_TOP` desde [EnlaceExternoActivity]). No se llama a
     * `setIntent`: la Activity solo lee `getIntent()` en `onCreate` sin estado guardado, cuando el
     * Intent vigente es el que la creó; conservar el original evita que una lectura posterior aplique
     * de nuevo un enlace ya atendido. La restauración de la sección depende del estado guardado, no
     * del Intent (comprobado en Fase 4: recreación y finalización del proceso tras un enlace).
     */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        recibir(intent)
    }

    private fun recibir(intent: Intent) {
        // Al reabrir desde Recientes el sistema reentrega el Intent original, ya atendido.
        val desdeRecientes = intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0
        solicitudPendiente = if (desdeRecientes) {
            SolicitudExterna.Ninguna
        } else {
            interpretarSolicitudExterna(intent.action, intent.dataString)
        }
    }
}
