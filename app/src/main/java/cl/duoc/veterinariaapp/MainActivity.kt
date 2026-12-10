package cl.duoc.veterinariaapp

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModelProvider

/**
 * Punto de entrada de la aplicación (launcher) y receptor de la URI `veterinariaapp://pedidos`.
 *
 * Usa el modo de lanzamiento `singleTop`: si la Activity ya está en la cima de su tarea, un enlace
 * nuevo se entrega a [onNewIntent] en lugar de crear otra instancia. Sin este modo, un enlace idéntico
 * al que inició la tarea solo trae la tarea al frente y no se procesa. Cada Intent recibido se
 * interpreta con [interpretarSolicitudExterna] una sola vez: al crear la Activity sin estado guardado
 * y en [onNewIntent]. Tras una recreación (configuración o finalización del proceso) el Intent original
 * no se vuelve a aplicar; la sección visible se restaura desde el estado guardado de la interfaz.
 */
class MainActivity : ComponentActivity() {
    private var solicitudPendiente by mutableStateOf<SolicitudExterna>(SolicitudExterna.Ninguna)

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
                abrirDetalle = { idPedido -> startActivity(DetallePedidoActivity.intencion(this, idPedido)) }
            )
        }
    }

    /**
     * Se invoca cuando esta instancia está en la cima de la tarea y recibe un Intent nuevo
     * (`singleTop`). No se llama a `setIntent`: la Activity no vuelve a leer su Intent después de
     * interpretarlo, y conservar el original evita que una lectura posterior lo aplique de nuevo.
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
