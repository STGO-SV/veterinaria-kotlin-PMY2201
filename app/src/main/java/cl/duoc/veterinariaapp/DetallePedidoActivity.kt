package cl.duoc.veterinariaapp

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import cl.duoc.veterinariaapp.datos.Pedido
import kotlinx.coroutines.launch

/** Tipo MIME del contenido compartido: texto sin formato. */
internal const val TIPO_TEXTO_COMPARTIDO = "text/plain"

/**
 * Detalle de un pedido confirmado y acción para compartir su resumen comercial.
 *
 * Contrato de apertura (Intent explícito construido con [intencion]):
 * - Extra obligatorio [EXTRA_ID_PEDIDO]: identificador visible `PED-NNN`, de tipo `String`.
 * - No recibe otros datos: el pedido se recupera desde el repositorio compartido.
 *
 * La Activity no está exportada: solo puede abrirse desde la propia aplicación. Usa el grafo de
 * dependencias de [VeterinariaApplication]; no crea repositorios ni bases de datos propias.
 * Al volver (botón superior o retroceso del sistema) se finaliza y reaparece la instancia de
 * [MainActivity] que la abrió, con su estado intacto.
 */
class DetallePedidoActivity : ComponentActivity() {
    private var pendiente: (() -> Unit)? = null

    /**
     * Permiso de notificaciones (Android 13 y posteriores), solicitado en contexto al cambiar el
     * estado de un pedido. La transición se solicita con cualquier respuesta: si el permiso se
     * deniega, el cambio se aplica igualmente y solo se omite el aviso.
     */
    private val permisoNotificaciones = registerForActivityResult(ActivityResultContracts.RequestPermission()) {
        pendiente?.invoke()
        pendiente = null
    }

    private fun solicitarConPermiso(accion: () -> Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
        ) {
            pendiente = accion
            permisoNotificaciones.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            accion()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // Los extras del Intent inicializan el SavedStateHandle del ViewModel (CreationExtras de ComponentActivity).
        val modelo = ViewModelProvider(this, (application as VeterinariaApplication).dependencias.fabrica)[
            DetallePedidoViewModel::class.java
        ]
        setContent {
            val estado by modelo.estado.collectAsStateWithLifecycle()
            val mensajes = remember { SnackbarHostState() }
            val alcance = rememberCoroutineScope()
            val sinAplicaciones = stringResource(R.string.compartir_no_disponible)
            TemaClinica {
                PantallaDetallePedido(
                    estado = estado,
                    mensajes = mensajes,
                    volver = ::finish,
                    reintentar = modelo::reintentar,
                    compartir = { pedido ->
                        if (!compartir(pedido)) alcance.launch { mensajes.showSnackbar(sinAplicaciones) }
                    },
                    cambiarEstado = { nuevo -> solicitarConPermiso { modelo.cambiarEstado(nuevo) } }
                )
            }
        }
    }

    /**
     * Abre el selector del sistema con el resumen de [pedido]. La transferencia solo ocurre si el
     * usuario elige una aplicación en el selector. No se consulta la lista de aplicaciones compatibles,
     * lo que evita declarar `<queries>` (visibilidad de paquetes, Android 11 y posteriores); si el
     * lanzamiento falla se informa sin interrumpir la Activity.
     */
    private fun compartir(pedido: Pedido): Boolean {
        val envio = intencionCompartirPedido(pedido, getString(R.string.compartir_asunto, pedido.idPedido))
        return try {
            startActivity(Intent.createChooser(envio, getString(R.string.compartir_selector)))
            true
        } catch (_: ActivityNotFoundException) {
            false
        }
    }

    companion object {
        const val EXTRA_ID_PEDIDO = "cl.duoc.veterinariaapp.extra.ID_PEDIDO"

        /** Intent explícito hacia el detalle de [idPedido]. Transmite solo el identificador visible. */
        fun intencion(contexto: Context, idPedido: String): Intent =
            Intent(contexto, DetallePedidoActivity::class.java).putExtra(EXTRA_ID_PEDIDO, idPedido)
    }
}

/**
 * Intent implícito `ACTION_SEND` con el resumen de [pedido]. No fija una aplicación de destino ni
 * concede permisos sobre URI: solo transporta texto.
 */
internal fun intencionCompartirPedido(pedido: Pedido, asunto: String): Intent =
    Intent(Intent.ACTION_SEND)
        .setType(TIPO_TEXTO_COMPARTIDO)
        .putExtra(Intent.EXTRA_SUBJECT, asunto)
        .putExtra(Intent.EXTRA_TEXT, resumenCompartidoPedido(pedido))
