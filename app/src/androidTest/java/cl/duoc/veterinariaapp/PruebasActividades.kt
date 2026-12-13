package cl.duoc.veterinariaapp

import android.app.Activity
import android.app.Instrumentation
import android.content.Intent
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteractionsProvider
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.performScrollToNode
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.runner.lifecycle.ActivityLifecycleMonitorRegistry
import androidx.test.runner.lifecycle.Stage
import cl.duoc.veterinariaapp.datos.Cliente
import cl.duoc.veterinariaapp.datos.Producto
import cl.duoc.veterinariaapp.persistencia.BaseDatosClinica
import cl.duoc.veterinariaapp.persistencia.RepositorioClinicaPersistente
import org.junit.rules.ExternalResource

/*
 * Infraestructura de las pruebas instrumentadas de Fase 3. Reutiliza la base aislada en disco de
 * Fase 2 y expone además el repositorio, para preparar datos y comparar el estado comercial antes y
 * después de cada interacción. Los datos son ficticios.
 */

internal const val CLIENTE_FICTICIO = "Cliente Ficticio Fase3"
internal const val CORREO_FICTICIO = "cliente.fase3@example.cl"
internal const val TELEFONO_FICTICIO = "912345678"
internal const val DIRECCION_FICTICIA = "Calle Ficticia 123"
internal const val ALIMENTO = "Alimento gato senior"
internal const val PELOTA = "Pelota con cascabel para perros"
internal const val CHAMPU = "Champú hipoalergénico para perros"

/**
 * Grafo persistente aislado, como [GrafoPersistenteDePrueba], con acceso directo al repositorio.
 * Todas las Activities de la prueba obtienen sus ViewModels de este grafo.
 */
internal class GrafoConRepositorio(private val conServicio: Boolean = false) : ExternalResource() {
    val nombre = nombreBaseDePrueba()
    val despachador = DespachadorObservado()
    lateinit var baseDatos: BaseDatosClinica
        private set
    lateinit var repositorio: RepositorioClinicaPersistente
        private set
    lateinit var dependencias: DependenciasClinica
        private set
    private lateinit var aplicacion: VeterinariaApplication
    private lateinit var anteriores: DependenciasClinica

    override fun before() {
        eliminarBase(nombre)
        aplicacion = contextoAplicacion as VeterinariaApplication
        val (base, repo) = abrirRepositorio(nombre)
        baseDatos = base
        repositorio = repo
        dependencias = if (conServicio) {
            // Fase 5: los cambios de estado se solicitan a ServicioEstadoPedidos, como en el grafo productivo.
            DependenciasClinica(repo, repo, repo, despachador, base::close, agenda = repo, solicitudEstado = { id, nuevo ->
                aplicacion.startService(ServicioEstadoPedidos.solicitud(aplicacion, id, nuevo))
            })
        } else {
            DependenciasClinica(repo, repo, repo, despachador, base::close)
        }
        InstrumentationRegistry.getInstrumentation().runOnMainSync {
            anteriores = aplicacion.dependencias
            aplicacion.dependencias = dependencias
        }
    }

    override fun after() {
        cerrarActividades()
        InstrumentationRegistry.getInstrumentation().runOnMainSync { aplicacion.dependencias = anteriores }
        dependencias.close()
        eliminarBase(nombre)
    }

    /**
     * Registra y selecciona el cliente ficticio y confirma dos pedidos:
     * - PED-001: 4 × Alimento gato senior (descuento por cantidad) y 1 × Pelota con cascabel.
     * - PED-002: 1 × Champú hipoalergénico.
     * Deja una Pelota con cascabel en el carrito pendiente.
     */
    fun sembrarPedidos(): Cliente {
        val repo = repositorio
        check(repo.registrarCliente(CLIENTE_FICTICIO, TELEFONO_FICTICIO, CORREO_FICTICIO, DIRECCION_FICTICIA))
        val cliente = repo.seleccionarCliente(repo.clientesRegistrados().single())
        repo.agregarAlCarrito(producto(ALIMENTO), 4)
        repo.agregarAlCarrito(producto(PELOTA), 1)
        check(repo.confirmarPedido(cliente).idPedido == "PED-001")
        repo.agregarAlCarrito(producto(CHAMPU), 1)
        check(repo.confirmarPedido(cliente).idPedido == "PED-002")
        repo.agregarAlCarrito(producto(PELOTA), 1)
        return cliente
    }

    private fun producto(nombre: String): Producto = repositorio.catalogo().productos.single { it.nombre == nombre }
}

/** Estado comercial completo: registro, catálogo con existencias y revisión publicada. */
internal fun RepositorioClinicaPersistente.estadoComercial(): List<Any?> =
    listOf(huella(), catalogo().existencias.mapKeys { it.key.nombre }, resumen().totalPedidos)

/** Activity reanudada visible, o `null` durante una transición. */
/**
 * Fase 7: el historial es una LazyColumn que solo compone los elementos visibles. Antes de interactuar con
 * un pedido fuera de la vista, se desplaza la lista hasta él.
 */
internal fun SemanticsNodeInteractionsProvider.desplazarHistorialHasta(elemento: SemanticsMatcher) {
    onNode(hasTestTag("panel_principal") and hasScrollToNodeAction()).performScrollToNode(elemento)
}

internal fun actividadReanudada(): Activity? {
    var actividad: Activity? = null
    InstrumentationRegistry.getInstrumentation().runOnMainSync {
        actividad = ActivityLifecycleMonitorRegistry.getInstance().getActivitiesInStage(Stage.RESUMED).firstOrNull()
    }
    return actividad
}

/** Finaliza las Activities que una prueba haya dejado abiertas, para aislar los casos entre sí. */
internal fun cerrarActividades() {
    val instrumentacion = InstrumentationRegistry.getInstrumentation()
    instrumentacion.runOnMainSync {
        val registro = ActivityLifecycleMonitorRegistry.getInstance()
        for (etapa in listOf(Stage.RESUMED, Stage.PAUSED, Stage.STOPPED, Stage.STARTED, Stage.CREATED)) {
            registro.getActivitiesInStage(etapa).forEach { it.finish() }
        }
    }
    instrumentacion.waitForIdleSync()
}

/**
 * Monitor que intercepta los Intents cuya acción coincide con [accion] antes de que el sistema los
 * resuelva y devuelve un resultado vacío, de modo que la Activity de destino no se inicia. Permite
 * verificar el Intent emitido por la aplicación sin abrir aplicaciones de terceros. Usa el
 * constructor sin filtro, el único con el que la instrumentación consulta [onStartActivity] (API 26).
 */
internal class MonitorDeIntents(private val accion: String) : Instrumentation.ActivityMonitor() {
    @Volatile var capturado: Intent? = null
        private set

    override fun onStartActivity(intent: Intent): Instrumentation.ActivityResult? {
        if (intent.action != accion) return null
        capturado = Intent(intent)
        return Instrumentation.ActivityResult(Activity.RESULT_CANCELED, null)
    }
}
