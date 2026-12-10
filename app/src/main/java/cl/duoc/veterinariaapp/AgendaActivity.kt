package cl.duoc.veterinariaapp

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle

/**
 * Agenda veterinaria: registro, consulta, reprogramación, atención y cancelación de citas.
 *
 * Contrato de apertura: Intent explícito construido con [intencion], sin extras. La Activity no está
 * exportada, de modo que ninguna aplicación externa puede abrirla ni enviarle datos. Obtiene su
 * ViewModel del grafo de [VeterinariaApplication] (misma base de datos y misma revisión que
 * [MainActivity]); no crea repositorios ni bases propias.
 *
 * Si no hay clientes registrados, la acción «Ir a Clientes» finaliza la Activity con
 * [RESULTADO_IR_A_CLIENTES] y [MainActivity] muestra la sección Clientes, donde existe el único
 * registro de clientes de la aplicación.
 */
class AgendaActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val modelo = ViewModelProvider(this, (application as VeterinariaApplication).dependencias.fabrica)[
            AgendaViewModel::class.java
        ]
        val acciones = modelo.acciones(
            volver = ::finish,
            irAClientes = {
                setResult(RESULTADO_IR_A_CLIENTES)
                finish()
            }
        )
        setContent {
            val estado by modelo.estado.collectAsStateWithLifecycle()
            TemaClinica { PantallaAgenda(estado, acciones) }
        }
    }

    companion object {
        /** Resultado con el que la agenda solicita a [MainActivity] mostrar la sección Clientes. */
        const val RESULTADO_IR_A_CLIENTES = Activity.RESULT_FIRST_USER

        /** Intent explícito hacia la agenda. No transporta datos. */
        fun intencion(contexto: Context): Intent = Intent(contexto, AgendaActivity::class.java)
    }
}
